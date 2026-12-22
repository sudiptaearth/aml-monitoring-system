package com.fdaml.alert.entity;

import com.fdaml.common.events.RuleMatchedV1;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/** A transaction behind an alert, as it was when the rule matched. */
@Entity
@Table(name = "alert_transactions")
public class AlertTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alert_id")
    private Long alertId;

    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "source_event_id")
    private String sourceEventId;

    @Column(name = "event_time")
    private Instant eventTime;

    @Column(name = "amount")
    private BigDecimal amount;

    @Column(name = "currency")
    private String currency;

    @Column(name = "transaction_type")
    private String transactionType;

    @Column(name = "channel")
    private String channel;

    @Column(name = "direction")
    private String direction;

    protected AlertTransaction() {
    }

    public AlertTransaction(Long alertId, RuleMatchedV1.TransactionEvidence t) {
        this.alertId = alertId;
        this.transactionId = t.transactionId();
        this.sourceEventId = t.sourceEventId();
        this.eventTime = t.transactionTimestamp();
        this.amount = t.amount();
        this.currency = t.currency();
        this.transactionType = t.transactionType();
        this.channel = t.channel();
        this.direction = t.direction();
    }

    public Long getId() {
        return id;
    }

    public Long getAlertId() {
        return alertId;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getSourceEventId() {
        return sourceEventId;
    }

    public Instant getEventTime() {
        return eventTime;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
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
}
