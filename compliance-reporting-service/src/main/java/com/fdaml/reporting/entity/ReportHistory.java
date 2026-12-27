package com.fdaml.reporting.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "report_history")
public class ReportHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "report_ref", nullable = false)
    private ComplianceReport report;
    @Column(nullable = false, length = 30)
    private String action;
    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 30)
    private ReportStatus fromStatus;
    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 30)
    private ReportStatus toStatus;
    @Column(name = "actor_id", nullable = false, length = 40)
    private String actorId;
    @Column(name = "actor_name", nullable = false, length = 120)
    private String actorName;
    @Column(length = 2000)
    private String reason;
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected ReportHistory() {
    }

    public ReportHistory(ComplianceReport report, String action, ReportStatus fromStatus, ReportStatus toStatus,
                         String actorId, String actorName, String reason, Instant occurredAt) {
        this.report = report;
        this.action = action;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.actorId = actorId;
        this.actorName = actorName;
        this.reason = reason;
        this.occurredAt = occurredAt;
    }

    public String getAction() { return action; }
    public ReportStatus getFromStatus() { return fromStatus; }
    public ReportStatus getToStatus() { return toStatus; }
    public String getActorId() { return actorId; }
    public String getActorName() { return actorName; }
    public String getReason() { return reason; }
    public Instant getOccurredAt() { return occurredAt; }
}
