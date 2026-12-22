package com.fdaml.customerrisk.dto;

import com.fdaml.customerrisk.entity.CustomerProfile;
import com.fdaml.customerrisk.entity.CustomerType;
import com.fdaml.customerrisk.entity.DueDiligenceStatus;
import com.fdaml.customerrisk.entity.RiskAssessment;
import com.fdaml.customerrisk.entity.RiskFactor;
import com.fdaml.customerrisk.rules.ReviewStatus;
import com.fdaml.customerrisk.rules.RiskBand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** The §5 sample risk profile plus the customer details, factors and history behind it. */
public record RiskProfileDto(String customerId, String displayName, CustomerType customerType, String sector,
                             LocalDate onboardedOn, int riskScore, RiskBand riskBand, String methodologyVersion,
                             ReviewStatus reviewStatus, List<String> reasonCodes,
                             DueDiligenceStatus dueDiligenceStatus, Instant lastReviewedAt,
                             LocalDate nextReviewDueOn, Instant assessedAt, List<RiskFactorDto> factors,
                             List<AssessmentHistoryDto> history) {

    /** @param assessments newest first, never empty */
    public static RiskProfileDto from(CustomerProfile c, List<RiskAssessment> assessments) {
        RiskAssessment current = assessments.getFirst();
        return new RiskProfileDto(c.getCustomerId(), c.getDisplayName(), c.getCustomerType(), c.getSector(),
                c.getOnboardedOn(), current.getRiskScore(), current.getRiskBand(), current.getMethodologyVersion(),
                current.getReviewStatus(),
                current.getFactors().stream().map(RiskFactor::getReasonCode).filter(Objects::nonNull).distinct().toList(),
                c.getDueDiligenceStatus(), c.getLastReviewedAt(), c.getNextReviewDueOn(), current.getAssessedAt(),
                current.getFactors().stream().map(RiskFactorDto::from).toList(),
                assessments.stream().map(AssessmentHistoryDto::from).toList());
    }
}
