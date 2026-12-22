-- Alert service schema (case study §4.4, §7, §14). Every timestamp is UTC.
-- The alert id shown to people is AL-(10000 + id).

CREATE TABLE alerts (
    id                BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    customer_id       VARCHAR(80)   NOT NULL,
    rule_code         VARCHAR(20)   NOT NULL,
    rule_name         VARCHAR(120)  NOT NULL,
    rule_version      INT           NOT NULL,
    severity          VARCHAR(20)   NOT NULL,
    severity_rank     INT           NOT NULL,
    reason_code       VARCHAR(60)   NOT NULL,
    status            VARCHAR(30)   NOT NULL,
    assignee          VARCHAR(80),
    match_count       INT           NOT NULL,
    first_activity_at TIMESTAMP(6)  NOT NULL,
    last_activity_at  TIMESTAMP(6)  NOT NULL,
    created_at        TIMESTAMP(6)  NOT NULL,
    updated_at        TIMESTAMP(6)  NOT NULL,
    announced_at      TIMESTAMP(6),
    version           BIGINT        NOT NULL DEFAULT 0
);

CREATE INDEX idx_alerts_queue ON alerts (severity_rank, last_activity_at);
CREATE INDEX idx_alerts_dedup ON alerts (customer_id, rule_code, rule_version, status);
CREATE INDEX idx_alerts_created ON alerts (created_at);

-- One row per rule match. match_id is unique, so a redelivered match changes nothing.
CREATE TABLE alert_evidence (
    id                BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    alert_id          BIGINT        NOT NULL,
    match_id          VARCHAR(36)   NOT NULL,
    trigger_txn_id    VARCHAR(80)   NOT NULL,
    explanation       VARCHAR(1000) NOT NULL,
    parameters        VARCHAR(2000) NOT NULL,
    window_start      TIMESTAMP(6)  NOT NULL,
    window_end        TIMESTAMP(6)  NOT NULL,
    transaction_count INT           NOT NULL,
    matched_at        TIMESTAMP(6)  NOT NULL,
    correlation_id    VARCHAR(100),
    CONSTRAINT uk_alert_evidence_match UNIQUE (match_id),
    CONSTRAINT fk_alert_evidence_alert FOREIGN KEY (alert_id) REFERENCES alerts (id)
);

-- The transactions behind an alert, each listed once however many matches include it.
CREATE TABLE alert_transactions (
    id               BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    alert_id         BIGINT         NOT NULL,
    transaction_id   VARCHAR(80)    NOT NULL,
    source_event_id  VARCHAR(100)   NOT NULL,
    event_time       TIMESTAMP(6)   NOT NULL,
    amount           DECIMAL(19, 2) NOT NULL,
    currency         VARCHAR(3)     NOT NULL,
    transaction_type VARCHAR(40)    NOT NULL,
    channel          VARCHAR(20)    NOT NULL,
    direction        VARCHAR(20)    NOT NULL,
    CONSTRAINT uk_alert_transaction UNIQUE (alert_id, transaction_id),
    CONSTRAINT fk_alert_transactions_alert FOREIGN KEY (alert_id) REFERENCES alerts (id)
);
