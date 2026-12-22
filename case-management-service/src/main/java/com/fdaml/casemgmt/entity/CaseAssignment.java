package com.fdaml.casemgmt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** One hand-over of a case: who got it, from whom and when. */
@Entity
@Immutable
@Table(name = "case_assignments")
public class CaseAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_ref", nullable = false)
    private Long caseRef;

    @Column(name = "assignee_id", nullable = false, length = 40)
    private String assigneeId;

    @Column(name = "assignee_name", nullable = false, length = 120)
    private String assigneeName;

    @Column(name = "assigned_by", nullable = false, length = 40)
    private String assignedBy;

    @Column(name = "assigned_by_name", nullable = false, length = 120)
    private String assignedByName;

    @Column(name = "assigned_at", nullable = false)
    private Instant assignedAt;

    protected CaseAssignment() {
    }

    public CaseAssignment(Long caseRef, String assigneeId, String assigneeName, String assignedBy,
                          String assignedByName, Instant assignedAt) {
        this.caseRef = caseRef;
        this.assigneeId = assigneeId;
        this.assigneeName = assigneeName;
        this.assignedBy = assignedBy;
        this.assignedByName = assignedByName;
        this.assignedAt = assignedAt;
    }

    public Long getId() {
        return id;
    }

    public String getAssigneeId() {
        return assigneeId;
    }

    public String getAssigneeName() {
        return assigneeName;
    }

    public String getAssignedBy() {
        return assignedBy;
    }

    public String getAssignedByName() {
        return assignedByName;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }
}
