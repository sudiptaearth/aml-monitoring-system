package com.fdaml.transaction.dto;

import com.fdaml.transaction.entity.TransactionRecord;
import java.math.BigDecimal;
import java.time.Instant;

/** Transaction as shown on the Transaction Explorer (§12 page 4). */
public record TransactionDto(
        String transactionId,
        String sourceEventId,
        String customerId,
        Instant transactionTimestamp,
        BigDecimal amount,
        String currency,
        String transactionType,
        String channel,
        String direction,
        String processingStatus,
        String monitoringOutcome,
        Instant ingestedAt,
        Instant statusUpdatedAt,
        String correlationId) {

    public static TransactionDto from(TransactionRecord t) {
        return new TransactionDto(t.getTransactionId(), t.getSourceEventId(), t.getCustomerId(), t.getEventTime(),
                t.getAmount(), t.getCurrency(), t.getTransactionType(), t.getChannel(), t.getDirection(),
                t.getProcessingStatus().name(), t.getMonitoringOutcome(),
                t.getIngestionTime(), t.getStatusUpdatedAt(), t.getCorrelationId());
    }
}
