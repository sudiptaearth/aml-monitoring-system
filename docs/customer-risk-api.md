# Customer risk API

Use the gateway at `http://localhost:8080/api/v1`. Login as `analyst` and send its access token as a Bearer token.
Only `AML_ANALYST`, `SENIOR_INVESTIGATOR`, and `COMPLIANCE_MANAGER` can create reviews or assessments.
Examples use synthetic data.

`GET /customers/risk-factors` returns the supported factor codes, dimensions, explanations and normalized ratings
for the current model. The React risk profile page uses this catalogue to submit assessments.

## Start a risk review

**POST** `/customers/CUS-10025/risk-reviews`

```json
{
  "reason": "Scheduled customer risk review"
}
```

The required `reason` must not be blank and can contain at most 500 characters. A successful response is
**201 Created**:

```json
{
  "reviewId": "RR-<generated-id>",
  "customerId": "CUS-10025",
  "reason": "Scheduled customer risk review",
  "startedBy": "USR-101",
  "startedAt": "2026-12-25T07:30:00Z"
}
```

The review is stored in `customer_risk_db.risk_reviews`. Starting a review does not change the risk score or
complete a review. Listing and completing reviews, linking them to assessments, and review approval are not yet
implemented.

## Record a risk assessment

**POST** `/customers/CUS-10025/risk-assessments`

```json
{
  "factors": [
    "COMPANY_LAYERED",
    "JURISDICTION_ELEVATED",
    "CROSS_BORDER_PAYMENTS",
    "VOLUME_HIGH",
    "SCREENING_RESOLVED",
    "BEHAVIOUR_MATERIAL_DEVIATION",
    "DILIGENCE_REVIEW_DUE"
  ],
  "rationale": "Review of synthetic risk factors"
}
```

A successful request returns **201 Created** with the updated risk profile, including the score, band,
methodology version, reason codes, factors and assessment history. For the sample factors, the score is 68 and the
band is `HIGH`. `GET /customers/CUS-10025/risk-profile` returns the new assessment as the current profile.

`rationale` is required and limited to 500 characters. `factors` is a required array of existing `FactorLevel`
codes. At most one factor per risk dimension may be supplied. The scoring model assigns a rating of 60 and
`FACTOR_DATA_MISSING` to each omitted dimension; an empty array therefore records an assessment with all seven
factors missing. The supported codes and dimensions are defined in
`customer-risk-service/src/main/java/com/fdaml/customerrisk/rules/FactorLevel.java`.

The server calculates the result with `RISK-MODEL-1.0`, records the authenticated user and preserves earlier
assessments. It does not accept a score supplied by the caller. An assessment can be recorded independently of a
review and does not complete one.

## Errors and audit

Both endpoints return `400` for invalid input, `401` for missing or invalid authentication, `403` for a role without
write access and `404` for an unknown customer. A concurrent profile update can return `409`; fetch the profile and
try again. Changes publish audit events after the database commit using the project's best-effort Kafka audit mechanism.
Audit delivery during a broker failure is not guaranteed.

Flyway creates the `risk_reviews` table when the updated service starts; do not run the migration manually. These
endpoints do not implement idempotency keys, so do not retry a successful request as a new action.
