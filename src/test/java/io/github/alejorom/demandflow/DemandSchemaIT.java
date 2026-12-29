package io.github.alejorom.demandflow;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static io.github.alejorom.demandflow.CatalogAuditSchemaIT.columns;
import static io.github.alejorom.demandflow.CatalogSchemaIT.catalogMigrations;
import static io.github.alejorom.demandflow.CatalogSchemaIT.execute;
import static io.github.alejorom.demandflow.CatalogSchemaIT.period;
import static io.github.alejorom.demandflow.CatalogSchemaIT.rejected;
import static io.github.alejorom.demandflow.PostgresTestSupport.*;
import static org.assertj.core.api.Assertions.assertThat;

/** Physical schema, constraints, and runtime privileges for V4 demands and audit. */
class DemandSchemaIT {
    @TempDir Path temporary;

    static Path demandMigrations(Path directory) throws Exception {
        catalogMigrations(directory, 3);
        Files.copy(Path.of("src/main/resources/db/migration/V4__create_demands_and_audit.sql"),
                directory.resolve("V4__create_demands_and_audit.sql"));
        return directory;
    }

    private static long rate(Connection connection, long periodId, int typeId, String amount) throws SQLException {
        try (var statement = connection.prepareStatement("insert into demandflow.hourly_rate "
                + "(period_id,type_id,amount_cop,active,version) values (?,?,?::numeric,true,0) returning id")) {
            statement.setLong(1, periodId);
            statement.setInt(2, typeId);
            statement.setString(3, amount);
            try (var rows = statement.executeQuery()) {
                rows.next();
                return rows.getLong(1);
            }
        }
    }

    private static String insertDemand(String jiraKey, int typeId, long periodId, long rateId,
                                       String estimated, String contracted, String rateCop, String totalCop) {
        return "insert into demandflow.demand (jira_key,type_id,period_id,rate_id,estimated_hours,"
                + "contracted_hours,applied_hourly_rate_cop,total_cop,active,created_at,version) values ('"
                + jiraKey + "'," + typeId + "," + periodId + "," + rateId + "," + estimated + ","
                + contracted + "," + rateCop + "," + totalCop + ",true,'2027-01-01T00:00:00.123456Z',0)";
    }

    private static String insertAudit(long demandId, String entity, String operation,
                                      String beforeState, String afterState, String origin) {
        return "insert into demandflow.demand_audit_event (demand_id,entity_type,operation,"
                + "before_state,after_state,occurred_at,actor_origin) values (" + demandId + ",'" + entity
                + "','" + operation + "'," + beforeState + "," + afterState + "::jsonb,"
                + "'2027-01-01T00:00:00.123456Z','" + origin + "')";
    }

    @Test
    void physicalColumnsKeysAndIndexesMatchV4() throws Exception {
        var secrets = new Secrets(temporary);
        try (var postgres = postgres(secrets)) {
            postgres.start();
            int port = postgres.getMappedPort(5432);
            technicalFlyway(port, secrets, demandMigrations(temporary.resolve("migrations"))).migrate();
            try (var connection = connect(port, "demandflow_migrator", secrets.migrator)) {
                assertThat(columns(connection, "demand")).isEqualTo(
                        "id:bigint,jira_key:character varying(50),type_id:smallint,period_id:bigint,"
                                + "rate_id:bigint,estimated_hours:numeric(12,2),contracted_hours:numeric(12,2),"
                                + "applied_hourly_rate_cop:numeric(15,2),total_cop:numeric(27,2),"
                                + "active:boolean,created_at:timestamp(6) with time zone,version:bigint");
                assertThat(columns(connection, "demand_audit_event")).isEqualTo(
                        "id:bigint,demand_id:bigint,entity_type:character varying(16),"
                                + "operation:character varying(12),before_state:jsonb,after_state:jsonb,"
                                + "occurred_at:timestamp(6) with time zone,actor_origin:character varying(10)");
                assertThat(scalar(connection, "select count(*) from pg_tables where schemaname='demandflow' "
                        + "and tableowner='demandflow_migrator'")).isEqualTo("6");
                assertThat(scalar(connection, "select string_agg(column_name,',' order by ordinal_position) from "
                        + "information_schema.columns where table_schema='demandflow' "
                        + "and table_name='demand' and is_nullable='YES'")).isNull();
                assertThat(scalar(connection, "select string_agg(column_name,',' order by ordinal_position) from "
                        + "information_schema.columns where table_schema='demandflow' "
                        + "and table_name='demand_audit_event' and is_nullable='YES'")).isEqualTo("before_state");
                assertThat(scalar(connection, "select count(*) from pg_indexes where schemaname='demandflow' "
                        + "and indexname in ('uq_demand_jira_key','ix_demand_period',"
                        + "'ix_demand_audit_demand','uq_hourly_rate_id_period_type')")).isEqualTo("4");
            }
            secrets.assertNotLeaked(postgres.getLogs());
        }
    }

