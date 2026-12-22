package com.fdaml.customerrisk.dto;

import com.fdaml.customerrisk.entity.RiskFactor;
import com.fdaml.customerrisk.rules.RiskDimension;
import java.math.BigDecimal;

public record RiskFactorDto(RiskDimension dimension, BigDecimal weight, int rating, BigDecimal contribution,
                            String reasonCode, String explanation) {

    public static RiskFactorDto from(RiskFactor f) {
        return new RiskFactorDto(f.getDimension(), f.getWeight(), f.getRating(), f.getContribution(),
                f.getReasonCode(), f.getExplanation());
    }
}
