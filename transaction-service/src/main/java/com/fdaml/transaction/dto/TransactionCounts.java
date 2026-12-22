package com.fdaml.transaction.dto;

/** Counts for the Overview: no customer data, so every signed-in role may read them. */
public record TransactionCounts(long total, long monitored, long matched, long waiting, long quarantined) {
}
