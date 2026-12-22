package com.fdaml.transaction.rules;

/** One failed check: the field and a stable reason code. Never includes the submitted value. */
public record Violation(String field, String reasonCode) {

    public static final String MISSING_FIELD = "MISSING_FIELD";
    public static final String INVALID_FORMAT = "INVALID_FORMAT";
    public static final String INVALID_AMOUNT = "INVALID_AMOUNT";
    public static final String INVALID_CURRENCY = "INVALID_CURRENCY";
    public static final String UNSUPPORTED_VALUE = "UNSUPPORTED_VALUE";
    public static final String MISSING_TIMEZONE = "MISSING_TIMEZONE";
    public static final String FUTURE_TIMESTAMP = "FUTURE_TIMESTAMP";
    public static final String TIMESTAMP_OUT_OF_RANGE = "TIMESTAMP_OUT_OF_RANGE";

    @Override
    public String toString() {
        return field + ":" + reasonCode;
    }
}
