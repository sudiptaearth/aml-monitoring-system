package com.fdaml.transaction.service;

import com.fdaml.transaction.dto.TransactionDto;
import com.fdaml.transaction.rules.Violation;
import java.util.List;

/** What happened to one submitted event. */
public sealed interface IngestionOutcome {

    /** Stored for the first time (HTTP 201). */
    record Created(TransactionDto transaction) implements IngestionOutcome {
    }

    /** Same Idempotency-Key and same body as before: nothing changed, the original result is returned (HTTP 200). */
    record Replayed(TransactionDto transaction) implements IngestionOutcome {
    }

    /** Failed validation and recorded in ingestion_errors (HTTP 400). */
    record Quarantined(String errorId, List<Violation> violations) implements IngestionOutcome {
    }
}
