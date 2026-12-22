-- Monitoring service schema (case study §4.3, §6, §7, §14). Money is DECIMAL(19,2); every timestamp is UTC.

CREATE TABLE monitoring_rules (
    id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    rule_code   VARCHAR(20)   NOT NULL,
    rule_name   VARCHAR(120)  NOT NULL,
    description VARCHAR(1000) NOT NULL,
    rule_type   VARCHAR(30)   NOT NULL,
    CONSTRAINT uk_rule_code UNIQUE (rule_code)
);

-- A version is never edited once it has been active: a change is a new version (FR-RULE-3).
CREATE TABLE rule_versions (
    id             BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    rule_id        BIGINT        NOT NULL,
    rule_version   INT           NOT NULL,
    status         VARCHAR(20)   NOT NULL,
    severity       VARCHAR(20)   NOT NULL,
    parameters     VARCHAR(2000) NOT NULL,
    effective_from DATE          NOT NULL,
    effective_to   DATE,
    created_by     VARCHAR(80)   NOT NULL,
    approved_by    VARCHAR(80),
    created_at     TIMESTAMP(6)  NOT NULL,
    CONSTRAINT uk_rule_version UNIQUE (rule_id, rule_version),
    CONSTRAINT fk_rule_versions_rule FOREIGN KEY (rule_id) REFERENCES monitoring_rules (id)
);

CREATE INDEX idx_rule_versions_status ON rule_versions (status);

-- This service's own copy of what it needs for time-window rules (no reads across service schemas).
CREATE TABLE monitored_transactions (
    id               BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    transaction_id   VARCHAR(80)    NOT NULL,
    source_event_id  VARCHAR(100)   NOT NULL,
    customer_id      VARCHAR(80)    NOT NULL,
    transaction_type VARCHAR(40)    NOT NULL,
    channel          VARCHAR(20)    NOT NULL,
    direction        VARCHAR(20)    NOT NULL,
    amount           DECIMAL(19, 2) NOT NULL,
    currency         VARCHAR(3)     NOT NULL,
    event_time       TIMESTAMP(6)   NOT NULL,
    CONSTRAINT uk_monitored_transaction UNIQUE (transaction_id)
);

CREATE INDEX idx_monitored_customer_time ON monitored_transactions (customer_id, event_time);

-- One row per transaction, matched or not, so it is always clear what was checked and by which versions.
CREATE TABLE monitoring_results (
    id              BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    transaction_id  VARCHAR(80)   NOT NULL,
    customer_id     VARCHAR(80)   NOT NULL,
    outcome         VARCHAR(20)   NOT NULL,
    rules_evaluated VARCHAR(500)  NOT NULL,
    warnings        VARCHAR(1000),
    evaluated_at    TIMESTAMP(6)  NOT NULL,
    correlation_id  VARCHAR(100),
    CONSTRAINT uk_monitoring_result_transaction UNIQUE (transaction_id)
);

-- One row per rule that matched. published_at stays empty until the broker confirms, so a match is never lost.
CREATE TABLE rule_matches (
    id                BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    match_id          VARCHAR(36)   NOT NULL,
    transaction_id    VARCHAR(80)   NOT NULL,
    customer_id       VARCHAR(80)   NOT NULL,
    rule_code         VARCHAR(20)   NOT NULL,
    rule_name         VARCHAR(120)  NOT NULL,
    rule_version      INT           NOT NULL,
    severity          VARCHAR(20)   NOT NULL,
    reason_code       VARCHAR(60)   NOT NULL,
    explanation       VARCHAR(1000) NOT NULL,
    parameters        VARCHAR(2000) NOT NULL,
    window_start      TIMESTAMP(6)  NOT NULL,
    window_end        TIMESTAMP(6)  NOT NULL,
    transaction_count INT           NOT NULL,
    transaction_ids   VARCHAR(4000) NOT NULL,
    matched_at        TIMESTAMP(6)  NOT NULL,
    correlation_id    VARCHAR(100),
    published_at      TIMESTAMP(6),
    CONSTRAINT uk_match_id UNIQUE (match_id),
    CONSTRAINT uk_match_transaction_rule UNIQUE (transaction_id, rule_code, rule_version)
);
