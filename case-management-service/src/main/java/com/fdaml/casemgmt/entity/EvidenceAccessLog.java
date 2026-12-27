package com.fdaml.casemgmt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "evidence_access_logs")
public class EvidenceAccessLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "case_id", nullable = false, length = 40)
    private String caseId;
    @Column(name = "document_id")
    private Long documentId;
    @Column(name = "version_number")
    private Integer versionNumber;
    @Column(name = "actor_id", nullable = false, length = 40)
    private String actorId;
    @Column(nullable = false, length = 30)
    private String action;
    @Column(nullable = false, length = 20)
    private String outcome;
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected EvidenceAccessLog() {
    }

    public EvidenceAccessLog(String caseId, Long documentId, Integer versionNumber, String actorId, String action,
                             String outcome, Instant occurredAt) {
        this.caseId = caseId;
        this.documentId = documentId;
        this.versionNumber = versionNumber;
        this.actorId = actorId;
        this.action = action;
        this.outcome = outcome;
        this.occurredAt = occurredAt;
    }
}
