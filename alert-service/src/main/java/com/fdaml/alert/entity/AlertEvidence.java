package com.fdaml.alert.entity;

import com.fdaml.common.events.RuleMatchedV1;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** One rule match behind an alert: what was found, with the thresholds in force at the time. */
@Entity
@Table(name = "alert_evidence")
public class AlertEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alert_id")
    private Long alertId;

    @Column(name = "match_id")
    private String matchId;

    @Column(name = "trigger_txn_id")
    private String triggerTransactionId;

    @Column(name = "explanation")
    private String explanation;

    @Column(name = "parameters")
    private String parameters;

    @Column(name = "window_start")
    private Instant windowStart;

    @Column(name = "window_end")
    private Instant windowEnd;

    @Column(name = "transaction_count")
    private int transactionCount;

    @Column(name = "matched_at")
    private Instant matchedAt;

    @Column(name = "correlation_id")
    private String correlationId;

    protected AlertEvidence() {
    }

    public AlertEvidence(Long alertId, RuleMatchedV1 match, String correlationId) {
        this.alertId = alertId;
        this.matchId = match.matchId();
        this.triggerTransactionId = match.triggeringTransactionId();
        this.explanation = match.explanation();
        this.parameters = match.parameters();
        this.windowStart = match.windowStart();
        this.windowEnd = match.windowEnd();
        this.transactionCount = match.transactionCount();
        this.matchedAt = match.matchedAt();
        this.correlationId = correlationId;
    }

    public Long getId() {
        return id;
    }

    public Long getAlertId() {
        return alertId;
    }

    public String getMatchId() {
        return matchId;
    }

    public String getTriggerTransactionId() {
        return triggerTransactionId;
    }

    public String getExplanation() {
        return explanation;
    }

    public String getParameters() {
        return parameters;
    }

    public Instant getWindowStart() {
        return windowStart;
    }

    public Instant getWindowEnd() {
        return windowEnd;
    }

    public int getTransactionCount() {
        return transactionCount;
    }

    public Instant getMatchedAt() {
        return matchedAt;
    }

    public String getCorrelationId() {
        return correlationId;
    }
}
