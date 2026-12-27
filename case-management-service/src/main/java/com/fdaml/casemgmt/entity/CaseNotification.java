package com.fdaml.casemgmt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "case_notifications")
public class CaseNotification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "recipient_id", nullable = false, length = 40)
    private String recipientId;
    @Column(name = "case_id", nullable = false, length = 40)
    private String caseId;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "read_at")
    private Instant readAt;

    protected CaseNotification() {
    }

    public CaseNotification(String recipientId, String caseId, Instant createdAt) {
        this.recipientId = recipientId;
        this.caseId = caseId;
        this.createdAt = createdAt;
    }

    public void markRead(Instant now) {
        if (readAt == null) readAt = now;
    }

    public Long getId() { return id; }
    public String getCaseId() { return caseId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReadAt() { return readAt; }
}
