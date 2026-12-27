package com.fdaml.monitoring.service;

import com.fdaml.common.events.RuleMatchedV1;
import com.fdaml.common.events.CustomerRiskPolicy;
import com.fdaml.common.events.TransactionReceivedV1;
import com.fdaml.monitoring.entity.MonitoredTransaction;
import com.fdaml.monitoring.entity.MonitoringResult;
import com.fdaml.monitoring.entity.RuleMatch;
import com.fdaml.monitoring.entity.RuleStatus;
import com.fdaml.monitoring.entity.RuleType;
import com.fdaml.monitoring.entity.RuleVersion;
import com.fdaml.monitoring.entity.Severity;
import com.fdaml.monitoring.repository.MonitoredTransactionRepository;
import com.fdaml.monitoring.repository.MonitoringResultRepository;
import com.fdaml.monitoring.repository.RuleMatchRepository;
import com.fdaml.monitoring.repository.RuleVersionRepository;
import com.fdaml.monitoring.rules.Finding;
import com.fdaml.monitoring.rules.RuleEvaluator;
import com.fdaml.monitoring.rules.RuleParameters;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Applies the active, effective-dated rules to each transaction exactly once and records the outcome (§6, §7). */
@Service
public class TransactionMonitor {

    private static final Logger log = LoggerFactory.getLogger(TransactionMonitor.class);
    /** Evidence lists at most this many transactions; the match still records the full count. */
    static final int MAX_EVIDENCE = 25;
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();

    private final MonitoredTransactionRepository transactions;
    private final MonitoringResultRepository results;
    private final RuleMatchRepository matches;
    private final RuleVersionRepository rules;
    private final Map<RuleType, RuleEvaluator> evaluators = new EnumMap<>(RuleType.class);
    private final Clock clock;
    private final CustomerRiskClient customerRisk;

    public TransactionMonitor(MonitoredTransactionRepository transactions, MonitoringResultRepository results,
                              RuleMatchRepository matches, RuleVersionRepository rules,
                              List<RuleEvaluator> evaluators, Clock clock, CustomerRiskClient customerRisk) {
        this.transactions = transactions;
        this.results = results;
        this.matches = matches;
        this.rules = rules;
        evaluators.forEach(e -> this.evaluators.put(e.type(), e));
        this.clock = clock;
        this.customerRisk = customerRisk;
    }

    /** Stores and evaluates the transaction. Does nothing if it was already evaluated. */
    @Transactional
    public void evaluate(TransactionReceivedV1 event, String correlationId) {
        if (transactions.existsByTransactionId(event.transactionId())) {
            return;
        }
        CustomerRiskClient.Snapshot risk = customerRisk.enabled() ? customerRisk.current(event.customerId()) : null;
        MonitoredTransaction current = transactions.saveAndFlush(new MonitoredTransaction(event.transactionId(),
                event.sourceEventId(), event.customerId(), event.transactionType(), event.channel(),
                event.direction(), event.amount(), event.currency(), event.transactionTimestamp()));

        List<String> evaluated = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        boolean matched = false;
        LocalDate eventDate = event.transactionTimestamp().atZone(ZoneOffset.UTC).toLocalDate();
        List<RuleVersion> activeRules = rules.findByStatusIn(List.of(RuleStatus.ACTIVE, RuleStatus.RETIRED));
        if (risk != null && activeRules.stream().anyMatch(rule ->
                CustomerRiskPolicy.RULE_CODE.equalsIgnoreCase(rule.getRule().getRuleCode()))) {
            throw new IllegalStateException("Customer risk policy code conflicts with a configured rule");
        }
        for (RuleVersion rule : activeRules) {
            if (eventDate.isBefore(rule.getEffectiveFrom())
                    || (rule.getEffectiveTo() != null && eventDate.isAfter(rule.getEffectiveTo()))) {
                continue;
            }
            String label = rule.getRule().getRuleCode() + " v" + rule.getRuleVersion();
            RuleEvaluator evaluator = evaluators.get(rule.getRule().getRuleType());
            RuleParameters parameters;
            Duration window;
            try {
                parameters = RuleParameters.parse(rule.getParameters());
                window = evaluator.window(parameters);
            } catch (RuntimeException ex) {
                warnings.add(misconfigured(label, ex));
                continue;
            }
            List<MonitoredTransaction> nearby = window.isZero() ? List.of(current)
                    : transactions.findByCustomerIdAndEventTimeBetweenOrderByEventTimeAscIdAsc(event.customerId(),
                            event.transactionTimestamp().minus(window), event.transactionTimestamp().plus(window));
            Finding finding;
            try {
                finding = evaluator.evaluate(current, nearby, parameters);
            } catch (RuntimeException ex) {
                warnings.add(misconfigured(label, ex));
                continue;
            }
            switch (finding) {
                case Finding.NoMatch ignored -> evaluated.add(label);
                case Finding.NotEvaluated skipped -> warnings.add(label + ": " + skipped.reason());
                case Finding.Match match -> {
                    evaluated.add(label);
                    matched = true;
                    matches.save(toEntity(rule, match, current, correlationId));
                }
            }
        }
        if (risk != null) {
            evaluated.add(CustomerRiskPolicy.RULE_CODE + " v" + CustomerRiskPolicy.VERSION);
            if ("HIGH".equals(risk.riskBand()) || "VERY_HIGH".equals(risk.riskBand())) {
                matched = true;
                matches.save(new RuleMatch(UUID.randomUUID().toString(), current.getTransactionId(),
                        current.getCustomerId(), CustomerRiskPolicy.RULE_CODE, "High Customer Risk",
                        CustomerRiskPolicy.VERSION, Severity.HIGH, "HIGH_CUSTOMER_RISK",
                        "Customer risk is " + risk.riskBand() + " with score " + risk.riskScore()
                                + " at monitoring time.", JSON.writeValueAsString(risk), current.getEventTime(),
                        current.getEventTime(), 1, current.getTransactionId(), clock.instant(), correlationId));
            }
        }
        results.save(new MonitoringResult(event.transactionId(), event.customerId(),
                matched ? MonitoringResult.MATCHED : MonitoringResult.NO_MATCH, String.join(", ", evaluated),
                warnings.isEmpty() ? null : clip(String.join("; ", warnings), 1000), clock.instant(), correlationId));
    }

