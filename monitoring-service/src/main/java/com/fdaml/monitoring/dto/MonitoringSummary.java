package com.fdaml.monitoring.dto;

/** How many transactions have been checked so far, and how many matched at least one rule. */
public record MonitoringSummary(long evaluated, long matched, long ruleMatches) {
}
