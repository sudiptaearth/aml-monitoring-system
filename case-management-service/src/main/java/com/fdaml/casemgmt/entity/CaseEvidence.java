package com.fdaml.casemgmt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** Metadata supplied by a user; no file or checksum has been verified by this service. */
@Entity
@Immutable
@Table(name = "case_evidence")
public class CaseEvidence {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "case_ref", nullable = false)
    private Long caseRef;
    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;
    @Column(name = "external_reference", nullable = false, length = 200)
    private String externalReference;
    @Column(name = "declared_sha256", nullable = false, length = 64)
    private String declaredSha256;
    @Column(name = "added_by", nullable = false, length = 40)
    private String addedBy;
    @Column(name = "added_by_name", nullable = false, length = 120)
    private String addedByName;
    @Column(name = "added_at", nullable = false)
    private Instant addedAt;

    protected CaseEvidence() {
    }

    public CaseEvidence(Long caseRef, String fileName, String externalReference, String declaredSha256,
                        String addedBy, String addedByName, Instant addedAt) {
        this.caseRef = caseRef;
        this.fileName = fileName;
        this.externalReference = externalReference;
        this.declaredSha256 = declaredSha256;
        this.addedBy = addedBy;
        this.addedByName = addedByName;
        this.addedAt = addedAt;
    }

    public Long getId() {
        return id;
    }

    public String getFileName() {
        return fileName;
    }

    public String getExternalReference() {
        return externalReference;
    }

    public String getDeclaredSha256() {
        return declaredSha256;
    }

    public String getVerificationStatus() {
        return "UNVERIFIED";
    }

    public String getAddedBy() {
        return addedBy;
    }

    public String getAddedByName() {
        return addedByName;
    }

    public Instant getAddedAt() {
        return addedAt;
    }
}
