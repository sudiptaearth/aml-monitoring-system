package com.fdaml.transaction.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/**
 * A quarantined event (FR-TXN-3). Only identifiers and the failed checks are kept, never the raw payload, so
 * the quarantine holds no more personal data than the transactions table.
 */
@Entity
@Immutable
@Table(name = "ingestion_errors")
public class IngestionError {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "error_id", nullable = false, length = 20, unique = true)
    private String errorId;

    @Column(name = "source_event_id", length = 100)
    private String sourceEventId;

    @Column(name = "transaction_id", length = 80)
    private String transactionId;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Column(name = "reason_code", nullable = false, length = 40)
    private String reasonCode;

    @Column(nullable = false, length = 1000)
    private String details;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    protected IngestionError() {
    }

    public IngestionError(String errorId, String sourceEventId, String transactionId, String idempotencyKey,
                          String reasonCode, String details, Instant receivedAt, String correlationId) {
        this.errorId = errorId;
        this.sourceEventId = sourceEventId;
        this.transactionId = transactionId;
        this.idempotencyKey = idempotencyKey;
        this.reasonCode = reasonCode;
        this.details = details;
        this.receivedAt = receivedAt;
        this.correlationId = correlationId;
    }

    public Long getId() { return id; }
    public String getErrorId() { return errorId; }
    public String getSourceEventId() { return sourceEventId; }
    public String getTransactionId() { return transactionId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getReasonCode() { return reasonCode; }
    public String getDetails() { return details; }
    public Instant getReceivedAt() { return receivedAt; }
    public String getCorrelationId() { return correlationId; }
}
