package com.fdaml.casemgmt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "case_tasks")
public class CaseTask {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "case_ref", nullable = false)
    private Long caseRef;
    @Column(nullable = false, length = 200)
    private String title;
    @Column(name = "due_at", nullable = false)
    private Instant dueAt;
    @Column(name = "created_by", nullable = false, length = 40)
    private String createdBy;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "completed_by", length = 40)
    private String completedBy;
    @Column(name = "completed_at")
    private Instant completedAt;

    protected CaseTask() {
    }

    public CaseTask(Long caseRef, String title, Instant dueAt, String createdBy, Instant now) {
        this.caseRef = caseRef;
        this.title = title;
        this.dueAt = dueAt;
        this.createdBy = createdBy;
        this.createdAt = now;
    }

    public void complete(String userId, Instant now) {
        this.completedBy = userId;
        this.completedAt = now;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public Instant getDueAt() { return dueAt; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public String getCompletedBy() { return completedBy; }
    public Instant getCompletedAt() { return completedAt; }
}