    @Test
    void constraintsRejectNonCanonicalJiraIncompatibleReferencesAndInvalidMoney() throws Exception {
        var secrets = new Secrets(temporary);
        try (var postgres = postgres(secrets)) {
            postgres.start();
            int port = postgres.getMappedPort(5432);
            technicalFlyway(port, secrets, demandMigrations(temporary.resolve("migrations"))).migrate();
            try (var connection = connect(port, "demandflow_migrator", secrets.migrator)) {
                long p1 = period(connection, "2027-01-01", "2027-06-30", true);
                long p2 = period(connection, "2027-07-01", "2027-12-31", true);
                long r1Type1 = rate(connection, p1, 1, "100.01");
                long r1Type2 = rate(connection, p1, 2, "200.00");
                long r2Type1 = rate(connection, p2, 1, "150.00");

                // Valid canonical JIRA with leading zeros and 50 chars
                String key50 = "A".repeat(45) + "-0007";
                execute(connection, insertDemand(key50, 1, p1, r1Type1, "10.00", "0.50", "100.01", "50.01"));

                // Global uniqueness including inactive
                rejected(connection, "23505", insertDemand(key50, 2, p1, r1Type2, "0.00", "0.00", "200.00", "0.00"));
                execute(connection, "update demandflow.demand set active=false where jira_key='" + key50 + "'");
                rejected(connection, "23505", insertDemand(key50, 1, p1, r1Type1, "1.00", "1.00", "100.01", "100.01"));

                // Non-canonical JIRA keys
                for (String badKey : new String[] {
                        "core-1", "1CORE-1", "CORE_1", "CORE-0", "CORE-000", "CORE 1-1", "CORE-1-2", "CORE-"}) {
                    rejected(connection, "23514", insertDemand(badKey, 1, p1, r1Type1, "1.00", "1.00", "100.01", "100.01"));
                }
                rejected(connection, "22001", insertDemand("A".repeat(46) + "-0007",
                        1, p1, r1Type1, "1.00", "1.00", "100.01", "100.01"));

                // Incompatible type or period with rate_id
                rejected(connection, "23503", insertDemand("CORE-0001", 2, p1, r1Type1, "1.00", "1.00", "100.01", "100.01"));
                rejected(connection, "23503", insertDemand("CORE-0002", 1, p2, r1Type1, "1.00", "1.00", "100.01", "100.01"));
                rejected(connection, "23503", insertDemand("CORE-0003", 1, p1, r2Type1, "1.00", "1.00", "150.00", "150.00"));

                // Monetary and hours bounds + NaN/Infinity
                for (String bad : new String[] {"-0.01", "'NaN'"}) {
                    rejected(connection, "23514", insertDemand("CORE-10", 1, p1, r1Type1, bad, "1.00", "100.01", "100.01"));
                    rejected(connection, "23514", insertDemand("CORE-11", 1, p1, r1Type1, "1.00", bad, "100.01", "100.01"));
                    rejected(connection, "23514", insertDemand("CORE-12", 1, p1, r1Type1, "1.00", "1.00", bad, "100.01"));
                    rejected(connection, "23514", insertDemand("CORE-13", 1, p1, r1Type1, "1.00", "1.00", "100.01", bad));
                }
                rejected(connection, "23514", insertDemand("CORE-14", 1, p1, r1Type1, "1.00", "1.00", "0", "0.00"));
                for (String overflow : new String[] {"10000000000.00", "'Infinity'", "'-Infinity'"}) {
                    rejected(connection, "22003", insertDemand("CORE-15", 1, p1, r1Type1, overflow, "1.00", "100.01", "100.01"));
                    rejected(connection, "22003", insertDemand("CORE-16", 1, p1, r1Type1, "1.00", overflow, "100.01", "100.01"));
                }
                rejected(connection, "22003", insertDemand("CORE-17", 1, p1, r1Type1,
                        "1.00", "1.00", "10000000000000.00", "100.01"));

                // Max valid hours and total
                execute(connection, insertDemand("CORE-99", 1, p1, r1Type1,
                        "9999999999.99", "9999999999.99", "9999999999999.99", "99999999999999999999999.99"));
            }
            secrets.assertNotLeaked(postgres.getLogs());
        }
    }

