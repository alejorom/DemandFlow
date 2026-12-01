package io.github.alejorom.demandflow;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.io.TempDirFactory;
import org.junit.jupiter.api.extension.AnnotatedElementContext;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import static io.github.alejorom.demandflow.PostgresTestSupport.*;
import static io.github.alejorom.demandflow.JarTestSupport.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** T8/T9, 9.3: independent recreation/restore checks, always on disposable projects. */
@Execution(ExecutionMode.SAME_THREAD)
class ComposePersistenceIT {
    // Keep bind sources alive across all repetitions and Docker teardown; never reuse a project's PGDATA.
    @TempDir(factory = BindDirectoryFactory.class) static Path bindRoot;
    @TempDir Path temporary;
    private Secrets secrets;

    public static class BindDirectoryFactory implements TempDirFactory {
        @Override
        public Path createTempDirectory(AnnotatedElementContext element, ExtensionContext context) throws IOException {
            return Files.createTempDirectory(Path.of("target").toRealPath(), "compose-bind-").toRealPath();
        }
    }

    @RepeatedTest(2)
    void deliveredComposePreservesItsBindDirectoryAndRestoresTheCatalogBackup() throws Exception {
        composeFile(); // Missing prerequisites must fail before allocating Docker resources or secrets.
        secrets = new Secrets(temporary);
        String project = "demandflow-it-" + UUID.randomUUID().toString().replace("-", "");
        String restoreProject = project + "-restore";
        Files.createDirectory(dataDirectory(project));
        System.out.println("Compose bind lifecycle: " + bindRoot.getFileName() + " / " + project);
        assertThat(docker("context", "inspect", "--format", "{{.Endpoints.docker.Host}}"))
                .matches("(?s)(npipe:.*|unix:.*|tcp://(127\\.0\\.0\\.1|localhost):[0-9]+)\\s*");
        assertThat(docker("volume", "ls", "--filter", "label=com.docker.compose.project=" + project,
                "--format", "{{.Name}}").trim()).isEmpty();
        try {
            compose(project, "config", "--quiet");
            // Image download has a distinct 300 s budget, before startup acceptance.
            compose(project, "pull");
            // D2 amendment approved on 2026-11-30, exclusively for the unchanged linux/amd64 manifest.
            assertThat(docker("image", "inspect", IMAGE, "--format", "{{json .RepoDigests}}").trim())
                    .isEqualTo("[\"postgres@sha256:97fb53376be3e4fb1a8a61421daa69dcc3bf2fa39bda3259f5245f9a455af1a9\"]");
            assertThat(docker("image", "inspect", IMAGE, "--format", "{{.Os}}/{{.Architecture}}").trim())
                    .isEqualTo("linux/amd64");
            compose(project, "up", "--wait", "--wait-timeout", "120");
            String originalContainer = container(project);
            String originalMount = dataMount(originalContainer);
            assertThat(Files.readString(dataDirectory(project).resolve("PG_VERSION")).trim()).isEqualTo("17");
            Files.writeString(dataDirectory(project).resolve(".demandflow-test-identity"), project);
            assertThat(compose(project, "exec", "-T", "postgres", "cat",
                    "/var/lib/postgresql/data/.demandflow-test-identity")).isEqualTo(project);
            int port = port(project);
            String expected;
            runJar(project, port, "first");
            // Committed catalog/audit fixtures via existing services, without new business implementation.
            try (var context = application(port, secrets)) {
                var periods = context.getBean(io.github.alejorom.demandflow.tariffs.application.TariffPeriodService.class);
                var rates = context.getBean(io.github.alejorom.demandflow.tariffs.application.HourlyRateService.class);
                var period = periods.create("Compose fixture", java.time.LocalDate.of(2027, 1, 1), java.time.LocalDate.of(2027, 12, 31));
                var rate = rates.create(period.id(), (short) 1, new java.math.BigDecimal("12.30"));
                rates.correctAmount(rate.id(), rate.version(), new java.math.BigDecimal("13.45"));
                periods.deactivate(period.id(), period.version());
            }
            try (var admin = connect(port, "postgres", secrets.admin)) {
                assertThat(scalar(admin, "show server_version")).startsWith("17.12");
                admin.createStatement().execute("COMMENT ON SCHEMA demandflow IS 'DemandFlow technical backup verification'");
                assertThat(scalar(admin, "select count(*) from demandflow.catalog_audit_event")).isEqualTo("10");
                assertThat(scalar(admin, "select amount_cop || ':' || active || ':' || version from demandflow.hourly_rate"))
                        .isEqualTo("13.45:true:1");
                assertThat(scalar(admin, "select active || ':' || version from demandflow.tariff_period")).isEqualTo("false:1");
                expected = snapshot(admin, port);
            }
            compose(project, "up", "--force-recreate", "--wait", "--wait-timeout", "120");
            assertThat(container(project)).isNotEqualTo(originalContainer);
            assertThat(dataMount(container(project))).isEqualTo(originalMount);
            assertThat(Files.readString(dataDirectory(project).resolve(".demandflow-test-identity")))
                    .isEqualTo(project);
            port = port(project);
            runJar(project, port, "recreated");
            try (var admin = connect(port, "postgres", secrets.admin)) {
                assertThat(snapshot(admin, port)).isEqualTo(expected);
            }
            assertThat(compose(project, "logs", "--no-color", "postgres"))
                    .contains("Skipping initialization").doesNotContain("roles and infrastructure schema initialized");

            compose(project, "exec", "-T", "postgres", "pg_dump", "-U", "postgres", "-d", "demandflow",
                    "--format=custom", "--file=/tmp/demandflow.dump");
            Path backup = temporary.resolve("demandflow.dump");
            docker("cp", container(project) + ":/tmp/demandflow.dump", backup.toString());
            Files.createDirectory(dataDirectory(restoreProject));
            compose(restoreProject, "up", "--wait", "--wait-timeout", "120");
            assertThat(dataMount(container(restoreProject))).isNotEqualTo(originalMount);
            assertThat(Files.readString(dataDirectory(restoreProject).resolve("PG_VERSION")).trim()).isEqualTo("17");
            docker("cp", backup.toString(), container(restoreProject) + ":/tmp/demandflow.dump");
            compose(restoreProject, "exec", "-T", "postgres", "pg_restore", "-U", "postgres", "-d", "demandflow",
                    "--clean", "--if-exists", "--exit-on-error", "/tmp/demandflow.dump");
            int restoredPort = port(restoreProject);
            try (var admin = connect(restoredPort, "postgres", secrets.admin)) {
                assertThat(snapshot(admin, restoredPort)).isEqualTo(expected);
            }
            runJar(restoreProject, restoredPort, "restored");
            runJar(restoreProject, restoredPort, "restored-second");
            try (var admin = connect(restoredPort, "postgres", secrets.admin);
                 var runtime = connect(restoredPort, "demandflow_app", secrets.runtime)) {
                assertThat(snapshot(admin, restoredPort)).isEqualTo(expected);
                assertThat(scalar(runtime, "select has_schema_privilege(current_user,'demandflow','CREATE')"))
                        .isEqualTo("f");
                assertThat(scalar(runtime, "select has_schema_privilege(current_user,'infra','USAGE')"))
                        .isEqualTo("f");
            }
            System.out.println("Compose PostgreSQL digest: " + docker("image", "inspect", IMAGE,
                    "--format", "{{json .RepoDigests}}").trim());
            System.out.println("Compose recreation/restore passed: " + project + " / " + restoreProject);
        } finally {
            try {
                cleanup(restoreProject);
            } finally {
                cleanup(project);
            }
        }
    }

