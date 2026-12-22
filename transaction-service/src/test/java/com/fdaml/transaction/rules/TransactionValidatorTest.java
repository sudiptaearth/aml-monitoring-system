package com.fdaml.transaction.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.fdaml.transaction.dto.TransactionEventRequest;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class TransactionValidatorTest {

    private final TransactionValidator validator =
            new TransactionValidator(Clock.fixed(Instant.parse("2026-12-21T12:00:00Z"), ZoneOffset.UTC));

    private static TransactionEventRequest event(String timestamp, String amount, String currency) {
        return new TransactionEventRequest(" txn-event-90018 ", "TXN-782910", "CUS-10025", timestamp,
                amount == null ? null : new BigDecimal(amount), currency, "transfer", "Online", "OUTGOING");
    }

    @Test
    void normalisesTimeToUtcAmountToTwoDecimalsAndCodesToUpperCase() {
        var result = validator.validate(event("2026-10-24T06:45:00+05:30", "185000.5", "inr"));

        assertThat(result.valid()).isTrue();
        NormalisedTransaction t = result.transaction();
        assertThat(t.sourceEventId()).isEqualTo("txn-event-90018");
        assertThat(t.eventTime()).isEqualTo(Instant.parse("2026-10-24T01:15:00Z"));
        assertThat(t.amount()).isEqualByComparingTo("185000.50");
        assertThat(t.amount().scale()).isEqualTo(2);
        assertThat(t.currency()).isEqualTo("INR");
        assertThat(t.transactionType()).isEqualTo("TRANSFER");
        assertThat(t.channel()).isEqualTo("ONLINE");
    }

    @Test
    void reportsEveryProblemNotJustTheFirst() {
        var result = validator.validate(new TransactionEventRequest(null, "TXN 1", "CUS-1", "yesterday",
                new BigDecimal("-5"), "XYZ", "GIFT", "ONLINE", "SIDEWAYS"));

        assertThat(result.valid()).isFalse();
        assertThat(result.violations()).extracting(Violation::toString).containsExactly(
                "eventId:MISSING_FIELD", "transactionId:INVALID_FORMAT", "transactionTimestamp:INVALID_FORMAT",
                "amount:INVALID_AMOUNT", "currency:INVALID_CURRENCY", "transactionType:UNSUPPORTED_VALUE",
                "direction:UNSUPPORTED_VALUE");
    }

    @Test
    void refusesTimesWithoutAnOffsetAndTimesInTheFuture() {
        assertThat(validator.validate(event("2026-10-24T01:15:00", "10", "INR")).violations())
                .containsExactly(new Violation("transactionTimestamp", Violation.MISSING_TIMEZONE));
        assertThat(validator.validate(event("2026-12-22T00:00:00Z", "10", "INR")).violations())
                .containsExactly(new Violation("transactionTimestamp", Violation.FUTURE_TIMESTAMP));
    }

    @Test
    void refusesFractionsOfAPennyAndAmountsTooLargeForDecimal19_2() {
        assertThat(validator.validate(event("2026-10-24T01:15:00Z", "10.005", "INR")).valid()).isFalse();
        assertThat(validator.validate(event("2026-10-24T01:15:00Z", "100000000000000000.00", "INR")).valid())
                .isFalse();
        assertThat(validator.validate(event("2026-10-24T01:15:00Z", "10.500", "INR")).valid()).isTrue();
    }
}
