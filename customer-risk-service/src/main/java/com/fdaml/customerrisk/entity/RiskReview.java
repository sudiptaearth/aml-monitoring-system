package com.fdaml.customerrisk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "risk_reviews")
public class RiskReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_id", nullable = false, unique = true, length = 40)
    private String reviewId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_profile_id", nullable = false)
    private CustomerProfile customer;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "started_by", nullable = false, length = 80)
    private String startedBy;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    protected RiskReview() {
    }

    public RiskReview(String reviewId, CustomerProfile customer, String reason, String startedBy, Instant startedAt) {
        this.reviewId = reviewId;
        this.customer = customer;
        this.reason = reason;
        this.startedBy = startedBy;
        this.startedAt = startedAt;
    }

    public String getReviewId() { return reviewId; }
    public String getCustomerId() { return customer.getCustomerId(); }
    public String getReason() { return reason; }
    public String getStartedBy() { return startedBy; }
    public Instant getStartedAt() { return startedAt; }
}
