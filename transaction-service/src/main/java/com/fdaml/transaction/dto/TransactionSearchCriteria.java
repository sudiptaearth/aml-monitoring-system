package com.fdaml.transaction.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Filters from the Transaction Explorer (§12 page 4). Dates are whole UTC days. */
public record TransactionSearchCriteria(
        String customerId,
        String transactionId,
        String direction,
        String status,
        String monitoringOutcome,
        String transactionType,
        String channel,
        String currency,
        BigDecimal amountMin,
        BigDecimal amountMax,
        LocalDate dateFrom,
        LocalDate dateTo) {
}
