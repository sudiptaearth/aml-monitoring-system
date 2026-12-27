package com.fdaml.casemgmt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "evidence_file_versions")
public class EvidenceFileVersion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "document_ref", nullable = false)
    private Long documentRef;
    @Column(name = "version_number", nullable = false)
    private int versionNumber;
    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;
    @Column(name = "object_key", nullable = false, length = 200)
    private String objectKey;
    @Column(nullable = false, length = 64)
    private String sha256;
    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;
    @Column(name = "uploaded_by", nullable = false, length = 40)
    private String uploadedBy;
    @Column(name = "uploaded_by_name", nullable = false, length = 120)
    private String uploadedByName;
    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    protected EvidenceFileVersion() {
    }

    public EvidenceFileVersion(Long documentRef, int versionNumber, String fileName, String objectKey,
                               String sha256, long sizeBytes, String uploadedBy, String uploadedByName,
                               Instant uploadedAt) {
        this.documentRef = documentRef;
        this.versionNumber = versionNumber;
        this.fileName = fileName;
        this.objectKey = objectKey;
        this.sha256 = sha256;
        this.sizeBytes = sizeBytes;
        this.uploadedBy = uploadedBy;
        this.uploadedByName = uploadedByName;
        this.uploadedAt = uploadedAt;
    }

    public int getVersionNumber() { return versionNumber; }
    public String getFileName() { return fileName; }
    public String getObjectKey() { return objectKey; }
    public String getSha256() { return sha256; }
    public long getSizeBytes() { return sizeBytes; }
    public String getUploadedByName() { return uploadedByName; }
    public Instant getUploadedAt() { return uploadedAt; }
}
