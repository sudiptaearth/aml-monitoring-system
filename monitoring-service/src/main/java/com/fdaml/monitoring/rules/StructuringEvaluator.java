package com.fdaml.monitoring.rules;

import com.fdaml.monitoring.entity.MonitoredTransaction;
import com.fdaml.monitoring.entity.RuleType;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * At least {@code minimumCount} deposits in the band just below the limit within any window of {@code windowHours}
 * that contains the current transaction. Looking both ways means a deposit that arrives late still counts.
 */
@Component
public class StructuringEvaluator implements RuleEvaluator {

    @Override
    public RuleType type() {
        return RuleType.STRUCTURING;
    }

    @Override
    public Duration window(RuleParameters parameters) {
        return Duration.ofHours(parameters.integer("windowHours"));
    }

    @Override
    public Finding evaluate(MonitoredTransaction current, List<MonitoredTransaction> nearby, RuleParameters p) {
        String type = p.text("transactionType");
        String currency = p.text("currency");
        BigDecimal from = p.decimal("amountFrom");
        BigDecimal below = p.decimal("amountBelow");
        int minimum = p.integer("minimumCount");
        Duration window = window(p);
        if (!inBand(current, type, currency, from, below)) {
            return new Finding.NoMatch();
        }
        List<MonitoredTransaction> deposits = nearby.stream()
                .filter(t -> inBand(t, type, currency, from, below)).toList();

        // Try every window that starts at a deposit and still contains the current one; keep the fullest.
        List<MonitoredTransaction> best = List.of();
        for (MonitoredTransaction first : deposits) {
            var start = first.getEventTime();
            var end = start.plus(window);
            if (start.isAfter(current.getEventTime()) || end.isBefore(current.getEventTime())) {
                continue;
            }
            List<MonitoredTransaction> inside = deposits.stream()
                    .filter(t -> !t.getEventTime().isBefore(start) && !t.getEventTime().isAfter(end)).toList();
            if (inside.size() > best.size()) {
                best = inside;
            }
        }
        if (best.size() < minimum) {
            return new Finding.NoMatch();
        }
        BigDecimal total = best.stream().map(MonitoredTransaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        String explanation = "%d cash deposits between %s and just under %s within %d hours, %s in total (rule minimum: %d)."
                .formatted(best.size(), Amounts.format(from, currency), Amounts.format(below, currency),
                        window.toHours(), Amounts.format(total, currency), minimum);
        return new Finding.Match("REPEATED_DEPOSITS_BELOW_LIMIT", explanation, best.getFirst().getEventTime(),
                best.getLast().getEventTime(), best);
    }

    private static boolean inBand(MonitoredTransaction t, String type, String currency, BigDecimal from,
                                  BigDecimal below) {
        return type.equals(t.getTransactionType()) && currency.equals(t.getCurrency())
                && t.getAmount().compareTo(from) >= 0 && t.getAmount().compareTo(below) < 0;
    }
}
