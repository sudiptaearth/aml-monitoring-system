package com.fdaml.monitoring.rules;

import com.fdaml.monitoring.entity.MonitoredTransaction;
import com.fdaml.monitoring.entity.RuleType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * A large incoming credit where at least {@code minimumOutflowRatio} of it leaves again, in the same currency,
 * within {@code windowMinutes}. Works whichever of the two sides arrives first.
 */
@Component
public class RapidMovementEvaluator implements RuleEvaluator {

    @Override
    public RuleType type() {
        return RuleType.RAPID_MOVEMENT;
    }

    @Override
    public Duration window(RuleParameters parameters) {
        // Twice the rule window, so all outflows of a credit are visible even when the first of them is evaluated.
        return Duration.ofMinutes(2L * parameters.integer("windowMinutes"));
    }

    @Override
    public Finding evaluate(MonitoredTransaction current, List<MonitoredTransaction> nearby, RuleParameters p) {
        String currency = current.getCurrency();
        Optional<BigDecimal> minimumIncoming = p.forCurrency("minimumIncoming", currency);
        if (minimumIncoming.isEmpty()) {
            return new Finding.NotEvaluated("no minimum incoming amount for " + currency);
        }
        BigDecimal ratio = p.decimal("minimumOutflowRatio");
        Duration window = Duration.ofMinutes(p.integer("windowMinutes"));
        List<MonitoredTransaction> sameCurrency = nearby.stream().filter(t -> currency.equals(t.getCurrency())).toList();

        for (MonitoredTransaction credit : sameCurrency) {
            if (!"INCOMING".equals(credit.getDirection()) || credit.getAmount().compareTo(minimumIncoming.get()) < 0) {
                continue;
            }
            var end = credit.getEventTime().plus(window);
            List<MonitoredTransaction> outflows = sameCurrency.stream()
                    .filter(t -> "OUTGOING".equals(t.getDirection()))
                    .filter(t -> !t.getEventTime().isBefore(credit.getEventTime()) && !t.getEventTime().isAfter(end))
                    .toList();
            boolean involved = credit == current || outflows.contains(current);
            BigDecimal out = outflows.stream().map(MonitoredTransaction::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (!involved || out.compareTo(credit.getAmount().multiply(ratio)) < 0) {
                continue;
            }
            List<MonitoredTransaction> evidence = new ArrayList<>();
            evidence.add(credit);
            evidence.addAll(outflows);
            var last = outflows.getLast().getEventTime();
            BigDecimal percent = out.multiply(BigDecimal.valueOf(100)).divide(credit.getAmount(), 0, RoundingMode.HALF_UP);
            String explanation = "%s came in and %s (%s%%) went out again within %d minutes (rule minimum: %s%%)."
                    .formatted(Amounts.format(credit.getAmount(), currency), Amounts.format(out, currency),
                            percent.toPlainString(), Duration.between(credit.getEventTime(), last).toMinutes(),
                            ratio.multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString());
            return new Finding.Match("FUNDS_MOVED_OUT_QUICKLY", explanation, credit.getEventTime(), last,
                    List.copyOf(evidence));
        }
        return new Finding.NoMatch();
    }
}
