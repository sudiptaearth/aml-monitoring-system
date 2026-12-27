package com.fdaml.casemgmt.dto;

import java.time.Instant;

public record TaskReminder(String caseId, Long id, String title, Instant dueAt) {
}
