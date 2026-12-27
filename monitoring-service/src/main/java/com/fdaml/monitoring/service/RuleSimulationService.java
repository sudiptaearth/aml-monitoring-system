package com.fdaml.monitoring.service;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.monitoring.dto.RuleSimulationDto;
import com.fdaml.monitoring.dto.RuleSimulationRequest;
import com.fdaml.monitoring.entity.MonitoredTransaction;
import com.fdaml.monitoring.entity.RuleStatus;
import com.fdaml.monitoring.entity.RuleType;
import com.fdaml.monitoring.entity.RuleVersion;
import com.fdaml.monitoring.repository.MonitoredTransactionRepository;
import com.fdaml.monitoring.repository.RuleVersionRepository;
import com.fdaml.monitoring.rules.Finding;
import com.fdaml.monitoring.rules.RuleEvaluator;
import com.fdaml.monitoring.rules.RuleParameters;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RuleSimulationService {

    private static final int MAX_TRANSACTIONS = 10000;
    private static final int MAX_HISTORY = 20000;
    private static final int MAX_HISTORY_PER_CUSTOMER = 250;
    private final RuleVersionRepository rules;
    private final MonitoredTransactionRepository transactions;
    private final Map<RuleType, RuleEvaluator> evaluators = new EnumMap<>(RuleType.class);

    public RuleSimulationService(RuleVersionRepository rules, MonitoredTransactionRepository transactions,
                                 List<RuleEvaluator> evaluators) {
        this.rules = rules;
        this.transactions = transactions;
        evaluators.forEach(e -> this.evaluators.put(e.type(), e));
    }

    @Transactional(readOnly = true)
    public RuleSimulationDto simulate(String code, RuleSimulationRequest request) {
        if (request.dateFrom().isAfter(request.dateTo()) || request.dateTo().getYear() > 9998
                || request.dateFrom().getYear() < 2000) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "Invalid simulation date range");
        }
        RuleVersion version = rules.findVersion(code, request.version())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (version.getStatus() != RuleStatus.DRAFT) {
            throw new ApiException(ErrorCode.CONFLICT, "Only draft versions can be simulated");
        }
        RuleEvaluator evaluator = evaluators.get(version.getRule().getRuleType());
        if (evaluator == null) {
            throw new ApiException(ErrorCode.CONFLICT, "No evaluator is available for this rule");
        }
        RuleParameters parameters = RuleParameters.parse(version.getParameters());
        Duration window = evaluator.window(parameters);
        Instant from = request.dateFrom().atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant until = request.dateTo().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        List<MonitoredTransaction> selected = transactions
                .findByEventTimeGreaterThanEqualAndEventTimeLessThanOrderByEventTimeAscIdAsc(
                        from, until, PageRequest.of(0, MAX_TRANSACTIONS + 1));
        if (selected.size() > MAX_TRANSACTIONS) {
            throw new ApiException(ErrorCode.BUSINESS_RULE_VIOLATION, "Simulation exceeds 10000 transactions; narrow the date range");
        }
        Map<String, List<MonitoredTransaction>> histories = new HashMap<>();
        Map<LocalDate, Integer> byDay = new TreeMap<>();
        int historyCount = 0;
        int hits = 0;
        int skipped = 0;
        for (MonitoredTransaction current : selected) {
            List<MonitoredTransaction> nearby;
            if (window.isZero()) {
                nearby = List.of(current);
            } else {
                List<MonitoredTransaction> history = histories.get(current.getCustomerId());
                if (history == null) {
                    int remaining = MAX_HISTORY - historyCount;
                    int limit = Math.min(remaining, MAX_HISTORY_PER_CUSTOMER);
                    history = transactions.findByCustomerIdAndEventTimeBetweenOrderByEventTimeAscIdAsc(
                            current.getCustomerId(), from.minus(window), until.plus(window),
                            PageRequest.of(0, limit + 1));
                    if (history.size() > limit) {
                        throw new ApiException(ErrorCode.BUSINESS_RULE_VIOLATION,
                                "Simulation history exceeds its limit; narrow the date range");
                    }
                    historyCount += history.size();
                    histories.put(current.getCustomerId(), history);
                }
                Instant start = current.getEventTime().minus(window);
                Instant end = current.getEventTime().plus(window);
                nearby = history.stream().filter(t -> !t.getEventTime().isBefore(start)
                        && !t.getEventTime().isAfter(end)).toList();
            }
            Finding finding = evaluator.evaluate(current, nearby, parameters);
            if (finding instanceof Finding.Match) {
                hits++;
                byDay.merge(current.getEventTime().atZone(ZoneOffset.UTC).toLocalDate(), 1, Integer::sum);
            } else if (finding instanceof Finding.NotEvaluated) {
                skipped++;
            }
        }
        return new RuleSimulationDto(code, version.getRuleVersion(), request.dateFrom(), request.dateTo(),
                selected.size(), hits, skipped, byDay);
    }
}
