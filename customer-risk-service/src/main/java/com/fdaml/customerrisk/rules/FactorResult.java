package com.fdaml.customerrisk.rules;

import java.math.BigDecimal;

/** One weighted factor. {@code level} is null when the input was missing; contribution = weight x rating. */
public record FactorResult(RiskDimension dimension, FactorLevel level, BigDecimal weight, int rating,
                           BigDecimal contribution, String reasonCode, String explanation) {
}
