package com.fdaml.monitoring.dto;

import jakarta.validation.constraints.NotNull;

public record RuleDecisionRequest(@NotNull Boolean approve) {
}
