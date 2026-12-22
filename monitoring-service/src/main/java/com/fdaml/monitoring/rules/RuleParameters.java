package com.fdaml.monitoring.rules;

import java.math.BigDecimal;
import java.util.Optional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Typed access to a rule version's JSON parameters. A missing or malformed value is an error, never a default. */
public final class RuleParameters {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final JsonNode root;

    private RuleParameters(JsonNode root) {
        this.root = root;
    }

    public static RuleParameters parse(String json) {
        return new RuleParameters(JSON.readTree(json));
    }

    public String text(String name) {
        JsonNode n = root.path(name);
        if (!n.isString()) {
            throw new IllegalArgumentException("Rule parameter '" + name + "' must be text");
        }
        return n.stringValue();
    }

    public BigDecimal decimal(String name) {
        return number(root.path(name), name);
    }

    public int integer(String name) {
        return decimal(name).intValueExact();
    }

    /** A per-currency amount, empty when the rule has no value for that currency. */
    public Optional<BigDecimal> forCurrency(String name, String currency) {
        JsonNode map = root.path(name);
        if (!map.isObject()) {
            throw new IllegalArgumentException("Rule parameter '" + name + "' must list amounts by currency");
        }
        return map.has(currency) ? Optional.of(number(map.path(currency), name + "." + currency)) : Optional.empty();
    }

    private static BigDecimal number(JsonNode n, String name) {
        if (!n.isNumber()) {
            throw new IllegalArgumentException("Rule parameter '" + name + "' must be a number");
        }
        return new BigDecimal(n.asString());
    }
}
