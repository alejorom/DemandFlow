package io.github.alejorom.demandflow;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.TimeUnit;

import org.hibernate.tool.schema.spi.SchemaManagementException;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static io.github.alejorom.demandflow.PostgresTestSupport.*;
import static io.github.alejorom.demandflow.JarTestSupport.*;
import static io.github.alejorom.demandflow.CatalogSchemaIT.execute;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 9.1/T8/T9; LP2.S2: corruption is restricted to a disposable, fully migrated database. */
class SchemaValidationIT {
    @TempDir Path temporary;

    @ParameterizedTest @ValueSource(strings = {"table", "column"})
    void incompatibleCatalogFailsValidationWithoutRepairDdlOrAvailability(String broken) throws Exception {
        var secrets = new Secrets(temporary);
        try (var postgres = postgres(secrets)) {
            postgres.start(); int databasePort = postgres.getMappedPort(5432);
            try (var initialized = application(databasePort, secrets)) {
                assertThat(initialized.containsBean("entityManagerFactory")).isTrue();
            }
            try (var migrator = connect(databasePort, "demandflow_migrator", secrets.migrator)) {
                execute(migrator, broken.equals("table")
                        ? "alter table demandflow.hourly_rate rename to hourly_rate_incompatible"
                        : "alter table demandflow.hourly_rate rename column amount_cop to amount_cop_incompatible");
                String before = schema(migrator);
                String history = MigrationEvolutionIT.history(migrator);
                // Prove the intended cause independently of the sanitized packaged-process report.
                var failure = assertThrows(Exception.class, () -> application(databasePort, secrets));
                Throwable cause = failure;
                while (!(cause instanceof SchemaManagementException) && cause.getCause() != null) { cause = cause.getCause(); }
                assertThat(cause).isInstanceOf(SchemaManagementException.class)
                        .hasMessageContaining(broken.equals("table") ? "missing table" : "missing column");
                assertThat(schema(migrator)).isEqualTo(before);
                assertThat(MigrationEvolutionIT.history(migrator)).isEqualTo(history);

                int httpPort = freePort();
                Path output = temporary.resolve("schema-" + broken + ".log");
                Process process = start(output, httpPort, databasePort, secrets);
                try {
                    assertTrue(process.waitFor(75, TimeUnit.SECONDS), "Schema failure must exit spontaneously within 75 s");
                    assertThat(process.exitValue()).isNotZero();
                    String log = Files.readString(output);
                    secrets.assertNotLeaked(log);
                    assertThat(log).contains("DemandFlow persistence: schema validation failed.")
                            .doesNotContain("Started DemandFlowApplication", "jdbc:postgresql:", "SchemaManagementException",
                                    "Schema-validation:", "at org.hibernate", "amount_cop_incompatible", "hourly_rate_incompatible");
                    try (var socket = new Socket()) {
                        assertThrows(java.io.IOException.class, () -> socket.connect(new InetSocketAddress("127.0.0.1", httpPort), 1000));
                    }
                    assertThat(schema(migrator)).isEqualTo(before);
                    assertThat(MigrationEvolutionIT.history(migrator)).isEqualTo(history);
                    assertThat(scalar(migrator, "select count(*) from pg_stat_activity where usename='demandflow_app'"))
                            .isEqualTo("0");
                } finally { stopped(process); }
            }
            secrets.assertNotLeaked(postgres.getLogs());
        }
    }

    private static String schema(Connection connection) throws Exception {
        return scalar(connection, "select string_agg(table_name || ':' || column_name || ':' || data_type || ':' || is_nullable, ',' "
                + "order by table_name,ordinal_position) from information_schema.columns where table_schema='demandflow'");
    }
}
