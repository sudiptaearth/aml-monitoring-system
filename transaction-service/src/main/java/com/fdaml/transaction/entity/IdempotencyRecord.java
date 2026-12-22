package com.fdaml.transaction.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/**
 * Remembers what each {@code Idempotency-Key} produced, so a retried request gets the same answer and a key reused
 * for a different request is refused (§13 "use idempotency keys for event ingestion").
 */
@Entity
@Immutable
@Table(name = "idempotency_keys")
public class IdempotencyRecord {

    public enum Outcome { STORED, QUARANTINED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "idempotency_key", nullable = false, length = 100, unique = true)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Outcome outcome;

    /** The stored transaction id, or the quarantine error id. */
    @Column(nullable = false, length = 80)
    private String reference;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IdempotencyRecord() {
    }

    public IdempotencyRecord(String idempotencyKey, String requestHash, Outcome outcome, String reference,
                             Instant createdAt) {
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.outcome = outcome;
        this.reference = reference;
        this.createdAt = createdAt;
    }

    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestHash() { return requestHash; }
    public Outcome getOutcome() { return outcome; }
    public String getReference() { return reference; }
    public Instant getCreatedAt() { return createdAt; }
}
