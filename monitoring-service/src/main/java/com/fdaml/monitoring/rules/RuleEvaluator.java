package com.fdaml.monitoring.rules;

import com.fdaml.monitoring.entity.MonitoredTransaction;
import com.fdaml.monitoring.entity.RuleType;
import java.time.Duration;
import java.util.List;

/** Pure detection logic: same transaction, history and parameters always give the same finding (FR-MON-3). */
public interface RuleEvaluator {

    RuleType type();

    /** How far either side of the transaction this rule needs to look. */
    Duration window(RuleParameters parameters);

    /**
     * @param current the transaction being evaluated
     * @param nearby  the same customer's transactions within {@link #window} either side, in time order, including
     *                {@code current}. Later ones are there because events can arrive out of order.
     */
    Finding evaluate(MonitoredTransaction current, List<MonitoredTransaction> nearby, RuleParameters parameters);
}
