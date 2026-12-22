package com.fdaml.alert.dto;

import java.time.LocalDate;

public record AlertSearchCriteria(String severity, String status, String ruleCode, String customerId, String assignee,
                                  LocalDate createdFrom, LocalDate createdTo) {
}
