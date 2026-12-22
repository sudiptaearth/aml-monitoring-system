package com.fdaml.transaction.rules;

import java.math.BigDecimal;
import java.time.Instant;

/** A transaction event after validation: trimmed identifiers, upper-case codes, UTC time, amount at scale 2. */
public record NormalisedTransaction(
        String sourceEventId,
        String transactionId,
        String customerId,
        Instant eventTime,
        BigDecimal amount,
        String currency,
        String transactionType,
        String channel,
        String direction) {
}
