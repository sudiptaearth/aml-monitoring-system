package com.fdaml.monitoring.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

/** The rule's full parameters with new values, and why they should change. */
public record ProposeRuleChangeRequest(@NotNull JsonNode parameters, @NotBlank @Size(min = 10, max = 500) String reason,
                                       Boolean saveAsDraft) {
}