    private void runJar(String project, int databasePort, String stage) throws Exception {
        int httpPort = freePort();
        Path output = temporary.resolve("compose-" + stage + ".log");
        Process process = start(output, httpPort, databasePort, secrets);
        try {
            ready(process, output, httpPort, secrets);
        } finally {
            stopped(process);
        }
        secrets.assertNotLeaked(Files.readString(output));
        secrets.assertNotLeaked(compose(project, "logs", "--no-color", "postgres"));
    }

    private String snapshot(Connection admin, int port) throws Exception {
        assertThat(scalar(admin, "select count(*) from pg_tables where schemaname in ('infra','demandflow')"))
                .isEqualTo("5");
        assertThat(scalar(admin, "select string_agg(version,',' order by installed_rank) from infra.flyway_schema_history where success"))
                .isEqualTo("1,2,3");
        var result = new StringBuilder(scalar(admin, "select string_agg(nspname || ':' || pg_get_userbyid(nspowner) || ':' "
                + "|| coalesce(nspacl, acldefault('n', nspowner))::text "
                + "|| ':' || coalesce(obj_description(oid),'absent'), ',' order by nspname) from pg_namespace "
                + "where nspname in ('infra','demandflow')"));
        result.append('|').append(MigrationEvolutionIT.history(admin));
        result.append('|').append(CatalogApplicationIT.databaseSnapshot(port, secrets));
        result.append('|').append(scalar(admin, "select string_agg(tablename || ':' || tableowner,',' order by tablename) "
                + "from pg_tables where schemaname in ('demandflow','infra')"));
        result.append('|').append(scalar(admin, "select string_agg(table_name || ':' || grantee || ':' || privilege_type || ':' || is_grantable,',' "
                + "order by table_name,grantee,privilege_type) from information_schema.table_privileges where table_schema in ('demandflow','infra')"));
        result.append('|').append(scalar(admin, "select string_agg(table_name || ':' || column_name || ':' || grantee || ':' || privilege_type || ':' || is_grantable,',' "
                + "order by table_name,column_name,grantee,privilege_type) from information_schema.column_privileges where table_schema='demandflow'"));
        result.append('|').append(canonicalConstraints(scalar(admin, "select string_agg(conname || ':' || pg_get_constraintdef(oid),',' order by conname) "
                + "from pg_constraint where connamespace='demandflow'::regnamespace")));
        result.append('|').append(scalar(admin, "select string_agg(indexname || ':' || indexdef,',' order by indexname) from pg_indexes where schemaname='demandflow'"));
        for (String sequence : List.of("tariff_period_id_seq", "hourly_rate_id_seq", "catalog_audit_event_id_seq")) {
            result.append('|').append(scalar(admin, "select last_value || ':' || is_called from demandflow." + sequence));
            result.append('|').append(scalar(admin, "select pg_get_userbyid(relowner) || ':' || has_sequence_privilege('demandflow_app',oid,'USAGE') "
                    + "|| ':' || has_sequence_privilege('demandflow_app',oid,'SELECT') || ':' || has_sequence_privilege('demandflow_app',oid,'UPDATE') "
                    + "from pg_class where oid='demandflow." + sequence + "'::regclass"));
        }
        return result.toString();
    }

