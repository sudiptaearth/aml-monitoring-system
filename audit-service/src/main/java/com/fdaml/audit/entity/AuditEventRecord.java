package com.fdaml.audit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/**
 * One stored audit event. {@link Immutable}: Hibernate never issues UPDATEs for it, and the service exposes no
 * update or delete path (§10 "append-only", §14 "no ordinary CRUD on audit records").
 */
@Entity
@Immutable
@Table(name = "audit_events")
public class AuditEventRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "audit_event_id", nullable = false, length = 40, unique = true, updatable = false)
    private String auditEventId;

    @Column(name = "source_event_id", nullable = false, length = 64, unique = true, updatable = false)
    private String sourceEventId;

    @Column(nullable = false, length = 60, updatable = false)
    private String producer;

    @Column(name = "actor_id", nullable = false, length = 40, updatable = false)
    private String actorId;

    @Column(name = "actor_role", length = 255, updatable = false)
    private String actorRole;

    @Column(nullable = false, length = 60, updatable = false)
    private String action;

    @Column(name = "entity_type", length = 40, updatable = false)
    private String entityType;

    @Column(name = "entity_id", length = 80, updatable = false)
    private String entityId;

    @Column(nullable = false, length = 20, updatable = false)
    private String outcome;

    @Column(name = "reason_code", length = 60, updatable = false)
    private String reasonCode;

    @Column(name = "correlation_id", length = 100, updatable = false)
    private String correlationId;

    @Column(name = "event_time", nullable = false, updatable = false)
    private Instant eventTime;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    @Column(name = "previous_hash", nullable = false, length = 64, updatable = false)
    private String previousHash;

    @Column(name = "record_hash", nullable = false, length = 64, updatable = false)
    private String recordHash;

    protected AuditEventRecord() {
    }

    public AuditEventRecord(String auditEventId, String sourceEventId, String producer, String actorId,
                            String actorRole, String action, String entityType, String entityId, String outcome,
                            String reasonCode, String correlationId, Instant eventTime, Instant recordedAt,
                            String previousHash, String recordHash) {
        this.auditEventId = auditEventId;
        this.sourceEventId = sourceEventId;
        this.producer = producer;
        this.actorId = actorId;
        this.actorRole = actorRole;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.outcome = outcome;
        this.reasonCode = reasonCode;
        this.correlationId = correlationId;
        this.eventTime = eventTime;
        this.recordedAt = recordedAt;
        this.previousHash = previousHash;
        this.recordHash = recordHash;
    }

    public Long getId() { return id; }
    public String getAuditEventId() { return auditEventId; }
    public String getSourceEventId() { return sourceEventId; }
    public String getProducer() { return producer; }
    public String getActorId() { return actorId; }
    public String getActorRole() { return actorRole; }
    public String getAction() { return action; }
    public String getEntityType() { return entityType; }
    public String getEntityId() { return entityId; }
    public String getOutcome() { return outcome; }
    public String getReasonCode() { return reasonCode; }
    public String getCorrelationId() { return correlationId; }
    public Instant getEventTime() { return eventTime; }
    public Instant getRecordedAt() { return recordedAt; }
    public String getPreviousHash() { return previousHash; }
    public String getRecordHash() { return recordHash; }
}
