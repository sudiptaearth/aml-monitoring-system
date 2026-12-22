package com.fdaml.common.events;

import java.time.Instant;

/**
 * Published by the monitoring service once a transaction has been checked against the active rules (§6). It lets the
 * transaction service move the transaction to MONITORED. {@code outcome} is {@code MATCHED} or {@code NO_MATCH}.
 */
public record TransactionMonitoredV1(String transactionId, String outcome, Instant evaluatedAt)
        implements DomainEvent {

    public static final String TYPE = "TransactionMonitored";

    @Override
    public String eventType() {
        return TYPE;
    }

    @Override
    public int schemaVersion() {
        return 1;
    }
}
