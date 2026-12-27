package com.fdaml.monitoring.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

/** One approved (or historic) set of parameters for a rule. Alerts keep the version that produced them. */
@Entity
@Table(name = "rule_versions")
public class RuleVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "rule_id")
    private MonitoringRule rule;

    @Column(name = "rule_version")
    private int ruleVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private RuleStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity")
    private Severity severity;

    @Column(name = "parameters")
    private String parameters;

    @Column(name = "effective_from")
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "approved_by")
    private String approvedBy;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "change_reason")
    private String changeReason;

    @Column(name = "created_by_name")
    private String createdByName;

    @Column(name = "approved_by_name")
    private String approvedByName;

    protected RuleVersion() {
    }

    /** A proposed change to {@code base}. The date is a placeholder until {@link #activate}. */
    public RuleVersion(RuleVersion base, int ruleVersion, String parameters, String changeReason, String createdBy,
                       String createdByName, LocalDate today, Instant createdAt) {
        this(base, ruleVersion, parameters, changeReason, createdBy, createdByName, today, createdAt, false);
    }

    public RuleVersion(RuleVersion base, int ruleVersion, String parameters, String changeReason, String createdBy,
                       String createdByName, LocalDate today, Instant createdAt, boolean draft) {
        this.rule = base.rule;
        this.severity = base.severity;
        this.ruleVersion = ruleVersion;
        this.status = draft ? RuleStatus.DRAFT : RuleStatus.PENDING_APPROVAL;
        this.parameters = parameters;
        this.changeReason = changeReason;
        this.createdBy = createdBy;
        this.createdByName = createdByName;
        this.effectiveFrom = today;
        this.createdAt = createdAt;
    }

    public RuleVersion(MonitoringRule rule, Severity severity, String parameters, String changeReason, String createdBy,
                       String createdByName, LocalDate today, Instant createdAt) {
        this.rule = rule;
        this.ruleVersion = 1;
        this.severity = severity;
        this.status = RuleStatus.DRAFT;
        this.parameters = parameters;
        this.changeReason = changeReason;
        this.createdBy = createdBy;
        this.createdByName = createdByName;
        this.effectiveFrom = today;
        this.createdAt = createdAt;
    }

    public void submit() {
        status = RuleStatus.PENDING_APPROVAL;
    }

    public void activate(String userId, String displayName, LocalDate from) {
        status = RuleStatus.ACTIVE;
        effectiveFrom = from;
        approvedBy = userId;
        approvedByName = displayName;
    }

    public void reject(String userId, String displayName) {
        status = RuleStatus.REJECTED;
        approvedBy = userId;
        approvedByName = displayName;
    }

    /** {@code lastDay} can be before the first day, when a version is replaced on the day it started. */
    public void retire(LocalDate lastDay) {
        status = RuleStatus.RETIRED;
        effectiveTo = lastDay;
    }

    public String getChangeReason() {
        return changeReason;
    }

    public String getCreatedByName() {
        return createdByName;
    }

    public String getApprovedByName() {
        return approvedByName;
    }

    public Long getId() {
        return id;
    }

    public MonitoringRule getRule() {
        return rule;
    }

    public int getRuleVersion() {
        return ruleVersion;
    }

    public RuleStatus getStatus() {
        return status;
    }

    public Severity getSeverity() {
        return severity;
    }

    public String getParameters() {
        return parameters;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public LocalDate getEffectiveTo() {
        return effectiveTo;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getApprovedBy() {
        return approvedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
