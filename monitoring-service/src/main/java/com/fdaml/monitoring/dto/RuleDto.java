package com.fdaml.monitoring.dto;

import com.fdaml.monitoring.entity.RuleStatus;
import com.fdaml.monitoring.entity.RuleVersion;
import java.time.LocalDate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * One rule version in the shape of the case study's example rule definition (§7). {@code decidedByName} is who approved
 * or rejected it. A version that never took effect has no effective date.
 */
public record RuleDto(String ruleCode, String ruleName, int ruleVersion, String description, String ruleType,
                      String status, String severity, JsonNode parameters, LocalDate effectiveFrom,
                      LocalDate effectiveTo, String createdBy, String createdByName, String approvedBy,
                      String decidedByName, String changeReason) {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    public static RuleDto from(RuleVersion v) {
        boolean tookEffect = v.getStatus() == RuleStatus.ACTIVE || v.getStatus() == RuleStatus.RETIRED;
        return new RuleDto(v.getRule().getRuleCode(), v.getRule().getRuleName(), v.getRuleVersion(),
                v.getRule().getDescription(), v.getRule().getRuleType().name(), v.getStatus().name(),
                v.getSeverity().name(), JSON.readTree(v.getParameters()), tookEffect ? v.getEffectiveFrom() : null, v.getEffectiveTo(),
                v.getCreatedBy(), v.getCreatedByName(), v.getStatus() == RuleStatus.REJECTED ? null : v.getApprovedBy(),
                v.getApprovedByName(), v.getChangeReason());
    }
}
