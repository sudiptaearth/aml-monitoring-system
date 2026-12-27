package com.fdaml.reporting.entity;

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

@Entity
@Table(name = "compliance_reports")
public class ComplianceReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "report_id", nullable = false, length = 40)
    private String reportId;
    @Enumerated(EnumType.STRING)
    @Column(name = "report_type", nullable = false, length = 30)
    private ReportType type;
    @Column(name = "case_id", length = 40)
    private String caseId;
    @Column(nullable = false, length = 200)
    private String title;
    @Column(nullable = false, length = 4000)
    private String narrative;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReportStatus status;
    @Column(name = "prepared_by", nullable = false, length = 40)
    private String preparedBy;
    @Column(name = "prepared_by_name", nullable = false, length = 120)
    private String preparedByName;
    @Column(name = "approved_by", length = 40)
    private String approvedBy;
    @Column(name = "submission_reference", length = 120)
    private String submissionReference;
    @Column(name = "acknowledgement_reference", length = 120)
    private String acknowledgementReference;
    @Column(name = "previous_report_id", length = 40)
    private String previousReportId;
    @Column(name = "idempotency_key", nullable = false, length = 80)
    private String idempotencyKey;
    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Version
    private long version;

    protected ComplianceReport() {
    }

    public ComplianceReport(String reportId, ReportType type, String caseId, String title, String narrative,
                            String preparedBy, String preparedByName, String key, String requestHash,
                            String previousReportId, Instant now) {
        this.reportId = reportId;
        this.type = type;
        this.caseId = caseId;
        this.title = title;
        this.narrative = narrative;
        this.preparedBy = preparedBy;
        this.preparedByName = preparedByName;
        this.idempotencyKey = key;
        this.requestHash = requestHash;
        this.previousReportId = previousReportId;
        this.status = ReportStatus.DRAFT;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void edit(String title, String narrative, Instant now) {
        this.title = title;
        this.narrative = narrative;
        this.status = ReportStatus.DRAFT;
        this.updatedAt = now;
    }

    public void move(ReportStatus status, Instant now) { this.status = status; this.updatedAt = now; }
    public void approve(String actorId) { this.approvedBy = actorId; }
    public void submit(String reference) { this.submissionReference = reference; }
    public void acknowledge(String reference) { this.acknowledgementReference = reference; }
    public Long getId() { return id; }
    public String getReportId() { return reportId; }
    public ReportType getType() { return type; }
    public String getCaseId() { return caseId; }
    public String getTitle() { return title; }
    public String getNarrative() { return narrative; }
    public ReportStatus getStatus() { return status; }
    public String getPreparedBy() { return preparedBy; }
    public String getPreparedByName() { return preparedByName; }
    public String getApprovedBy() { return approvedBy; }
    public String getSubmissionReference() { return submissionReference; }
    public String getAcknowledgementReference() { return acknowledgementReference; }
    public String getPreviousReportId() { return previousReportId; }
    public String getRequestHash() { return requestHash; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
