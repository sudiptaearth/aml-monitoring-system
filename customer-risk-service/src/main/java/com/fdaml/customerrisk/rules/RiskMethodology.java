package com.fdaml.customerrisk.rules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A versioned, documented weighted score (§5): {@code score = sum(weight x rating)}, rounded half up to 0-100.
 *
 * <ul>
 *   <li>Weights cover every dimension and add up to exactly 1; anything else is refused at construction.</li>
 *   <li>A missing input is never treated as "no risk": it is rated {@value #MISSING_RATING}, explained with
 *       {@value #MISSING_REASON}, and the profile needs review.</li>
 *   <li>Review is required for HIGH and VERY_HIGH bands and whenever any factor carries a reason code.</li>
 * </ul>
 *
 * Changing a weight, a rating in {@link FactorLevel} or a band means a new version, so old results stay explainable.
 */
public final class RiskMethodology {

    public static final int MISSING_RATING = 60;
    public static final String MISSING_REASON = "FACTOR_DATA_MISSING";

    public static final RiskMethodology V1_0 = new RiskMethodology("RISK-MODEL-1.0", Map.of(
            RiskDimension.CUSTOMER_PROFILE, new BigDecimal("0.15"),
            RiskDimension.GEOGRAPHY, new BigDecimal("0.15"),
            RiskDimension.PRODUCT_SERVICE, new BigDecimal("0.10"),
            RiskDimension.EXPECTED_ACTIVITY, new BigDecimal("0.10"),
            RiskDimension.SCREENING, new BigDecimal("0.15"),
            RiskDimension.ACCOUNT_BEHAVIOUR, new BigDecimal("0.20"),
            RiskDimension.DUE_DILIGENCE, new BigDecimal("0.15")));

    private final String version;
    private final Map<RiskDimension, BigDecimal> weights;

    public RiskMethodology(String version, Map<RiskDimension, BigDecimal> weights) {
        BigDecimal total = weights.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (weights.size() != RiskDimension.values().length || total.compareTo(BigDecimal.ONE) != 0
                || weights.values().stream().anyMatch(w -> w.signum() <= 0)) {
            throw new IllegalArgumentException("Weights must be positive, cover every dimension and add up to 1");
        }
        this.version = version;
        this.weights = new EnumMap<>(weights);
    }

    public String version() {
        return version;
    }

    public ScoreResult score(Collection<FactorLevel> inputs) {
        Map<RiskDimension, FactorLevel> byDimension = new EnumMap<>(RiskDimension.class);
        for (FactorLevel level : inputs) {
            if (byDimension.put(level.dimension(), level) != null) {
                throw new IllegalArgumentException("More than one input for " + level.dimension());
            }
        }
        List<FactorResult> factors = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (RiskDimension dimension : RiskDimension.values()) {
            FactorResult factor = rate(dimension, byDimension.get(dimension));
            factors.add(factor);
            total = total.add(factor.contribution());
        }
        int score = total.setScale(0, RoundingMode.HALF_UP).intValueExact();
        RiskBand band = RiskBand.forScore(score);
        boolean review = band.compareTo(RiskBand.HIGH) >= 0
                || factors.stream().anyMatch(f -> f.reasonCode() != null);
        return new ScoreResult(score, band, version, review ? ReviewStatus.REVIEW_REQUIRED : ReviewStatus.UP_TO_DATE,
                List.copyOf(factors));
    }

    private FactorResult rate(RiskDimension dimension, FactorLevel level) {
        BigDecimal weight = weights.get(dimension);
        int rating = level == null ? MISSING_RATING : level.rating();
        BigDecimal contribution = weight.multiply(BigDecimal.valueOf(rating)).setScale(2, RoundingMode.HALF_UP);
        return level == null
                ? new FactorResult(dimension, null, weight, rating, contribution, MISSING_REASON,
                        "No information recorded; rated " + MISSING_RATING + " until it is provided")
                : new FactorResult(dimension, level, weight, rating, contribution, level.reasonCode(),
                        level.explanation());
    }
}
