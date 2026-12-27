CREATE TABLE risk_reviews (
    id                  BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    review_id           VARCHAR(40)  NOT NULL,
    customer_profile_id BIGINT       NOT NULL,
    reason              VARCHAR(500) NOT NULL,
    started_by          VARCHAR(80)  NOT NULL,
    started_at          TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_risk_review_id UNIQUE (review_id),
    CONSTRAINT fk_risk_review_customer FOREIGN KEY (customer_profile_id) REFERENCES customer_profiles (id)
);

CREATE INDEX idx_risk_review_customer ON risk_reviews (customer_profile_id, started_at);
