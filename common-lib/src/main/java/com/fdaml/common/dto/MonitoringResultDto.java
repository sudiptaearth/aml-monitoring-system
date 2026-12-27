package com.fdaml.common.dto;

import java.time.Instant;
import java.util.List;

/** Monitoring result returned to transaction readers. */
public record MonitoringResultDto(String transactionId, String customerId, String outcome, String rulesEvaluated,
                                  String warnings, Instant evaluatedAt, List<RuleMatchDto> matches) {

    public record RuleMatchDto(String matchId, String ruleCode, String ruleName, int ruleVersion, String severity,
                               String reasonCode, String explanation, String parameters, Instant windowStart,
                               Instant windowEnd, int transactionCount, String transactionIds, Instant matchedAt) {
    }
}
