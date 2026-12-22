-- Customer risk schema (case study §5, §14). Every timestamp is UTC.
-- customer_profiles repeats the latest assessment's result so lists can filter and sort without a join;
-- risk_assessments keeps every result ever recorded, each with the factors and model version behind it.

CREATE TABLE customer_profiles (
    id                   BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    customer_id          VARCHAR(80)  NOT NULL,
    display_name         VARCHAR(160) NOT NULL,
    customer_type        VARCHAR(20)  NOT NULL,
    sector               VARCHAR(80)  NOT NULL,
    onboarded_on         DATE         NOT NULL,
    due_diligence_status VARCHAR(20)  NOT NULL,
    last_reviewed_at     TIMESTAMP(6) NULL,
    next_review_due_on   DATE         NULL,
    risk_score           INT          NOT NULL,
    risk_band            VARCHAR(20)  NOT NULL,
    review_status        VARCHAR(20)  NOT NULL,
    assessed_at          TIMESTAMP(6) NOT NULL,
    version              BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_customer_id UNIQUE (customer_id),
    CONSTRAINT ck_profile_score CHECK (risk_score BETWEEN 0 AND 100)
);

CREATE INDEX idx_profile_band_score ON customer_profiles (risk_band, risk_score);
CREATE INDEX idx_profile_score ON customer_profiles (risk_score);
CREATE INDEX idx_profile_review ON customer_profiles (review_status, next_review_due_on);

CREATE TABLE risk_assessments (
    id                  BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    assessment_id       VARCHAR(40)  NOT NULL,
    customer_profile_id BIGINT       NOT NULL,
    risk_score          INT          NOT NULL,
    risk_band           VARCHAR(20)  NOT NULL,
    methodology_version VARCHAR(40)  NOT NULL,
    review_status       VARCHAR(20)  NOT NULL,
    rationale           VARCHAR(500) NOT NULL,
    assessed_by         VARCHAR(80)  NOT NULL,
    assessed_at         TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_assessment_id UNIQUE (assessment_id),
    CONSTRAINT fk_assessment_profile FOREIGN KEY (customer_profile_id) REFERENCES customer_profiles (id),
    CONSTRAINT ck_assessment_score CHECK (risk_score BETWEEN 0 AND 100)
);

CREATE INDEX idx_assessment_profile_time ON risk_assessments (customer_profile_id, assessed_at);

CREATE TABLE risk_factors (
    id            BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    assessment_id BIGINT        NOT NULL,
    dimension     VARCHAR(40)   NOT NULL,
    factor_level  VARCHAR(60)   NULL,
    weight        DECIMAL(4, 2) NOT NULL,
    rating        INT           NOT NULL,
    contribution  DECIMAL(5, 2) NOT NULL,
    reason_code   VARCHAR(60)   NULL,
    explanation   VARCHAR(300)  NOT NULL,
    CONSTRAINT uk_factor_per_assessment UNIQUE (assessment_id, dimension),
    CONSTRAINT fk_factor_assessment FOREIGN KEY (assessment_id) REFERENCES risk_assessments (id),
    CONSTRAINT ck_factor_rating CHECK (rating BETWEEN 0 AND 100)
);
