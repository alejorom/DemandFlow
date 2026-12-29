package io.github.alejorom.demandflow.audit.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Immutable demand creation audit row; scalar demandId keeps audit decoupled from demands. */
@Entity
@Immutable
@Table(name = "demand_audit_event", schema = "demandflow")
public class DemandAuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "demand_id", nullable = false, updatable = false)
    private Long demandId;
    @Column(name = "entity_type", nullable = false, length = 16, updatable = false)
    private String entityType;
    @Column(nullable = false, length = 12, updatable = false)
    private String operation;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "before_state", columnDefinition = "jsonb", updatable = false)
    private String beforeState;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "after_state", nullable = false, columnDefinition = "jsonb", updatable = false)
    private String afterState;
    @Column(name = "occurred_at", nullable = false, precision = 6, updatable = false)
    private Instant occurredAt;
    @Column(name = "actor_origin", nullable = false, length = 10, updatable = false)
    private String actorOrigin;

    protected DemandAuditEvent() { }

    public DemandAuditEvent(Long demandId, String entityType, String operation,
            String beforeState, String afterState, Instant occurredAt, String actorOrigin) {
        this.demandId = demandId;
        this.entityType = entityType;
        this.operation = operation;
        this.beforeState = beforeState;
        this.afterState = afterState;
        this.occurredAt = occurredAt;
        this.actorOrigin = actorOrigin;
    }

    public Long getId() { return id; }
    public Long getDemandId() { return demandId; }
    public String getEntityType() { return entityType; }
    public String getOperation() { return operation; }
    public String getBeforeState() { return beforeState; }
    public String getAfterState() { return afterState; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getActorOrigin() { return actorOrigin; }
}
