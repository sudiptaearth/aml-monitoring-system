package com.fdaml.audit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Result of one hash-chain verification run (§14 audit_integrity_checks). */
@Entity
@Table(name = "audit_integrity_checks")
public class AuditIntegrityCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;

    @Column(name = "checked_by", nullable = false, length = 40)
    private String checkedBy;

    @Column(name = "events_checked", nullable = false)
    private long eventsChecked;

    @Column(nullable = false)
    private boolean valid;

    @Column(name = "first_invalid_id", length = 40)
    private String firstInvalidId;

    protected AuditIntegrityCheck() {
    }

    public AuditIntegrityCheck(Instant checkedAt, String checkedBy, long eventsChecked, boolean valid,
                               String firstInvalidId) {
        this.checkedAt = checkedAt;
        this.checkedBy = checkedBy;
        this.eventsChecked = eventsChecked;
        this.valid = valid;
        this.firstInvalidId = firstInvalidId;
    }

    public Instant getCheckedAt() { return checkedAt; }
    public long getEventsChecked() { return eventsChecked; }
    public boolean isValid() { return valid; }
    public String getFirstInvalidId() { return firstInvalidId; }
}
