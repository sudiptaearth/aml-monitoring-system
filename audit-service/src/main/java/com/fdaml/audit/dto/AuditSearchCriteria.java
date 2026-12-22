package com.fdaml.audit.dto;

import java.time.LocalDate;

/** Filters from the Audit Trail screen (§12 page 17). Dates are whole UTC days. */
public record AuditSearchCriteria(
        String actorId,
        String action,
        String entityId,
        String correlationId,
        String outcome,
        LocalDate timestampFrom,
        LocalDate timestampTo) {
}
