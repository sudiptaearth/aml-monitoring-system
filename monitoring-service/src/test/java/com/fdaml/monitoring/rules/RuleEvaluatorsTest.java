package com.fdaml.monitoring.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.fdaml.monitoring.entity.MonitoredTransaction;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RuleEvaluatorsTest {

    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");
    private static final RuleParameters HIGH_VALUE = RuleParameters.parse("{\"thresholds\":{\"INR\":1000000,\"USD\":12000}}");
    private static final RuleParameters STRUCTURING = RuleParameters.parse("""
            {"transactionType":"CASH_DEPOSIT","currency":"INR","amountFrom":40000,"amountBelow":50000,
             "minimumCount":4,"windowHours":48}""");
    private static final RuleParameters RAPID = RuleParameters.parse("""
            {"minimumIncoming":{"INR":500000},"minimumOutflowRatio":0.8,"windowMinutes":60}""");

    private static MonitoredTransaction txn(String id, String type, String direction, String amount, String currency,
                                            long minutes) {
        return new MonitoredTransaction(id, "ev-" + id, "CUS-1", type, "BRANCH", direction, new BigDecimal(amount),
                currency, T0.plusSeconds(minutes * 60));
    }

    private static MonitoredTransaction deposit(String id, String amount, long hours) {
        return txn(id, "CASH_DEPOSIT", "INCOMING", amount, "INR", hours * 60);
    }

    @Test
    void highValueMatchesAtTheThresholdAndNotBelowIt() {
        var evaluator = new HighValueEvaluator();
        var at = txn("a", "WIRE", "OUTGOING", "1000000.00", "INR", 0);
        var below = txn("b", "WIRE", "OUTGOING", "999999.99", "INR", 0);
        var usd = txn("c", "WIRE", "OUTGOING", "12000.00", "USD", 0);

        assertThat(evaluator.evaluate(at, List.of(at), HIGH_VALUE)).isInstanceOfSatisfying(Finding.Match.class, m -> {
            assertThat(m.reasonCode()).isEqualTo("AMOUNT_AT_OR_ABOVE_THRESHOLD");
            assertThat(m.explanation())
                    .isEqualTo("Outgoing wire of 1,000,000.00 INR is at or above the review threshold of 1,000,000.00 INR.");
        });
        assertThat(evaluator.evaluate(below, List.of(below), HIGH_VALUE)).isInstanceOf(Finding.NoMatch.class);
        assertThat(evaluator.evaluate(usd, List.of(usd), HIGH_VALUE)).isInstanceOf(Finding.Match.class);
    }

    @Test
    void highValueSaysSoWhenItHasNoThresholdForACurrency() {
        var gbp = txn("a", "WIRE", "OUTGOING", "9000000", "GBP", 0);
        assertThat(new HighValueEvaluator().evaluate(gbp, List.of(gbp), HIGH_VALUE))
                .isEqualTo(new Finding.NotEvaluated("no threshold for GBP"));
    }

    @Test
    void structuringNeedsTheMinimumCountInsideOneWindow() {
        var evaluator = new StructuringEvaluator();
        var a = deposit("a", "45000", 0);
        var b = deposit("b", "49999.99", 20);
        var c = deposit("c", "40000", 40);
        var onTheEdge = deposit("d", "47000", 48);
        var tooLate = deposit("e", "47000", 49);

        assertThat(evaluator.evaluate(c, List.of(a, b, c), STRUCTURING)).isInstanceOf(Finding.NoMatch.class);
        assertThat(evaluator.evaluate(tooLate, List.of(a, b, c, tooLate), STRUCTURING)).isInstanceOf(Finding.NoMatch.class);
        assertThat(evaluator.evaluate(onTheEdge, List.of(a, b, c, onTheEdge), STRUCTURING))
                .isInstanceOfSatisfying(Finding.Match.class, m -> {
                    assertThat(m.transactions()).containsExactly(a, b, c, onTheEdge);
                    assertThat(m.explanation()).startsWith("4 cash deposits").contains("181,999.99 INR in total");
                });
    }

    @Test
    void structuringIgnoresAmountsOutsideTheBandAndOtherTypes() {
        var evaluator = new StructuringEvaluator();
        var last = deposit("d", "45000", 3);
        var others = List.of(deposit("a", "50000", 0), deposit("b", "39999.99", 1),
                txn("c", "TRANSFER", "INCOMING", "45000", "INR", 120), last);
        assertThat(evaluator.evaluate(last, others, STRUCTURING)).isInstanceOf(Finding.NoMatch.class);
        var full = deposit("x", "50000", 4);
        var four = IntStream.range(0, 4).mapToObj(i -> deposit("n" + i, "45000", i)).toList();
        assertThat(evaluator.evaluate(full, four, STRUCTURING)).isInstanceOf(Finding.NoMatch.class);
    }

    @Test
    void structuringStillMatchesWhenTheEarliestDepositArrivesLast() {
        var late = deposit("a", "45000", 0);
        var all = List.of(late, deposit("b", "45000", 5), deposit("c", "45000", 10), deposit("d", "45000", 15));
        assertThat(new StructuringEvaluator().evaluate(late, all, STRUCTURING)).isInstanceOf(Finding.Match.class);
    }

    @Test
    void rapidMovementMatchesFromEitherSide() {
        var evaluator = new RapidMovementEvaluator();
        var in = txn("in", "WIRE", "INCOMING", "800000", "INR", 0);
        var out1 = txn("o1", "WIRE", "OUTGOING", "400000", "INR", 10);
        var out2 = txn("o2", "WIRE", "OUTGOING", "240000", "INR", 60);
        var all = List.of(in, out1, out2);

        assertThat(evaluator.evaluate(out1, List.of(in, out1), RAPID)).isInstanceOf(Finding.NoMatch.class);
        for (var current : all) {
            assertThat(evaluator.evaluate(current, all, RAPID)).isInstanceOfSatisfying(Finding.Match.class, m -> {
                assertThat(m.transactions()).containsExactly(in, out1, out2);
                assertThat(m.explanation()).contains("(80%) went out again within 60 minutes");
            });
        }
    }

    @Test
    void rapidMovementIgnoresLateSmallOrOtherCurrencyOutflows() {
        var evaluator = new RapidMovementEvaluator();
        var in = txn("in", "WIRE", "INCOMING", "800000", "INR", 0);
        var late = txn("o", "WIRE", "OUTGOING", "800000", "INR", 61);
        var before = txn("p", "WIRE", "OUTGOING", "800000", "INR", -1);
        assertThat(evaluator.evaluate(late, List.of(before, in, late), RAPID)).isInstanceOf(Finding.NoMatch.class);
        assertThat(evaluator.evaluate(before, List.of(before, in), RAPID)).isInstanceOf(Finding.NoMatch.class);
        var smallIn = txn("s", "WIRE", "INCOMING", "499999", "INR", 0);
        var out = txn("t", "WIRE", "OUTGOING", "499999", "INR", 5);
        assertThat(evaluator.evaluate(out, List.of(smallIn, out), RAPID)).isInstanceOf(Finding.NoMatch.class);
    }
}
