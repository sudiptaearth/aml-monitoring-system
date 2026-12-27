package com.fdaml.monitoring.rules;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import tools.jackson.databind.JsonNode;

/**
 * Checks proposed parameters against the version in force: only the numbers may change, and every number must be one
 * the evaluators can use. A currency can't be added or removed this way.
 */
public final class RuleChangeValidator {

    private static final Set<String> WHOLE_NUMBERS = Set.of("minimumCount", "windowHours", "windowMinutes");
    private static final BigDecimal MAX_WINDOW_HOURS = BigDecimal.valueOf(24 * 30);
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000000000");

    private RuleChangeValidator() {
    }

    /** @return what is wrong, in words a user can act on, or empty when the change is acceptable */
    public static Optional<String> problem(JsonNode current, JsonNode proposed) {
        if (current.equals(proposed)) {
            return Optional.of("Nothing has changed");
        }
        return validate(current, proposed);
    }

    public static Optional<String> validate(JsonNode current, JsonNode proposed) {
        Optional<String> problem = compare("", current, proposed);
        if (problem.isPresent()) {
            return problem;
        }
        if (proposed.has("amountFrom") && proposed.has("amountBelow")
                && proposed.path("amountFrom").decimalValue().compareTo(proposed.path("amountBelow").decimalValue()) >= 0) {
            return Optional.of("amountFrom must be lower than amountBelow");
        }
        return Optional.empty();
    }

    private static Optional<String> compare(String name, JsonNode current, JsonNode proposed) {
        if (current.isObject()) {
            if (!proposed.isObject()
                    || !new TreeSet<>(current.propertyNames()).equals(new TreeSet<>(proposed.propertyNames()))) {
                return Optional.of("The rule's parameters can't be added, removed or renamed");
            }
            return current.propertyNames().stream()
                    .map(child -> compare(child, current.path(child), proposed.path(child)))
                    .flatMap(Optional::stream).findFirst();
        }
        if (!current.isNumber()) {
            return current.equals(proposed) ? Optional.empty() : Optional.of(name + " can't be changed");
        }
        if (!proposed.isNumber()) {
            return Optional.of(name + " must be a number");
        }
        BigDecimal value = proposed.decimalValue();
        if (value.signum() <= 0 || value.compareTo(MAX_AMOUNT) > 0) {
            return Optional.of(name + " must be above zero and at most 1,000,000,000,000");
        }
        if (value.stripTrailingZeros().scale() > 2) {
            return Optional.of(name + " can have at most two decimals");
        }
        if (WHOLE_NUMBERS.contains(name) && value.stripTrailingZeros().scale() > 0) {
            return Optional.of(name + " must be a whole number");
        }
        if (WHOLE_NUMBERS.contains(name)) {
            BigDecimal max = "windowMinutes".equals(name) ? MAX_WINDOW_HOURS.multiply(BigDecimal.valueOf(60))
                    : "windowHours".equals(name) ? MAX_WINDOW_HOURS : BigDecimal.valueOf(1000);
            if (value.compareTo(max) > 0) {
                return Optional.of(name + " must be at most " + max.toPlainString());
            }
        }
        if (name.endsWith("Ratio") && value.compareTo(BigDecimal.ONE) > 0) {
            return Optional.of(name + " must be at most 1");
        }
        return Optional.empty();
    }
}