    private String canonicalConstraints(String definitions) {
        // Dump/restore can move the binary-compatible varchar-to-text cast from literal arrays to their elements.
        // Normalize only those two forms, retaining every literal, constraint name, operator and other cast.
        return definitions.replaceAll("\\('([^']*)'::character varying\\)::text", "'$1'::character varying")
                .replaceAll("\\(ARRAY\\[((?:'[^']*'::character varying)(?:, '[^']*'::character varying)*)\\]\\)::text\\[\\]", "ARRAY[$1]");
    }

    private String container(String project) throws Exception {
        String id = compose(project, "ps", "--quiet", "postgres").trim();
        assertThat(id).matches("[0-9a-f]{12,64}");
        assertThat(docker("inspect", "--format", "{{json .Config.Labels}}", id))
                .contains("\"com.docker.compose.project\":\"" + project + "\"");
        return id;
    }

    private int port(String project) throws Exception {
        String published = compose(project, "port", "postgres", "5432").trim();
        assertThat(published).matches("127\\.0\\.0\\.1:[0-9]+");
        assertThat(docker("inspect", "--format", "{{range .NetworkSettings.Ports}}{{range .}}"
                + "{{.HostIp}}:{{.HostPort}}{{end}}{{end}}", container(project)).trim()).isEqualTo(published);
        return Integer.parseInt(published.substring(published.lastIndexOf(':') + 1));
    }

