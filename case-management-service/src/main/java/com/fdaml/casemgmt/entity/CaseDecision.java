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

@Entity
@Immutable
@Table(name = "case_decisions")
public class CaseDecision {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "case_ref", nullable = false)
    private Long caseRef;
    @Column(name = "submission_ref", nullable = false)
    private Long submissionRef;
    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, length = 40)
    private DecisionType decision;
    @Column(name = "rationale", nullable = false, length = 2000)
    private String rationale;
    @Column(name = "decided_by", nullable = false, length = 40)
    private String decidedBy;
    @Column(name = "decided_by_name", nullable = false, length = 120)
    private String decidedByName;
    @Column(name = "decided_at", nullable = false)
    private Instant decidedAt;

    protected CaseDecision() {
    }

    public CaseDecision(Long caseRef, Long submissionRef, DecisionType decision, String rationale,
                        String decidedBy, String decidedByName, Instant decidedAt) {
        this.caseRef = caseRef;
        this.submissionRef = submissionRef;
        this.decision = decision;
        this.rationale = rationale;
        this.decidedBy = decidedBy;
        this.decidedByName = decidedByName;
        this.decidedAt = decidedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getSubmissionRef() {
        return submissionRef;
    }

    public DecisionType getDecision() {
        return decision;
    }

    public String getRationale() {
        return rationale;
    }

    public String getDecidedBy() {
        return decidedBy;
    }

    public String getDecidedByName() {
        return decidedByName;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }
}
