package com.fdaml.customerrisk.rules;

import java.util.List;

/** The explainable outcome of one scoring run, reproducible from its factors and methodology version. */
public record ScoreResult(int score, RiskBand band, String methodologyVersion, ReviewStatus reviewStatus,
                          List<FactorResult> factors) {
}
