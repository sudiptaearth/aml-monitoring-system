package com.fdaml.monitoring.dto;

import com.fdaml.monitoring.entity.RuleType;
import com.fdaml.monitoring.entity.Severity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

public record CreateRuleRequest(
        @NotBlank @Size(max = 20) @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]*") String ruleCode,
        @NotBlank @Size(max = 120) String ruleName,
        @NotBlank @Size(max = 1000) String description,
        @NotNull RuleType ruleType,
        @NotNull Severity severity,
        @NotNull JsonNode parameters,
        @NotBlank @Size(min = 10, max = 500) String reason) {
}