    private void cleanup(String project) throws Exception {
        assertThat(project).matches("demandflow-it-[0-9a-f]{32}(-restore)?");
        boolean directoryExisted = Files.isDirectory(dataDirectory(project));
        String volumes = docker("volume", "ls", "--filter", "label=com.docker.compose.project=" + project,
                "--format", "{{.Name}}").trim();
        assertThat(volumes).isEmpty();
        String ids = docker("ps", "-a", "--filter", "label=com.docker.compose.project=" + project,
                "--format", "{{.ID}}").trim();
        for (String id : ids.lines().filter(line -> !line.isBlank()).toList()) {
            assertThat(docker("inspect", "--format", "{{json .Config.Labels}}", id))
                    .contains("\"com.docker.compose.project\":\"" + project + "\"");
        }
        compose(project, "down");
        // down preserves an allocated bind directory and must not create an unallocated restore directory.
        assertThat(Files.isDirectory(dataDirectory(project))).isEqualTo(directoryExisted);
        assertThat(docker("ps", "-a", "--filter", "label=com.docker.compose.project=" + project,
                "--format", "{{.ID}}").trim()).isEmpty();
        assertThat(docker("network", "ls", "--filter", "label=com.docker.compose.project=" + project,
                "--format", "{{.ID}}").trim()).isEmpty();
        assertThat(docker("volume", "ls", "--filter", "label=com.docker.compose.project=" + project,
                "--format", "{{.Name}}").trim()).isEmpty();
    }

    private Path dataDirectory(String project) {
        assertThat(project).matches("demandflow-it-[0-9a-f]{32}(-restore)?");
        Path directory = bindRoot.resolve(project)
                .toAbsolutePath().normalize();
        assertThat(directory.startsWith(bindRoot.toAbsolutePath().normalize())).isTrue();
        assertThat(Files.isSymbolicLink(directory)).isFalse();
        assertThat(directory.startsWith(Path.of("D:/DOCKER_DATA").toAbsolutePath().normalize())).isFalse();
        return directory;
    }

    private String dataMount(String containerId) throws Exception {
        var mounts = docker("inspect", "--format",
                "{{range .Mounts}}{{.Type}}|{{.Source}}|{{.Destination}}{{println}}{{end}}", containerId)
                .lines().filter(line -> line.endsWith("|/var/lib/postgresql/data")).toList();
        assertThat(mounts).hasSize(1);
        assertThat(mounts.getFirst()).startsWith("bind|");
        return mounts.getFirst();
    }

    private String compose(String project, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("compose", "--file", composeFile().toString(),
                "--project-name", project));
        command.addAll(List.of(arguments));
        return docker(command.toArray(String[]::new));
    }

    private Path composeFile() {
        Path file = Path.of(System.getProperty("demandflow.test.compose-file", "compose.yaml")).toAbsolutePath().normalize();
        assertThat(Files.isRegularFile(file)).as("Isolated Compose prerequisite missing: compose file").isTrue();
        return file;
    }

    private String docker(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("docker"));
        command.addAll(List.of(arguments));
        Path output = Files.createTempFile(temporary, "docker-", ".log");
        var builder = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(output.toFile());
        builder.environment().put("DEMANDFLOW_DB_PORT", "0");
        builder.environment().put("DEMANDFLOW_SECRETS_DIR", secrets.directory.toAbsolutePath().toString());
        String composeProject = "demandflow-it-probe";
        for (int i = 0; i + 1 < arguments.length; i++) {
            if (arguments[i].equals("--project-name")) composeProject = arguments[i + 1];
        }
        builder.environment().put("DEMANDFLOW_DATA_DIR", composeProject.equals("demandflow-it-probe")
                ? temporary.toAbsolutePath().normalize().toString() : dataDirectory(composeProject).toString().replace('\\', '/'));
        builder.environment().remove("COMPOSE_FILE");
        builder.environment().remove("COMPOSE_PROFILES");
        Process process = builder.start();
        int timeout = List.of(arguments).contains("pull") ? 300 : 150;
        boolean finished = process.waitFor(timeout, TimeUnit.SECONDS);
        if (!finished) process.destroyForcibly();
        assertTrue(finished, "Docker command exceeded its finite budget");
        String result = Files.readString(output);
        secrets.assertNotLeaked(result);
        assertThat(process.exitValue()).as(String.join(" ", arguments) + " : " + result).isZero();
        return result;
    }
}
