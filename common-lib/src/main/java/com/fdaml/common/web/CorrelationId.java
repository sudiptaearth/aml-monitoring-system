package com.fdaml.common.web;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Correlation-ID conventions shared by the gateway, services, logs and events.
 * Every request carries {@value #HEADER}; the value is also put in the logging MDC under {@value #MDC_KEY}.
 */
public final class CorrelationId {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    /** Accept only short, log-safe values from callers; anything else is replaced. */
    private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    private CorrelationId() {
    }

    public static String newId() {
        return "corr-" + UUID.randomUUID();
    }

    /** Returns the incoming value when it is safe to log and echo, otherwise a fresh ID. */
    public static String sanitizeOrCreate(String incoming) {
        if (incoming != null && SAFE.matcher(incoming).matches()) {
            return incoming;
        }
        return newId();
    }
}
