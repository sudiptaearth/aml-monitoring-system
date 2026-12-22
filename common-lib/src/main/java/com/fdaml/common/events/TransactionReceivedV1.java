package com.fdaml.common.events;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Published by the transaction service once an event is validated, normalised and stored (§6).
 * Money is an exact decimal with an ISO 4217 currency code; timestamps are UTC.
 */
public record TransactionReceivedV1(
        String sourceEventId,
        String transactionId,
        String customerId,
        Instant transactionTimestamp,
        BigDecimal amount,
        String currency,
        String transactionType,
        String channel,
        String direction) implements DomainEvent {

    public static final String TYPE = "TransactionReceived";

    @Override
    public String eventType() {
        return TYPE;
    }

    @Override
    public int schemaVersion() {
        return 1;
    }
}
