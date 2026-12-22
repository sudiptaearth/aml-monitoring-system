package com.fdaml.transaction.rules;

import com.fdaml.transaction.dto.TransactionEventRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Validates and normalises a transaction event (§6, FR-TXN-2). It collects every failed check rather than
 * stopping at the first, so the quarantine record says everything that is wrong.
 */
@Component
public class TransactionValidator {

    public static final Set<String> TRANSACTION_TYPES = Set.of(
            "TRANSFER", "PAYMENT", "CARD_PAYMENT", "CASH_DEPOSIT", "CASH_WITHDRAWAL", "WIRE");
    public static final Set<String> CHANNELS = Set.of("ONLINE", "MOBILE", "BRANCH", "ATM", "POS", "API");
    public static final Set<String> DIRECTIONS = Set.of("INCOMING", "OUTGOING");

    /** Letters, digits and . _ : - only, starting with a letter or digit. */
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:-]*");
    /** DECIMAL(19,2) leaves 17 digits before the point. */
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");
    private static final Instant EARLIEST = Instant.parse("2000-01-01T00:00:00Z");
    private static final Duration CLOCK_SKEW = Duration.ofMinutes(5);

    private final Clock clock;

    public TransactionValidator(Clock clock) {
        this.clock = clock;
    }

    public Result validate(TransactionEventRequest r) {
        List<Violation> v = new ArrayList<>();
        String eventId = identifier("eventId", r.eventId(), 100, v);
        String transactionId = identifier("transactionId", r.transactionId(), 80, v);
        String customerId = identifier("customerId", r.customerId(), 80, v);
        Instant eventTime = timestamp(r.transactionTimestamp(), v);
        BigDecimal amount = amount(r.amount(), v);
        String currency = currency(r.currency(), v);
        String type = code("transactionType", r.transactionType(), TRANSACTION_TYPES, v);
        String channel = code("channel", r.channel(), CHANNELS, v);
        String direction = code("direction", r.direction(), DIRECTIONS, v);
        if (!v.isEmpty()) {
            return new Result(null, List.copyOf(v));
        }
        return new Result(new NormalisedTransaction(eventId, transactionId, customerId, eventTime, amount, currency,
                type, channel, direction), List.of());
    }

    private static String identifier(String field, String value, int maxLength, List<Violation> v) {
        if (value == null || value.isBlank()) {
            v.add(new Violation(field, Violation.MISSING_FIELD));
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength || !IDENTIFIER.matcher(trimmed).matches()) {
            v.add(new Violation(field, Violation.INVALID_FORMAT));
            return null;
        }
        return trimmed;
    }

    private Instant timestamp(String value, List<Violation> v) {
        if (value == null || value.isBlank()) {
            v.add(new Violation("transactionTimestamp", Violation.MISSING_FIELD));
            return null;
        }
        Instant instant;
        try {
            instant = OffsetDateTime.parse(value.trim()).toInstant();
        } catch (DateTimeParseException ex) {
            // A local date-time with no offset is ambiguous, so it is refused rather than guessed.
            boolean noOffset = value.trim().matches("\\d{4}-\\d{2}-\\d{2}T[0-9:.]+");
            v.add(new Violation("transactionTimestamp", noOffset ? Violation.MISSING_TIMEZONE : Violation.INVALID_FORMAT));
            return null;
        }
        if (instant.isAfter(clock.instant().plus(CLOCK_SKEW))) {
            v.add(new Violation("transactionTimestamp", Violation.FUTURE_TIMESTAMP));
            return null;
        }
        if (instant.isBefore(EARLIEST)) {
            v.add(new Violation("transactionTimestamp", Violation.TIMESTAMP_OUT_OF_RANGE));
            return null;
        }
        return instant.truncatedTo(ChronoUnit.MICROS);
    }

    private static BigDecimal amount(BigDecimal value, List<Violation> v) {
        if (value == null) {
            v.add(new Violation("amount", Violation.MISSING_FIELD));
            return null;
        }
        if (value.signum() <= 0 || value.stripTrailingZeros().scale() > 2 || value.compareTo(MAX_AMOUNT) > 0) {
            v.add(new Violation("amount", Violation.INVALID_AMOUNT));
            return null;
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static String currency(String value, List<Violation> v) {
        if (value == null || value.isBlank()) {
            v.add(new Violation("currency", Violation.MISSING_FIELD));
            return null;
        }
        String code = value.trim().toUpperCase(Locale.ROOT);
        try {
            if (code.length() == 3 && Currency.getInstance(code).getCurrencyCode().equals(code)) {
                return code;
            }
        } catch (IllegalArgumentException ex) {
            // falls through to the violation below
        }
        v.add(new Violation("currency", Violation.INVALID_CURRENCY));
        return null;
    }

    private static String code(String field, String value, Set<String> allowed, List<Violation> v) {
        if (value == null || value.isBlank()) {
            v.add(new Violation(field, Violation.MISSING_FIELD));
            return null;
        }
        String code = value.trim().toUpperCase(Locale.ROOT);
        if (!allowed.contains(code)) {
            v.add(new Violation(field, Violation.UNSUPPORTED_VALUE));
            return null;
        }
        return code;
    }

    public record Result(NormalisedTransaction transaction, List<Violation> violations) {

        public boolean valid() {
            return violations.isEmpty();
        }
    }
}
