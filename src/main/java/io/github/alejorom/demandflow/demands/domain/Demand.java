package io.github.alejorom.demandflow.demands.domain;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "demand", schema = "demandflow")
public class Demand {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "jira_key", nullable = false, length = 50, updatable = false)
    private String jiraKey;
    @Column(name = "type_id", nullable = false, updatable = false)
    private Short typeId;
    @Column(name = "period_id", nullable = false, updatable = false)
    private Long periodId;
    @Column(name = "rate_id", nullable = false, updatable = false)
    private Long rateId;
    @Column(name = "estimated_hours", nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal estimatedHours;
    @Column(name = "contracted_hours", nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal contractedHours;
    @Column(name = "applied_hourly_rate_cop", nullable = false, precision = 15, scale = 2, updatable = false)
    private BigDecimal appliedHourlyRateCop;
    @Column(name = "total_cop", nullable = false, precision = 27, scale = 2, updatable = false)
    private BigDecimal totalCop;
    @Column(nullable = false)
    private boolean active = true;
    @Column(name = "created_at", nullable = false, precision = 6, updatable = false)
    private Instant createdAt;
    @Version
    @Column(nullable = false)
    private Long version;

    protected Demand() { }

    public Demand(String jiraKey, Short typeId, Long periodId, Long rateId,
            BigDecimal estimatedHours, BigDecimal contractedHours,
            BigDecimal appliedHourlyRateCop, BigDecimal totalCop, Instant createdAt) {
        this.jiraKey = jiraKey;
        this.typeId = typeId;
        this.periodId = periodId;
        this.rateId = rateId;
        this.estimatedHours = estimatedHours;
        this.contractedHours = contractedHours;
        this.appliedHourlyRateCop = appliedHourlyRateCop;
        this.totalCop = totalCop;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getJiraKey() { return jiraKey; }
    public Short getTypeId() { return typeId; }
    public Long getPeriodId() { return periodId; }
    public Long getRateId() { return rateId; }
    public BigDecimal getEstimatedHours() { return estimatedHours; }
    public BigDecimal getContractedHours() { return contractedHours; }
    public BigDecimal getAppliedHourlyRateCop() { return appliedHourlyRateCop; }
    public BigDecimal getTotalCop() { return totalCop; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getVersion() { return version; }
}
