package com.fdaml.customerrisk.dto;

import com.fdaml.customerrisk.entity.CustomerType;
import com.fdaml.customerrisk.entity.DueDiligenceStatus;
import com.fdaml.customerrisk.rules.ReviewStatus;
import com.fdaml.customerrisk.rules.RiskBand;

/** Optional filters; null means "any". {@code search} matches part of the customer ID or name. */
public record CustomerSearchCriteria(String search, RiskBand riskBand, ReviewStatus reviewStatus,
                                     CustomerType customerType, DueDiligenceStatus dueDiligenceStatus) {
}
