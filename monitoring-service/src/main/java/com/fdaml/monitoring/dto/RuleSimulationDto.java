package com.fdaml.monitoring.dto;

import java.time.LocalDate;
import java.util.Map;

public record RuleSimulationDto(String ruleCode, int ruleVersion, LocalDate dateFrom, LocalDate dateTo,
                                int transactions, int matches, int notEvaluated, Map<LocalDate, Integer> matchesByDay) {
}
