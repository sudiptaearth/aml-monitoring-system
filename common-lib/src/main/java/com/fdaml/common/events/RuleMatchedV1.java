package com.fdaml.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * {@code RuleMatched} v1 on {@link Topics#MONITORING_RESULTS}: a rule matched and an alert should exist. The envelope's
 * event id is the match id, so a redelivered match is recognised.
 */
public record RuleMatchedV1(
        String matchId,
        String customerId,
        String triggeringTransactionId,
        String ruleCode,
        String ruleName,
        int ruleVersion,
        String severity,
        String reasonCode,
        String explanation,
        String parameters,
        Instant windowStart,
        Instant windowEnd,
        Instant matchedAt,
        int transactionCount,
        List<TransactionEvidence> transactions) implements DomainEvent {

    public static final String TYPE = "RuleMatched";

    @Override
    public String eventType() {
        return TYPE;
    }

    @Override
    public int schemaVersion() {
        return 1;
    }

    public record TransactionEvidence(
            String transactionId,
            String sourceEventId,
            Instant transactionTimestamp,
            BigDecimal amount,
            String currency,
            String transactionType,
            String channel,
            String direction) {
    }
}
