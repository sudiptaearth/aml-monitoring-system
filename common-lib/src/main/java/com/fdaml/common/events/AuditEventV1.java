package com.fdaml.common.events;

import java.time.Instant;

/**
 * Audit record published by any service and stored append-only by the audit service (§10, §4.7).
 * Never put passwords, tokens or unnecessary personal data in any field.
 */
public record AuditEventV1(
        String actorId,
        String actorRole,
        String action,
        String entityType,
        String entityId,
        Instant timestamp,
        String correlationId,
        String outcome,
        String reasonCode) implements DomainEvent {

    public static final String TYPE = "AuditEvent";

    @Override
    public String eventType() {
        return TYPE;
    }

    @Override
    public int schemaVersion() {
        return 1;
    }
}
