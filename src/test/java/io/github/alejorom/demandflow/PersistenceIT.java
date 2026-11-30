package io.github.alejorom.demandflow;

import java.nio.file.Path;
import java.sql.SQLException;
import javax.sql.DataSource;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.condition.ConditionEvaluationReport;

import static io.github.alejorom.demandflow.PostgresTestSupport.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PersistenceIT {
    @TempDir Path temporary;

    @Test
    void flywayOwnsTheCatalogSchemaAndRepeatedStartupPreservesHistory() throws Exception {
        var secrets = new Secrets(temporary);
        try (var postgres = postgres(secrets)) {
            postgres.start();
            int port = postgres.getMappedPort(5432);
            String history;
            try (var context = application(port, secrets);
                 var runtime = context.getBean(DataSource.class).getConnection();
                 var admin = connect(port, "postgres", secrets.admin)) {
                assertThat(context.containsBean("flyway")).isTrue();
                assertThat(context.getBean(EntityManagerFactory.class).getMetamodel().getEntities())
                        .extracting(entity -> entity.getJavaType().getSimpleName())
                        .containsExactlyInAnyOrder("TariffPeriod", "RequirementType", "HourlyRate", "CatalogAuditEvent");
                assertThat(context.getEnvironment().getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
                assertThat(ConditionEvaluationReport.get(context.getBeanFactory()).getExclusions())
                        .containsExactly("org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration");
                assertThat(scalar(runtime, "select current_user")).isEqualTo("demandflow_app");
                assertThat(scalar(admin, "select pg_get_userbyid(nspowner) from pg_namespace where nspname='demandflow'"))
                        .isEqualTo("demandflow_migrator");
                assertThat(scalar(runtime, "select has_schema_privilege(current_user,'demandflow','USAGE')"))
                        .isEqualTo("t");
                assertThat(scalar(runtime, "select has_schema_privilege(current_user,'demandflow','CREATE')"))
                        .isEqualTo("f");
                assertThat(scalar(admin, "select count(*) from pg_tables where schemaname in ('demandflow','infra') "
                        + "and tablename <> 'flyway_schema_history'"))
                        .isEqualTo("4");
                assertThat(scalar(admin, "select string_agg(tablename,',' order by tablename) from pg_tables where schemaname='demandflow'"))
                        .isEqualTo("catalog_audit_event,hourly_rate,requirement_type,tariff_period");
                assertThat(scalar(runtime, "select rolsuper or rolcreatedb or rolcreaterole from pg_roles where rolname=current_user"))
                        .isEqualTo("f");
                assertThat(scalar(admin, "select count(*) from pg_tables where schemaname='demandflow' and tableowner <> 'demandflow_migrator'"))
                        .isEqualTo("0");
                assertThat(scalar(runtime, "select has_column_privilege(current_user,'demandflow.hourly_rate','amount_cop','UPDATE')"))
                        .isEqualTo("t");
                assertThat(scalar(runtime, "select has_column_privilege(current_user,'demandflow.hourly_rate','period_id','UPDATE')"))
                        .isEqualTo("f");
                for (String table : new String[]{"tariff_period", "hourly_rate", "requirement_type", "catalog_audit_event"}) {
                    assertThat(scalar(runtime, "select has_table_privilege(current_user,'demandflow." + table + "','SELECT')"))
                            .isEqualTo("t");
                    assertThat(scalar(runtime, "select has_table_privilege(current_user,'demandflow." + table + "','DELETE')"))
                            .isEqualTo("f");
                }
                assertThat(scalar(runtime, "select has_table_privilege(current_user,'demandflow.catalog_audit_event','UPDATE')"))
                        .isEqualTo("f");
                assertThat(scalar(runtime, "select has_table_privilege(current_user,'demandflow.requirement_type','INSERT')"))
                        .isEqualTo("f");
                assertThat(assertThrows(SQLException.class, () -> runtime.createStatement()
                        .executeQuery("select * from infra.flyway_schema_history")).getSQLState()).isEqualTo("42501");
                assertThat(scalar(admin, "select count(*) from infra.flyway_schema_history where version='1' and success"))
                        .isEqualTo("1");
                assertThat(scalar(admin, "select string_agg(version,',' order by installed_rank) from infra.flyway_schema_history where success"))
                        .isEqualTo("1,2,3");
                history = MigrationEvolutionIT.history(admin);
            }
            try (var context = application(port, secrets);
                 var admin = connect(port, "postgres", secrets.admin)) {
                assertThat(context.containsBean("entityManagerFactory")).isTrue();
                assertThat(MigrationEvolutionIT.history(admin)).isEqualTo(history);
            }
            secrets.assertNotLeaked(postgres.getLogs());
        }
    }
}
