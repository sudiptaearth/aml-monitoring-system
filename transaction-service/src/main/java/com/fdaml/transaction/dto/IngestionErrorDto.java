package com.fdaml.transaction.dto;

import com.fdaml.transaction.entity.IngestionError;
import java.time.Instant;

public record IngestionErrorDto(
        String errorId,
        String sourceEventId,
        String transactionId,
        String reasonCode,
        String details,
        Instant receivedAt,
        String correlationId) {

    public static IngestionErrorDto from(IngestionError e) {
        return new IngestionErrorDto(e.getErrorId(), e.getSourceEventId(), e.getTransactionId(), e.getReasonCode(),
                e.getDetails(), e.getReceivedAt(), e.getCorrelationId());
    }
}