    @Transactional(readOnly = true)
    public List<RuleMatchedV1> unpublishedMatches(String transactionId) {
        return matches.findByTransactionIdAndPublishedAtIsNullOrderById(transactionId).stream()
                .map(this::toEvent).toList();
    }

    @Transactional
    public void markPublished(String transactionId, String matchId) {
        Instant now = clock.instant();
        matches.findByTransactionIdAndPublishedAtIsNullOrderById(transactionId).stream()
                .filter(m -> m.getMatchId().equals(matchId)).forEach(m -> m.markPublished(now));
    }

    private RuleMatch toEntity(RuleVersion rule, Finding.Match match, MonitoredTransaction current,
                               String correlationId) {
        return new RuleMatch(UUID.randomUUID().toString(), current.getTransactionId(), current.getCustomerId(),
                rule.getRule().getRuleCode(), rule.getRule().getRuleName(), rule.getRuleVersion(), rule.getSeverity(),
                match.reasonCode(), match.explanation(), rule.getParameters(), match.windowStart(), match.windowEnd(),
                match.transactions().size(), evidenceIds(match.transactions(), current), clock.instant(),
                correlationId);
    }

    /** The most recent ones when there are too many, but always including the transaction that triggered the match. */
    private static String evidenceIds(List<MonitoredTransaction> all, MonitoredTransaction current) {
        List<MonitoredTransaction> kept = all;
        if (all.size() > MAX_EVIDENCE) {
            kept = new ArrayList<>(all.subList(all.size() - MAX_EVIDENCE, all.size()));
            if (!kept.contains(current)) {
                kept.set(0, current);
            }
        }
        return kept.stream().map(MonitoredTransaction::getTransactionId).collect(Collectors.joining(","));
    }

    private RuleMatchedV1 toEvent(RuleMatch m) {
        List<RuleMatchedV1.TransactionEvidence> evidence = transactions
                .findByTransactionIdIn(Arrays.asList(m.getTransactionIds().split(","))).stream()
                .sorted(Comparator.comparing(MonitoredTransaction::getEventTime).thenComparing(MonitoredTransaction::getId))
                .map(t -> new RuleMatchedV1.TransactionEvidence(t.getTransactionId(), t.getSourceEventId(),
                        t.getEventTime(), t.getAmount(), t.getCurrency(), t.getTransactionType(), t.getChannel(),
                        t.getDirection()))
                .toList();
        return new RuleMatchedV1(m.getMatchId(), m.getCustomerId(), m.getTransactionId(), m.getRuleCode(),
                m.getRuleName(), m.getRuleVersion(), m.getSeverity().name(), m.getReasonCode(), m.getExplanation(),
                m.getParameters(), m.getWindowStart(), m.getWindowEnd(), m.getMatchedAt(), m.getTransactionCount(),
                evidence);
    }

    private static String misconfigured(String label, RuntimeException ex) {
        log.error("Rule {} could not be evaluated", label, ex);
        return label + ": could not be evaluated, check its parameters";
    }

    private static String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
