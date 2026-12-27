package com.fdaml.alert.service;

import com.fdaml.alert.entity.Alert;
import com.fdaml.alert.entity.AlertEvidence;
import com.fdaml.alert.entity.AlertStatus;
import com.fdaml.alert.entity.AlertTransaction;
import com.fdaml.alert.repository.AlertEvidenceRepository;
import com.fdaml.alert.repository.AlertRepository;
import com.fdaml.alert.repository.AlertTransactionRepository;
import com.fdaml.common.events.AlertCreatedV1;
import com.fdaml.common.events.CustomerRiskPolicy;
import com.fdaml.common.events.RuleMatchedV1;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns rule matches into alerts (FR-ALERT-1, FR-ALERT-2). A match joins an open alert for the same customer, rule
 * and rule version when its activity is within the deduplication window of that alert; otherwise it opens a new one.
 * The window uses transaction time, so loading old data at once groups it the same way as receiving it live.
 */
@Service
public class AlertRecorder {

    private final AlertRepository alerts;
    private final AlertEvidenceRepository evidence;
    private final AlertTransactionRepository transactions;
    private final Clock clock;
    private final Duration dedupWindow;

    public AlertRecorder(AlertRepository alerts, AlertEvidenceRepository evidence,
                         AlertTransactionRepository transactions, Clock clock,
                         @Value("${fdaml.alert.dedup-window-days}") int dedupWindowDays) {
        this.alerts = alerts;
        this.evidence = evidence;
        this.transactions = transactions;
        this.clock = clock;
        this.dedupWindow = Duration.ofDays(dedupWindowDays);
    }

    /**
     * Records the match once.
     *
     * @return the event to announce if this match's alert is new and has not been announced yet
     */
    @Transactional
    public Optional<AlertCreatedV1> record(RuleMatchedV1 match, String correlationId) {
        Alert alert = evidence.findByMatchId(match.matchId())
                .map(e -> alerts.findById(e.getAlertId()).orElseThrow())
                .orElseGet(() -> store(match, correlationId));
        if (alert.getAnnouncedAt() != null) {
            return Optional.empty();
        }
        return Optional.of(new AlertCreatedV1(alert.alertId(), alert.getCustomerId(),
                transactions.findByAlertIdOrderByEventTimeAscIdAsc(alert.getId()).stream()
                        .map(AlertTransaction::getTransactionId).toList(),
                alert.getRuleCode(), alert.getRuleVersion(), alert.getSeverity().name(), alert.getReasonCode(),
                alert.getCreatedAt()));
    }

    @Transactional
    public void markAnnounced(String alertId) {
        Alert.databaseId(alertId).flatMap(alerts::findById).ifPresent(a -> a.markAnnounced(clock.instant()));
    }

    private Alert store(RuleMatchedV1 match, String correlationId) {
        Instant now = clock.instant();
        Optional<Alert> open = CustomerRiskPolicy.RULE_CODE.equals(match.ruleCode()) ? Optional.empty()
                : alerts.findJoinable(match.customerId(), match.ruleCode(), match.ruleVersion(),
                        AlertStatus.OPEN, match.windowStart().minus(dedupWindow), match.windowEnd().plus(dedupWindow))
                        .stream().findFirst();
        open.ifPresent(a -> a.addMatch(match, now));
        Alert alert = open.orElseGet(() -> alerts.save(new Alert(match, now)));

        evidence.save(new AlertEvidence(alert.getId(), match, correlationId));
        Set<String> known = transactions.findByAlertIdOrderByEventTimeAscIdAsc(alert.getId()).stream()
                .map(AlertTransaction::getTransactionId).collect(Collectors.toSet());
        match.transactions().stream().filter(t -> known.add(t.transactionId()))
                .forEach(t -> transactions.save(new AlertTransaction(alert.getId(), t)));
        return alert;
    }
}
