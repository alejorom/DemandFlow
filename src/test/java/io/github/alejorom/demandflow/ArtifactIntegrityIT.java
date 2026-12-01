package io.github.alejorom.demandflow;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ArtifactIntegrityIT {
    @Test
    void deliverableContainsOnlyProductionMigrationAndNoSecretsOrTestFixtures() throws Exception {
        try (var jar = new ZipFile(Path.of("target/demandflow-0.0.1-SNAPSHOT.jar").toFile())) {
            var names = jar.stream().map(java.util.zip.ZipEntry::getName).toList();
            assertThat(names).noneMatch(name -> name.contains("testcontainers") || name.contains("/migrations/")
                    || name.contains(".secrets") || name.contains(".password")
                    || name.endsWith("schema.sql") || name.endsWith("data.sql") || name.endsWith("IT.class"));
            assertThat(names.stream().filter(name -> name.startsWith("BOOT-INF/classes/db/migration/")
                    && name.endsWith(".sql")).toList())
                    .containsExactlyInAnyOrder("BOOT-INF/classes/db/migration/V1__initialize_application_namespace.sql",
                            "BOOT-INF/classes/db/migration/V2__create_tariff_catalog.sql",
                            "BOOT-INF/classes/db/migration/V3__create_catalog_audit.sql");
            for (String migration : new String[]{"V1__initialize_application_namespace.sql", "V2__create_tariff_catalog.sql",
                    "V3__create_catalog_audit.sql"}) {
                byte[] packaged = jar.getInputStream(jar.getEntry("BOOT-INF/classes/db/migration/" + migration)).readAllBytes();
                assertThat(packaged).containsExactly(java.nio.file.Files.readAllBytes(Path.of("src/main/resources/db/migration", migration)));
                if (migration.startsWith("V1__")) {
                    assertThat(java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(packaged)))
                            .isEqualTo("e67492d16cfb2e92cd85cf3a2deb76417db1833b1002071d349b13427f8d3d61");
                }
            }
            for (var entry : jar.stream().filter(item -> item.getName().startsWith("BOOT-INF/classes/")
                    && !item.isDirectory()).toList()) {
                String content = new String(jar.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8);
                assertFalse(content.contains("df-admin-") || content.contains("df-runtime-")
                        || content.contains("df-migrator-"), "Synthetic secret marker found in deliverable");
                assertFalse(content.contains("POSTGRES_PASSWORD") || content.contains("postgres.password")
                        || content.contains("PASSWORD '"), "Administrative secret or assignment found in deliverable");
            }
        }
    }
}
