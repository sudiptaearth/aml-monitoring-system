package com.fdaml.alert.entity;

import com.fdaml.common.events.RuleMatchedV1;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Optional;

/** An indication that a customer's activity needs review, never proof of wrongdoing (§7). */
@Entity
@Table(name = "alerts")
public class Alert {

    private static final String PREFIX = "AL-";
    private static final long OFFSET = 10_000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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

    @Column(name = "severity_rank")
    private int severityRank;

    @Column(name = "reason_code")
    private String reasonCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private AlertStatus status;

    @Column(name = "assignee")
    private String assignee;

    @Column(name = "assignee_name")
    private String assigneeName;

    @Column(name = "case_id")
    private String caseId;

    @Column(name = "match_count")
    private int matchCount;

    @Column(name = "first_activity_at")
    private Instant firstActivityAt;

    @Column(name = "last_activity_at")
    private Instant lastActivityAt;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "announced_at")
    private Instant announcedAt;

    @Version
    @Column(name = "version")
    private long version;

    protected Alert() {
    }

    public Alert(RuleMatchedV1 match, Instant now) {
        this.customerId = match.customerId();
        this.ruleCode = match.ruleCode();
        this.ruleName = match.ruleName();
        this.ruleVersion = match.ruleVersion();
        this.severity = Severity.valueOf(match.severity());
        this.severityRank = severity.ordinal();
        this.reasonCode = match.reasonCode();
        this.status = AlertStatus.NEW;
        this.matchCount = 1;
        this.firstActivityAt = match.windowStart();
        this.lastActivityAt = match.windowEnd();
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** Another match for the same customer and rule joins this alert. */
    public void addMatch(RuleMatchedV1 match, Instant now) {
        matchCount++;
        if (match.windowStart().isBefore(firstActivityAt)) {
            firstActivityAt = match.windowStart();
        }
        if (match.windowEnd().isAfter(lastActivityAt)) {
            lastActivityAt = match.windowEnd();
        }
        updatedAt = now;
    }

    /** A new alert is in review from the moment someone owns it. */
    public void assignTo(String userId, String displayName, Instant now) {
        assignee = userId;
        assigneeName = displayName;
        if (status == AlertStatus.NEW) {
            status = AlertStatus.IN_REVIEW;
        }
        updatedAt = now;
    }

    public void linkToCase(String newCaseId, Instant now) {
        caseId = newCaseId;
        moveTo(AlertStatus.LINKED_TO_CASE, now);
    }

    public void moveTo(AlertStatus next, Instant now) {
        status = next;
        updatedAt = now;
    }

    public void markAnnounced(Instant at) {
        this.announcedAt = at;
    }

    /** The id people see, for example AL-10001. */
    public String alertId() {
        return PREFIX + (OFFSET + id);
    }

    public static Optional<Long> databaseId(String alertId) {
        if (alertId == null || !alertId.matches(PREFIX + "\\d{5,18}")) {
            return Optional.empty();
        }
        return Optional.of(Long.parseLong(alertId.substring(PREFIX.length())) - OFFSET);
    }

    public Long getId() {
        return id;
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

    public AlertStatus getStatus() {
        return status;
    }

    public String getAssignee() {
        return assignee;
    }

    public String getAssigneeName() {
        return assigneeName;
    }

    public String getCaseId() {
        return caseId;
    }

    public long getVersion() {
        return version;
    }

    public int getMatchCount() {
        return matchCount;
    }

    public Instant getFirstActivityAt() {
        return firstActivityAt;
    }

    public Instant getLastActivityAt() {
        return lastActivityAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getAnnouncedAt() {
        return announcedAt;
    }
}
