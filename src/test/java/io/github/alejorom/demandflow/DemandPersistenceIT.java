package io.github.alejorom.demandflow;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;

import io.github.alejorom.demandflow.audit.persistence.DemandAuditEvent;
import io.github.alejorom.demandflow.audit.persistence.DemandAuditInsert;
import io.github.alejorom.demandflow.demands.domain.Demand;
import io.github.alejorom.demandflow.demands.persistence.DemandRepository;
import io.github.alejorom.demandflow.tariffs.domain.HourlyRate;
import io.github.alejorom.demandflow.tariffs.domain.TariffPeriod;
import io.github.alejorom.demandflow.tariffs.persistence.HourlyRateRepository;
import io.github.alejorom.demandflow.tariffs.persistence.RequirementTypeRepository;
import io.github.alejorom.demandflow.tariffs.persistence.TariffPeriodRepository;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static io.github.alejorom.demandflow.PostgresTestSupport.*;
import static org.assertj.core.api.Assertions.assertThat;

/** Persistence profile wiring, Hibernate schema validation against V4, and basic repository/audit persistence. */
class DemandPersistenceIT {
    @TempDir Path temporary;

    @Test
    void persistenceProfileValidatesV4SchemaAndPersistsDemandAndAudit() throws Exception {
        var secrets = new Secrets(temporary);
        try (var postgres = postgres(secrets)) {
            postgres.start();
            int port = postgres.getMappedPort(5432);
            try (var context = application(port, secrets)) {
                assertThat(context.containsBean("demandProfileProbe")).isTrue();
                assertThat(context.containsBean("demandRepository")).isTrue();
                assertThat(context.containsBean("demandAuditInsert")).isTrue();
                var factory = context.getBean(EntityManagerFactory.class);
                assertThat(factory.getMetamodel().entity(Demand.class)).isNotNull();
                assertThat(factory.getMetamodel().entity(DemandAuditEvent.class)).isNotNull();

                var periods = context.getBean(TariffPeriodRepository.class);
                var types = context.getBean(RequirementTypeRepository.class);
                var rates = context.getBean(HourlyRateRepository.class);
                var demands = context.getBean(DemandRepository.class);
                var auditInsert = context.getBean(DemandAuditInsert.class);
                var tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));

                Long demandId = tx.execute(status -> {
                    var period = periods.save(new TariffPeriod("2027", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)));
                    var type = types.findById((short) 1).orElseThrow();
                    var rate = rates.save(new HourlyRate(period, type, new BigDecimal("100.01")));
                    var demand = demands.save(new Demand(
                            "CORE-0007",
                            type.getId(),
                            period.getId(),
                            rate.getId(),
                            new BigDecimal("10.00"),
                            new BigDecimal("0.50"),
                            new BigDecimal("100.01"),
                            new BigDecimal("50.01"),
                            Instant.parse("2027-01-01T00:00:00.123456Z")));
                    assertThat(demand.getId()).isNotNull();
                    assertThat(demand.getVersion()).isZero();
                    assertThat(demands.existsByJiraKey("CORE-0007")).isTrue();
                    assertThat(demands.existsByPeriodId(period.getId())).isTrue();
                    auditInsert.append(new DemandAuditEvent(
                            demand.getId(),
                            "DEMAND",
                            "CREATE",
                            null,
                            "{\"jiraKey\":\"CORE-0007\"}",
                            Instant.parse("2027-01-01T00:00:00.123456Z"),
                            "LOCAL_USER"));
                    return demand.getId();
                });

                assertThat(demandId).isNotNull();
            }
            secrets.assertNotLeaked(postgres.getLogs());
        }
    }
}
