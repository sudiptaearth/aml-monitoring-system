package com.fdaml.common.events;

import java.time.Instant;
import java.util.List;

/**
 * Published when the alert service creates (or materially updates) an alert (§7).
 * Carries the rule code and version that generated the alert so it stays explainable.
 */
public record AlertCreatedV1(
        String alertId,
        String customerId,
        List<String> transactionIds,
        String ruleCode,
        int ruleVersion,
        String severity,
        String reasonCode,
        Instant createdAt) implements DomainEvent {

    public static final String TYPE = "AlertCreated";

    public AlertCreatedV1 {
        transactionIds = transactionIds == null ? List.of() : List.copyOf(transactionIds);
    }

    @Override
    public String eventType() {
        return TYPE;
    }

    @Override
    public int schemaVersion() {
        return 1;
    }
}
