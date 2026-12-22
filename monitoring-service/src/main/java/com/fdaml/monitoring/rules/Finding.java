package com.fdaml.monitoring.rules;

import com.fdaml.monitoring.entity.MonitoredTransaction;
import java.time.Instant;
import java.util.List;

/**
 * What an evaluator concluded for one transaction. A finding says why a transaction needs review; it is never
 * proof of wrongdoing.
 */
public sealed interface Finding {

    record NoMatch() implements Finding {
    }

    /** The rule could not judge this transaction; recorded as a data-quality warning. */
    record NotEvaluated(String reason) implements Finding {
    }

    /** {@code transactions} is in time order and always includes the transaction being evaluated. */
    record Match(String reasonCode, String explanation, Instant windowStart, Instant windowEnd,
                 List<MonitoredTransaction> transactions) implements Finding {
    }
}
