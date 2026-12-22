package com.fdaml.customerrisk.entity;

import com.fdaml.customerrisk.rules.ReviewStatus;
import com.fdaml.customerrisk.rules.RiskBand;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;

/** A customer with the result of their latest assessment. The full history is in {@link RiskAssessment}. */
@Entity
@Table(name = "customer_profiles")
public class CustomerProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_id", nullable = false, unique = true, length = 80, updatable = false)
    private String customerId;

    @Column(name = "display_name", nullable = false, length = 160)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "customer_type", nullable = false, length = 20)
    private CustomerType customerType;

    @Column(nullable = false, length = 80)
    private String sector;

    @Column(name = "onboarded_on", nullable = false)
    private LocalDate onboardedOn;

    @Enumerated(EnumType.STRING)
    @Column(name = "due_diligence_status", nullable = false, length = 20)
    private DueDiligenceStatus dueDiligenceStatus;

    @Column(name = "last_reviewed_at")
    private Instant lastReviewedAt;

    @Column(name = "next_review_due_on")
    private LocalDate nextReviewDueOn;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_band", nullable = false, length = 20)
    private RiskBand riskBand;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 20)
    private ReviewStatus reviewStatus;

    @Column(name = "assessed_at", nullable = false)
    private Instant assessedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected CustomerProfile() {
    }

    public CustomerProfile(String customerId, String displayName, CustomerType customerType, String sector,
                           LocalDate onboardedOn, DueDiligenceStatus dueDiligenceStatus, Instant lastReviewedAt,
                           LocalDate nextReviewDueOn) {
        this.customerId = customerId;
        this.displayName = displayName;
        this.customerType = customerType;
        this.sector = sector;
        this.onboardedOn = onboardedOn;
        this.dueDiligenceStatus = dueDiligenceStatus;
        this.lastReviewedAt = lastReviewedAt;
        this.nextReviewDueOn = nextReviewDueOn;
    }

    /** Copies the outcome of the newest assessment onto the profile. */
    void applyAssessment(int score, RiskBand band, ReviewStatus status, Instant at) {
        this.riskScore = score;
        this.riskBand = band;
        this.reviewStatus = status;
        this.assessedAt = at;
    }

    public Long getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public CustomerType getCustomerType() {
        return customerType;
    }

    public String getSector() {
        return sector;
    }

    public LocalDate getOnboardedOn() {
        return onboardedOn;
    }

    public DueDiligenceStatus getDueDiligenceStatus() {
        return dueDiligenceStatus;
    }

    public Instant getLastReviewedAt() {
        return lastReviewedAt;
    }

    public LocalDate getNextReviewDueOn() {
        return nextReviewDueOn;
    }

    public int getRiskScore() {
        return riskScore;
    }

    public RiskBand getRiskBand() {
        return riskBand;
    }

    public ReviewStatus getReviewStatus() {
        return reviewStatus;
    }

    public Instant getAssessedAt() {
        return assessedAt;
    }
}