    @Test
    void runtimeCanInsertAndReadDemandsAndAuditOnlyWithAppendOnlyPrivileges() throws Exception {
        var secrets = new Secrets(temporary);
        try (var postgres = postgres(secrets)) {
            postgres.start();
            int port = postgres.getMappedPort(5432);
            technicalFlyway(port, secrets, demandMigrations(temporary.resolve("migrations"))).migrate();
            try (var runtime = connect(port, "demandflow_app", secrets.runtime)) {
                long p1 = period(runtime, "2027-01-01", "2027-12-31", true);
                long r1 = rate(runtime, p1, 1, "100.01");

                execute(runtime, insertDemand("CORE_OPS2-0007", 1, p1, r1, "10.00", "0.50", "100.01", "50.01"));
                long demandId = Long.parseLong(scalar(runtime, "select id from demandflow.demand where jira_key='CORE_OPS2-0007'"));

                execute(runtime, insertAudit(demandId, "DEMAND", "CREATE", "null",
                        "'{\"jiraKey\":\"CORE_OPS2-0007\",\"totalCop\":50.01}'", "LOCAL_USER"));
                assertThat(scalar(runtime, "select count(*) from demandflow.demand_audit_event")).isEqualTo("1");

                // Audit check constraints
                rejected(runtime, "23514", insertAudit(demandId, "OTHER", "CREATE", "null", "'{}'", "LOCAL_USER"));
                rejected(runtime, "23514", insertAudit(demandId, "DEMAND", "UPDATE", "null", "'{}'", "LOCAL_USER"));
                rejected(runtime, "23514", insertAudit(demandId, "DEMAND", "CREATE", "'{}'", "'{}'", "LOCAL_USER"));
                rejected(runtime, "23514", insertAudit(demandId, "DEMAND", "CREATE", "null", "'[]'", "LOCAL_USER"));
                rejected(runtime, "23514", insertAudit(demandId, "DEMAND", "CREATE", "null", "'{}'", "SYSTEM"));
                rejected(runtime, "23503", insertAudit(99999, "DEMAND", "CREATE", "null", "'{}'", "LOCAL_USER"));

                // Forbidden operations for runtime role
                for (String sql : new String[] {
                        "insert into demandflow.demand(id,jira_key,type_id,period_id,rate_id,estimated_hours,"
                                + "contracted_hours,applied_hourly_rate_cop,total_cop,active,created_at,version) "
                                + "values (999,'CORE-999',1," + p1 + "," + r1 + ",1,1,1,1,true,'2027-01-01T00:00:00Z',0)",
                        "update demandflow.demand set active=false",
                        "delete from demandflow.demand",
                        "truncate demandflow.demand",
                        "update demandflow.demand_audit_event set after_state='{}'::jsonb",
                        "delete from demandflow.demand_audit_event",
                        "truncate demandflow.demand_audit_event",
                        "select setval('demandflow.demand_id_seq',999)",
                        "select setval('demandflow.demand_audit_event_id_seq',999)"}) {
                    rejected(runtime, "42501", sql);
                }
            }
            secrets.assertNotLeaked(postgres.getLogs());
        }
    }
}
