package com.fdaml.audit.dto;

import com.fdaml.audit.entity.AuditEventRecord;
import java.time.Instant;

/** Public view of an audit record (§10 example shape). Hashes are omitted; use the integrity endpoint. */
public record AuditEventDto(
        String auditEventId,
        String actorId,
        String actorRole,
        String action,
        String entityType,
        String entityId,
        Instant timestamp,
        String correlationId,
        String outcome,
        String reasonCode,
        String producer) {

    public static AuditEventDto from(AuditEventRecord r) {
        return new AuditEventDto(r.getAuditEventId(), r.getActorId(), r.getActorRole(), r.getAction(),
                r.getEntityType(), r.getEntityId(), r.getEventTime(), r.getCorrelationId(), r.getOutcome(),
                r.getReasonCode(), r.getProducer());
    }
}
