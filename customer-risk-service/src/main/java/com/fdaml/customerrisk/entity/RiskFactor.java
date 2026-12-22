package com.fdaml.customerrisk.entity;

import com.fdaml.customerrisk.rules.FactorLevel;
import com.fdaml.customerrisk.rules.FactorResult;
import com.fdaml.customerrisk.rules.RiskDimension;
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
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.Immutable;

/** One factor of an assessment, stored with the weight, rating and explanation used at the time. */
@Entity
@Immutable
@Table(name = "risk_factors")
public class RiskFactor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private RiskAssessment assessment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private RiskDimension dimension;

    @Enumerated(EnumType.STRING)
    @Column(name = "factor_level", length = 60)
    private FactorLevel level;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal weight;

    @Column(nullable = false)
    private int rating;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal contribution;

    @Column(name = "reason_code", length = 60)
    private String reasonCode;

    @Column(nullable = false, length = 300)
    private String explanation;

    protected RiskFactor() {
    }

    RiskFactor(RiskAssessment assessment, FactorResult result) {
        this.assessment = assessment;
        this.dimension = result.dimension();
        this.level = result.level();
        this.weight = result.weight();
        this.rating = result.rating();
        this.contribution = result.contribution();
        this.reasonCode = result.reasonCode();
        this.explanation = result.explanation();
    }

    public RiskDimension getDimension() {
        return dimension;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public int getRating() {
        return rating;
    }

    public BigDecimal getContribution() {
        return contribution;
    }

    public String getReasonCode() {
        return reasonCode;
    }

    public String getExplanation() {
        return explanation;
    }
}
