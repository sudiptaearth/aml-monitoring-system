package com.fdaml.alert.dto;

import com.fdaml.alert.entity.Alert;
import java.time.Instant;

/** One row of the Alert Queue. */
public record AlertDto(String alertId, String customerId, String ruleCode, String ruleName, int ruleVersion,
                       String severity, String reasonCode, String status, String assignee,
                       String assigneeName, String caseId, int matchCount,
                       Instant firstActivityAt, Instant lastActivityAt, Instant createdAt, Instant updatedAt,
                       long version) {

    public static AlertDto from(Alert a) {
        return new AlertDto(a.alertId(), a.getCustomerId(), a.getRuleCode(), a.getRuleName(), a.getRuleVersion(),
                a.getSeverity().name(), a.getReasonCode(), a.getStatus().name(), a.getAssignee(), a.getAssigneeName(),
                a.getCaseId(), a.getMatchCount(),
                a.getFirstActivityAt(), a.getLastActivityAt(), a.getCreatedAt(), a.getUpdatedAt(), a.getVersion());
    }
}
