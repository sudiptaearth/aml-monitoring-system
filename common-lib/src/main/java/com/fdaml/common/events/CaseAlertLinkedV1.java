package com.fdaml.common.events;

import java.time.Instant;

/** Published by case management when a case is opened from an alert, so the alert can show its case (§7, §8). */
public record CaseAlertLinkedV1(String caseId, String alertId, String actorId, String actorName, Instant linkedAt)
        implements DomainEvent {

    public static final String TYPE = "CaseAlertLinked";

    @Override
    public String eventType() {
        return TYPE;
    }

    @Override
    public int schemaVersion() {
        return 1;
    }
}
