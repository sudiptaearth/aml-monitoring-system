package com.fdaml.customerrisk.entity;

import com.fdaml.customerrisk.rules.FactorResult;
import com.fdaml.customerrisk.rules.ReviewStatus;
import com.fdaml.customerrisk.rules.RiskBand;
import com.fdaml.customerrisk.rules.ScoreResult;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.Immutable;

/** One recorded scoring result. Never changed after it is stored; a new result is a new row (FR-RISK-5). */
@Entity
@Immutable
@Table(name = "risk_assessments")
public class RiskAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_id", nullable = false, unique = true, length = 40)
    private String assessmentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_profile_id", nullable = false)
    private CustomerProfile customer;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_band", nullable = false, length = 20)
    private RiskBand riskBand;

    @Column(name = "methodology_version", nullable = false, length = 40)
    private String methodologyVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 20)
    private ReviewStatus reviewStatus;

    @Column(nullable = false, length = 500)
    private String rationale;

    @Column(name = "assessed_by", nullable = false, length = 80)
    private String assessedBy;

    @Column(name = "assessed_at", nullable = false)
    private Instant assessedAt;

    @Immutable
    @OneToMany(mappedBy = "assessment", cascade = CascadeType.PERSIST)
    @OrderBy("id")
    private List<RiskFactor> factors = new ArrayList<>();

    protected RiskAssessment() {
    }

    /** Records a result and makes it the customer's current one. Record results oldest first. */
    public RiskAssessment(String assessmentId, CustomerProfile customer, ScoreResult result, String rationale,
                          String assessedBy, Instant assessedAt) {
        this.assessmentId = assessmentId;
        this.customer = customer;
        this.riskScore = result.score();
        this.riskBand = result.band();
        this.methodologyVersion = result.methodologyVersion();
        this.reviewStatus = result.reviewStatus();
        this.rationale = rationale;
        this.assessedBy = assessedBy;
        this.assessedAt = assessedAt;
        for (FactorResult factor : result.factors()) {
            factors.add(new RiskFactor(this, factor));
        }
        customer.applyAssessment(riskScore, riskBand, reviewStatus, assessedAt);
    }

    public String getAssessmentId() {
        return assessmentId;
    }

    public int getRiskScore() {
        return riskScore;
    }

    public RiskBand getRiskBand() {
        return riskBand;
    }

    public String getMethodologyVersion() {
        return methodologyVersion;
    }

    public ReviewStatus getReviewStatus() {
        return reviewStatus;
    }

    public String getRationale() {
        return rationale;
    }

    public String getAssessedBy() {
        return assessedBy;
    }

    public Instant getAssessedAt() {
        return assessedAt;
    }

    public List<RiskFactor> getFactors() {
        return factors;
    }
}
