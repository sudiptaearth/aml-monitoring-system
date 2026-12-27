package com.fdaml.monitoring.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;

public record RuleSimulationRequest(@NotNull @Positive Integer version, @NotNull LocalDate dateFrom,
                                    @NotNull LocalDate dateTo) {
}
