package com.fdaml.monitoring.rules;

import com.fdaml.monitoring.entity.MonitoredTransaction;
import com.fdaml.monitoring.entity.RuleType;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** One transaction at or above the threshold for its currency. Amounts are never converted between currencies. */
@Component
public class HighValueEvaluator implements RuleEvaluator {

    @Override
    public RuleType type() {
        return RuleType.HIGH_VALUE;
    }

    @Override
    public Duration window(RuleParameters parameters) {
        return Duration.ZERO;
    }

    @Override
    public Finding evaluate(MonitoredTransaction current, List<MonitoredTransaction> nearby, RuleParameters p) {
        Optional<BigDecimal> threshold = p.forCurrency("thresholds", current.getCurrency());
        if (threshold.isEmpty()) {
            return new Finding.NotEvaluated("no threshold for " + current.getCurrency());
        }
        if (current.getAmount().compareTo(threshold.get()) < 0) {
            return new Finding.NoMatch();
        }
        String explanation = "%s %s of %s is at or above the review threshold of %s.".formatted(
                "INCOMING".equals(current.getDirection()) ? "Incoming" : "Outgoing",
                current.getTransactionType().toLowerCase(java.util.Locale.ROOT).replace('_', ' '),
                Amounts.format(current.getAmount(), current.getCurrency()),
                Amounts.format(threshold.get(), current.getCurrency()));
        return new Finding.Match("AMOUNT_AT_OR_ABOVE_THRESHOLD", explanation, current.getEventTime(),
                current.getEventTime(), List.of(current));
    }
}
