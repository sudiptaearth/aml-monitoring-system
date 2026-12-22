package com.fdaml.customerrisk.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RiskMethodologyTest {

    private static final List<FactorLevel> CLEAN = List.of(FactorLevel.INDIVIDUAL, FactorLevel.JURISDICTION_STANDARD,
            FactorLevel.BASIC_ACCOUNT, FactorLevel.VOLUME_LOW, FactorLevel.SCREENING_CLEAR,
            FactorLevel.BEHAVIOUR_CONSISTENT, FactorLevel.DILIGENCE_CURRENT);

    @Test
    void addsUpWeightTimesRating() {
        ScoreResult result = RiskMethodology.V1_0.score(CLEAN);

        // 0.15*15 + 0.15*10 + 0.10*10 + 0.10*10 + 0.15*0 + 0.20*5 + 0.15*0 = 6.75, rounded half up
        assertThat(result.score()).isEqualTo(7);
        assertThat(result.band()).isEqualTo(RiskBand.LOW);
        assertThat(result.reviewStatus()).isEqualTo(ReviewStatus.UP_TO_DATE);
        assertThat(result.methodologyVersion()).isEqualTo("RISK-MODEL-1.0");
    }

    @Test
    void missingInputIsRatedConservativelyAndNeedsReview() {
        ScoreResult result = RiskMethodology.V1_0.score(CLEAN.stream()
                .filter(l -> l.dimension() != RiskDimension.SCREENING).toList());

        assertThat(result.score()).isEqualTo(16); // 6.75 + 0.15*60 = 15.75
        assertThat(result.reviewStatus()).isEqualTo(ReviewStatus.REVIEW_REQUIRED);
        assertThat(result.factors()).filteredOn(f -> f.dimension() == RiskDimension.SCREENING)
                .singleElement().satisfies(f -> {
                    assertThat(f.level()).isNull();
                    assertThat(f.reasonCode()).isEqualTo("FACTOR_DATA_MISSING");
                });
    }

    @ParameterizedTest
    @CsvSource({"0,LOW", "29,LOW", "30,MEDIUM", "59,MEDIUM", "60,HIGH", "79,HIGH", "80,VERY_HIGH", "100,VERY_HIGH"})
    void bandsFollowTheCaseStudyBoundaries(int score, RiskBand band) {
        assertThat(RiskBand.forScore(score)).isEqualTo(band);
    }

    @Test
    void refusesWeightsThatDoNotCoverEverythingAndDuplicateInputs() {
        assertThatThrownBy(() -> new RiskMethodology("BAD", Map.of(RiskDimension.GEOGRAPHY, BigDecimal.ONE)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RiskMethodology.V1_0.score(
                List.of(FactorLevel.SCREENING_CLEAR, FactorLevel.SCREENING_PENDING)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
