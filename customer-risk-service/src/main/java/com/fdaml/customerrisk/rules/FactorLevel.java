package com.fdaml.customerrisk.rules;

import static com.fdaml.customerrisk.rules.RiskDimension.ACCOUNT_BEHAVIOUR;
import static com.fdaml.customerrisk.rules.RiskDimension.CUSTOMER_PROFILE;
import static com.fdaml.customerrisk.rules.RiskDimension.EXPECTED_ACTIVITY;
import static com.fdaml.customerrisk.rules.RiskDimension.GEOGRAPHY;
import static com.fdaml.customerrisk.rules.RiskDimension.PRODUCT_SERVICE;
import static com.fdaml.customerrisk.rules.RiskDimension.SCREENING;

/**
 * Documented normalisation (FR-RISK-3): each observed level maps to one rating from 0 (no concern) to 100.
 * Levels describe business facts only; nationality, religion, gender and other protected characteristics are
 * deliberately not inputs (FR-RISK-7). Levels that raise concern carry the reason code shown to analysts.
 */
public enum FactorLevel {

    INDIVIDUAL(CUSTOMER_PROFILE, 15, null, "Individual customer"),
    COMPANY_SIMPLE(CUSTOMER_PROFILE, 30, null, "Company with a simple, verified ownership structure"),
    COMPANY_LAYERED(CUSTOMER_PROFILE, 55, null, "Company with layered ownership, all owners verified"),
    COMPANY_COMPLEX(CUSTOMER_PROFILE, 85, "COMPLEX_OWNERSHIP", "Company with complex ownership that is hard to trace"),

    JURISDICTION_STANDARD(GEOGRAPHY, 10, null, "Operates in a standard-risk jurisdiction"),
    JURISDICTION_ELEVATED(GEOGRAPHY, 55, null, "Some activity in an elevated-risk jurisdiction"),
    JURISDICTION_HIGH(GEOGRAPHY, 90, "HIGH_RISK_JURISDICTION", "Main activity in a jurisdiction classified high risk"),

    BASIC_ACCOUNT(PRODUCT_SERVICE, 10, null, "Basic account services only"),
    PAYMENTS_AND_CARDS(PRODUCT_SERVICE, 30, null, "Domestic payments and cards"),
    CROSS_BORDER_PAYMENTS(PRODUCT_SERVICE, 55, null, "Uses cross-border payments"),
    CASH_INTENSIVE(PRODUCT_SERVICE, 80, "CASH_INTENSIVE_PRODUCTS", "Relies on cash deposits and withdrawals"),

    VOLUME_LOW(EXPECTED_ACTIVITY, 10, null, "Low declared volumes with known counterparties"),
    VOLUME_MODERATE(EXPECTED_ACTIVITY, 30, null, "Moderate declared volumes"),
    VOLUME_HIGH(EXPECTED_ACTIVITY, 55, null, "High declared volumes"),
    VOLUME_HIGH_VARIED(EXPECTED_ACTIVITY, 80, "HIGH_EXPECTED_ACTIVITY",
            "High declared volumes with many changing counterparties"),

    SCREENING_CLEAR(SCREENING, 0, null, "No screening matches"),
    SCREENING_RESOLVED(SCREENING, 50, null, "An earlier potential match was reviewed and resolved"),
    SCREENING_PENDING(SCREENING, 80, "SCREENING_MATCH_PENDING", "A potential screening match is waiting for review"),
    SCREENING_CONFIRMED(SCREENING, 100, "SCREENING_MATCH_CONFIRMED", "A screening match was verified"),

    BEHAVIOUR_CONSISTENT(ACCOUNT_BEHAVIOUR, 5, null, "Activity matches the declared pattern"),
    BEHAVIOUR_MINOR_DEVIATION(ACCOUNT_BEHAVIOUR, 40, null, "Minor deviations from the declared pattern"),
    BEHAVIOUR_MATERIAL_DEVIATION(ACCOUNT_BEHAVIOUR, 90, "ACTIVITY_DEVIATION",
            "Material deviation from established activity"),

    DILIGENCE_CURRENT(RiskDimension.DUE_DILIGENCE, 0, null, "Due diligence is complete and up to date"),
    DILIGENCE_INCOMPLETE(RiskDimension.DUE_DILIGENCE, 80, "DUE_DILIGENCE_INCOMPLETE",
            "Due-diligence information is still outstanding"),
    DILIGENCE_REVIEW_DUE(RiskDimension.DUE_DILIGENCE, 100, "DUE_DILIGENCE_REVIEW_DUE",
            "The scheduled due-diligence review is overdue");

    private final RiskDimension dimension;
    private final int rating;
    private final String reasonCode;
    private final String explanation;

    FactorLevel(RiskDimension dimension, int rating, String reasonCode, String explanation) {
        this.dimension = dimension;
        this.rating = rating;
        this.reasonCode = reasonCode;
        this.explanation = explanation;
    }

    public RiskDimension dimension() {
        return dimension;
    }

    public int rating() {
        return rating;
    }

    public String reasonCode() {
        return reasonCode;
    }

    public String explanation() {
        return explanation;
    }
}
