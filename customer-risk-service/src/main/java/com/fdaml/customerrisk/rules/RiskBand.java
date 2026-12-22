package com.fdaml.customerrisk.rules;

/** Illustrative training bands from case study §5; not regulatory standards. */
public enum RiskBand {
    LOW, MEDIUM, HIGH, VERY_HIGH;

    public static RiskBand forScore(int score) {
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("score must be between 0 and 100");
        }
        if (score >= 80) {
            return VERY_HIGH;
        }
        if (score >= 60) {
            return HIGH;
        }
        return score >= 30 ? MEDIUM : LOW;
    }
}
