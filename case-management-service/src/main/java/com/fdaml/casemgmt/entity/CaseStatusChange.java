package com.fdaml.casemgmt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** One move of a case from one state to another, with its reason (§8). */
@Entity
@Immutable
@Table(name = "case_status_changes")
public class CaseStatusChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_ref", nullable = false)
    private Long caseRef;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", nullable = false, length = 30)
    private CaseStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 30)
    private CaseStatus toStatus;

    @Column(name = "reason_code", length = 60)
    private String reasonCode;

    @Column(name = "rationale", length = 2000)
    private String rationale;

    @Column(name = "changed_by", nullable = false, length = 40)
    private String changedBy;

    @Column(name = "changed_by_name", nullable = false, length = 120)
    private String changedByName;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected CaseStatusChange() {
    }

    public CaseStatusChange(Long caseRef, CaseStatus fromStatus, CaseStatus toStatus, String reasonCode,
                            String rationale, String changedBy, String changedByName, Instant changedAt) {
        this.caseRef = caseRef;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.reasonCode = reasonCode;
        this.rationale = rationale;
        this.changedBy = changedBy;
        this.changedByName = changedByName;
        this.changedAt = changedAt;
    }

    public Long getId() {
        return id;
    }

    public CaseStatus getFromStatus() {
        return fromStatus;
    }

    public CaseStatus getToStatus() {
        return toStatus;
    }

    public String getReasonCode() {
        return reasonCode;
    }

    public String getRationale() {
        return rationale;
    }

    public String getChangedBy() {
        return changedBy;
    }

    public String getChangedByName() {
        return changedByName;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}
