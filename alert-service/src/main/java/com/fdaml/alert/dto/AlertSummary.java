package com.fdaml.alert.dto;

import java.util.Map;

/** Counts for the Overview: no customer data, so every signed-in role may read them. */
public record AlertSummary(long total, long open, long unassigned, long linkedToCase, long closed,
                           Map<String, Long> openBySeverity) {
}
