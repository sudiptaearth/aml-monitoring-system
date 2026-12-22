package com.fdaml.customerrisk.dto;

import com.fdaml.customerrisk.entity.CustomerProfile;
import com.fdaml.customerrisk.entity.CustomerType;
import com.fdaml.customerrisk.entity.DueDiligenceStatus;
import com.fdaml.customerrisk.rules.ReviewStatus;
import com.fdaml.customerrisk.rules.RiskBand;
import java.time.Instant;
import java.time.LocalDate;

/** One row of the Risk Profiles list. */
public record CustomerSummaryDto(String customerId, String displayName, CustomerType customerType, String sector,
                                 int riskScore, RiskBand riskBand, ReviewStatus reviewStatus,
                                 DueDiligenceStatus dueDiligenceStatus, LocalDate nextReviewDueOn,
                                 Instant assessedAt) {

    public static CustomerSummaryDto from(CustomerProfile c) {
        return new CustomerSummaryDto(c.getCustomerId(), c.getDisplayName(), c.getCustomerType(), c.getSector(),
                c.getRiskScore(), c.getRiskBand(), c.getReviewStatus(), c.getDueDiligenceStatus(),
                c.getNextReviewDueOn(), c.getAssessedAt());
    }
}
