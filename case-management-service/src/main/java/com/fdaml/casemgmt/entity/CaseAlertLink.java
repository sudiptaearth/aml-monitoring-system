package com.fdaml.casemgmt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** An alert that belongs to a case. The alert itself lives in alert-service (§14). */
@Entity
@Immutable
@Table(name = "case_alert_links")
public class CaseAlertLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_ref", nullable = false)
    private Long caseRef;

    @Column(name = "alert_id", nullable = false, length = 40)
    private String alertId;

    @Column(name = "linked_by", nullable = false, length = 40)
    private String linkedBy;

    @Column(name = "linked_at", nullable = false)
    private Instant linkedAt;

    protected CaseAlertLink() {
    }

    public CaseAlertLink(Long caseRef, String alertId, String linkedBy, Instant linkedAt) {
        this.caseRef = caseRef;
        this.alertId = alertId;
        this.linkedBy = linkedBy;
        this.linkedAt = linkedAt;
    }

    public Long getId() {
        return id;
    }

    public String getAlertId() {
        return alertId;
    }

    public String getLinkedBy() {
        return linkedBy;
    }

    public Instant getLinkedAt() {
        return linkedAt;
    }
}
