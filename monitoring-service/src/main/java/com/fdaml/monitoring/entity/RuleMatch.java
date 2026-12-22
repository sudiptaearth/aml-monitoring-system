package com.fdaml.monitoring.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** A rule that matched, with the evidence needed to explain it. Unpublished until the broker confirms. */
@Entity
@Table(name = "rule_matches")
public class RuleMatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id")
    private String matchId;

    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "customer_id")
    private String customerId;

    @Column(name = "rule_code")
    private String ruleCode;

    @Column(name = "rule_name")
    private String ruleName;

    @Column(name = "rule_version")
    private int ruleVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity")
    private Severity severity;

    @Column(name = "reason_code")
    private String reasonCode;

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

    @Column(name = "transaction_ids")
    private String transactionIds;

    @Column(name = "matched_at")
    private Instant matchedAt;

    @Column(name = "correlation_id")
    private String correlationId;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected RuleMatch() {
    }

    public RuleMatch(String matchId, String transactionId, String customerId, String ruleCode,
            String ruleName, int ruleVersion, Severity severity, String reasonCode,
            String explanation, String parameters, Instant windowStart, Instant windowEnd,
            int transactionCount, String transactionIds, Instant matchedAt, String correlationId) {
        this.matchId = matchId;
        this.transactionId = transactionId;
        this.customerId = customerId;
        this.ruleCode = ruleCode;
        this.ruleName = ruleName;
        this.ruleVersion = ruleVersion;
        this.severity = severity;
        this.reasonCode = reasonCode;
        this.explanation = explanation;
        this.parameters = parameters;
        this.windowStart = windowStart;
        this.windowEnd = windowEnd;
        this.transactionCount = transactionCount;
        this.transactionIds = transactionIds;
        this.matchedAt = matchedAt;
        this.correlationId = correlationId;
    }

    public void markPublished(Instant at) {
        this.publishedAt = at;
    }

    public Long getId() {
        return id;
    }

    public String getMatchId() {
        return matchId;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getRuleCode() {
        return ruleCode;
    }

    public String getRuleName() {
        return ruleName;
    }

    public int getRuleVersion() {
        return ruleVersion;
    }

    public Severity getSeverity() {
        return severity;
    }

    public String getReasonCode() {
        return reasonCode;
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

    public String getTransactionIds() {
        return transactionIds;
    }

    public Instant getMatchedAt() {
        return matchedAt;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}
