package com.fdaml.monitoring.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** What was checked for one transaction, whether or not a rule matched. */
@Entity
@Table(name = "monitoring_results")
public class MonitoringResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "customer_id")
    private String customerId;

    @Column(name = "outcome")
    private String outcome;

    @Column(name = "rules_evaluated")
    private String rulesEvaluated;

    @Column(name = "warnings")
    private String warnings;

    @Column(name = "evaluated_at")
    private Instant evaluatedAt;

    @Column(name = "correlation_id")
    private String correlationId;

    @Column(name = "announced_at")
    private Instant announcedAt;

    protected MonitoringResult() {
    }

    public MonitoringResult(String transactionId, String customerId, String outcome, String rulesEvaluated,
            String warnings, Instant evaluatedAt, String correlationId) {
        this.transactionId = transactionId;
        this.customerId = customerId;
        this.outcome = outcome;
        this.rulesEvaluated = rulesEvaluated;
        this.warnings = warnings;
        this.evaluatedAt = evaluatedAt;
        this.correlationId = correlationId;
    }

    public static final String MATCHED = "MATCHED";
    public static final String NO_MATCH = "NO_MATCH";

    public Long getId() {
        return id;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getOutcome() {
        return outcome;
    }

    public String getRulesEvaluated() {
        return rulesEvaluated;
    }

    public String getWarnings() {
        return warnings;
    }

    public Instant getEvaluatedAt() {
        return evaluatedAt;
    }

    public String getCorrelationId() {
        return correlationId;
    }
}
