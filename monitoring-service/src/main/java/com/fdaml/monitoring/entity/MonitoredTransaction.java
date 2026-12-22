package com.fdaml.monitoring.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/** This service's read-only copy of a received transaction, used by the time-window rules. */
@Entity
@Table(name = "monitored_transactions")
public class MonitoredTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "source_event_id")
    private String sourceEventId;

    @Column(name = "customer_id")
    private String customerId;

    @Column(name = "transaction_type")
    private String transactionType;

    @Column(name = "channel")
    private String channel;

    @Column(name = "direction")
    private String direction;

    @Column(name = "amount")
    private BigDecimal amount;

    @Column(name = "currency")
    private String currency;

    @Column(name = "event_time")
    private Instant eventTime;

    protected MonitoredTransaction() {
    }

    public MonitoredTransaction(String transactionId, String sourceEventId, String customerId,
            String transactionType, String channel, String direction, BigDecimal amount,
            String currency, Instant eventTime) {
        this.transactionId = transactionId;
        this.sourceEventId = sourceEventId;
        this.customerId = customerId;
        this.transactionType = transactionType;
        this.channel = channel;
        this.direction = direction;
        this.amount = amount;
        this.currency = currency;
        this.eventTime = eventTime;
    }

    public Long getId() {
        return id;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getSourceEventId() {
        return sourceEventId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public String getChannel() {
        return channel;
    }

    public String getDirection() {
        return direction;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public Instant getEventTime() {
        return eventTime;
    }
}
