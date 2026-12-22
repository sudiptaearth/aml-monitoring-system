package com.fdaml.transaction.dto;

import java.math.BigDecimal;

/**
 * Incoming transaction event, in the shape of the case study's sample event (§6). Fields are kept loose here
 * (timestamp as text) so that every problem can be reported and quarantined, not just the first parse error.
 */
public record TransactionEventRequest(
        String eventId,
        String transactionId,
        String customerId,
        String transactionTimestamp,
        BigDecimal amount,
        String currency,
        String transactionType,
        String channel,
        String direction) {
}
