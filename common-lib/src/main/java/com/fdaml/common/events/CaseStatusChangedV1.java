package com.fdaml.common.events;

import java.time.Instant;

/** Published by case management on every state transition (§8). */
public record CaseStatusChangedV1(
        String caseId,
        String fromStatus,
        String toStatus,
        String actorId,
        String actorName,
        String reasonCode,
        Instant changedAt) implements DomainEvent {

    public static final String TYPE = "CaseStatusChanged";

    @Override
    public String eventType() {
        return TYPE;
    }

    @Override
    public int schemaVersion() {
        return 1;
    }
}
