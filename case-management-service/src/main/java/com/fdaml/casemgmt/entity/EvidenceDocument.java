package com.fdaml.casemgmt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "evidence_documents")
public class EvidenceDocument {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "case_ref", nullable = false)
    private Long caseRef;
    @Column(name = "created_by", nullable = false, length = 40)
    private String createdBy;
    @Column(nullable = false, length = 30)
    private String classification;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected EvidenceDocument() {
    }

    public EvidenceDocument(Long caseRef, String createdBy, Instant createdAt) {
        this.caseRef = caseRef;
        this.createdBy = createdBy;
        this.classification = "CONFIDENTIAL";
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getCaseRef() { return caseRef; }
    public String getClassification() { return classification; }
}
