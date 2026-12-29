package io.github.alejorom.demandflow.demands.persistence;

import java.util.Optional;

import io.github.alejorom.demandflow.demands.domain.Demand;
import org.springframework.data.repository.Repository;

public interface DemandRepository extends Repository<Demand, Long> {
    Demand save(Demand demand);
    Optional<Demand> findById(Long id);
    boolean existsByJiraKey(String jiraKey);
    boolean existsByPeriodId(Long periodId);
}
