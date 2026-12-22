package com.fdaml.casemgmt.entity;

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

/** An investigation case (§8). {@code version} gives optimistic locking for concurrent changes (§14). */
@Entity
@Table(name = "cases")
public class CaseFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_id", length = 20)
    private String caseId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "customer_id", length = 40)
    private String customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CasePriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CaseStatus status;

    @Column(name = "owner_id", length = 40)
    private String ownerId;

    @Column(name = "owner_name", length = 120)
    private String ownerName;

    @Column(name = "created_by", nullable = false, length = 40)
    private String createdBy;

    @Column(name = "created_by_name", nullable = false, length = 120)
    private String createdByName;

    @Column(name = "idempotency_key", length = 80)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected CaseFile() {
    }

    public CaseFile(String title, String customerId, CasePriority priority, String createdBy, String createdByName,
                    String idempotencyKey, Instant now) {
        this.title = title;
        this.customerId = customerId;
        this.priority = priority;
        this.status = CaseStatus.NEW;
        this.createdBy = createdBy;
        this.createdByName = createdByName;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void assignCaseId(String newCaseId) {
        this.caseId = newCaseId;
    }

    public void assignTo(String newOwnerId, String newOwnerName, Instant now) {
        this.ownerId = newOwnerId;
        this.ownerName = newOwnerName;
        this.updatedAt = now;
    }

    public void moveTo(CaseStatus next, Instant now) {
        this.status = next;
        this.updatedAt = now;
    }

    public void touch(Instant now) {
        this.updatedAt = now;
    }

    public boolean isOwnedBy(String userId) {
        return userId.equals(ownerId);
    }

    public Long getId() {
        return id;
    }

    public String getCaseId() {
        return caseId;
    }

    public String getTitle() {
        return title;
    }

    public String getCustomerId() {
        return customerId;
    }

    public CasePriority getPriority() {
        return priority;
    }

    public CaseStatus getStatus() {
        return status;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getCreatedByName() {
        return createdByName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
