package com.fdaml.transaction.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A validated, normalised transaction (§14 sample entity). Money is DECIMAL(19,2), times are UTC, and
 * {@code source_event_id} and {@code transaction_id} are unique so a replayed event can never be stored twice.
 */
@Entity
@Table(name = "transactions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_transaction_id", columnNames = "transaction_id"),
        @UniqueConstraint(name = "uk_source_event_id", columnNames = "source_event_id")})
public class TransactionRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id", nullable = false, length = 80, updatable = false)
    private String transactionId;

    @Column(name = "source_event_id", nullable = false, length = 100, updatable = false)
    private String sourceEventId;

    @Column(name = "customer_id", nullable = false, length = 80, updatable = false)
    private String customerId;

    @Column(name = "transaction_type", nullable = false, length = 40, updatable = false)
    private String transactionType;

    @Column(nullable = false, length = 20, updatable = false)
    private String channel;

    @Column(nullable = false, length = 20, updatable = false)
    private String direction;

    @Column(nullable = false, precision = 19, scale = 2, updatable = false)
    private BigDecimal amount;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "event_time", nullable = false, updatable = false)
    private Instant eventTime;

    @Column(name = "ingestion_time", nullable = false, updatable = false)
    private Instant ingestionTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_status", nullable = false, length = 30)
    private ProcessingStatus processingStatus;

    @Column(name = "status_updated_at", nullable = false)
    private Instant statusUpdatedAt;

    /** MATCHED or NO_MATCH once monitoring has checked it, otherwise null. */
    @Column(name = "monitoring_outcome", length = 20)
    private String monitoringOutcome;

    @Column(name = "correlation_id", length = 100, updatable = false)
    private String correlationId;

    @Version
    @Column(nullable = false)
    private long version;

    protected TransactionRecord() {
    }

    public TransactionRecord(String transactionId, String sourceEventId, String customerId, String transactionType,
                             String channel, String direction, BigDecimal amount, String currency, Instant eventTime,
                             Instant ingestionTime, ProcessingStatus processingStatus, String correlationId) {
        this.transactionId = transactionId;
        this.sourceEventId = sourceEventId;
        this.customerId = customerId;
        this.transactionType = transactionType;
        this.channel = channel;
        this.direction = direction;
        this.amount = amount;
        this.currency = currency;
        this.eventTime = eventTime;
        this.ingestionTime = ingestionTime;
        this.processingStatus = processingStatus;
        this.statusUpdatedAt = ingestionTime;
        this.correlationId = correlationId;
    }

    public Long getId() { return id; }
    public String getTransactionId() { return transactionId; }
    public String getSourceEventId() { return sourceEventId; }
    public String getCustomerId() { return customerId; }
    public String getTransactionType() { return transactionType; }
    public String getChannel() { return channel; }
    public String getDirection() { return direction; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public Instant getEventTime() { return eventTime; }
    public Instant getIngestionTime() { return ingestionTime; }
    public ProcessingStatus getProcessingStatus() { return processingStatus; }
    public Instant getStatusUpdatedAt() { return statusUpdatedAt; }
    public String getMonitoringOutcome() { return monitoringOutcome; }
    public String getCorrelationId() { return correlationId; }
    public long getVersion() { return version; }
}
