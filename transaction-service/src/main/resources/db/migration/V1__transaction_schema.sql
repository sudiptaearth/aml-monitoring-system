-- Transaction service schema (case study §6, §14). Money is DECIMAL(19,2); every timestamp is UTC.
-- source_event_id and transaction_id are unique, so a replayed event can never be stored twice (FR-TXN-4).

CREATE TABLE transactions (
    id                BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    transaction_id    VARCHAR(80)    NOT NULL,
    source_event_id   VARCHAR(100)   NOT NULL,
    customer_id       VARCHAR(80)    NOT NULL,
    transaction_type  VARCHAR(40)    NOT NULL,
    channel           VARCHAR(20)    NOT NULL,
    direction         VARCHAR(20)    NOT NULL,
    amount            DECIMAL(19, 2) NOT NULL,
    currency          CHAR(3)        NOT NULL,
    event_time        TIMESTAMP(6)   NOT NULL,
    ingestion_time    TIMESTAMP(6)   NOT NULL,
    processing_status VARCHAR(30)    NOT NULL,
    status_updated_at TIMESTAMP(6)   NOT NULL,
    correlation_id    VARCHAR(100),
    version           BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uk_transaction_id UNIQUE (transaction_id),
    CONSTRAINT uk_source_event_id UNIQUE (source_event_id),
    CONSTRAINT ck_transactions_amount_positive CHECK (amount > 0)
);

CREATE INDEX idx_txn_customer_time ON transactions (customer_id, event_time);
CREATE INDEX idx_txn_status_time ON transactions (processing_status, event_time);
CREATE INDEX idx_txn_event_time ON transactions (event_time);

-- Quarantined events (FR-TXN-3): identifiers and the failed checks only, never the raw payload.
CREATE TABLE ingestion_errors (
    id              BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    error_id        VARCHAR(20)   NOT NULL,
    source_event_id VARCHAR(100),
    transaction_id  VARCHAR(80),
    idempotency_key VARCHAR(100),
    reason_code     VARCHAR(40)   NOT NULL,
    details         VARCHAR(1000) NOT NULL,
    received_at     TIMESTAMP(6)  NOT NULL,
    correlation_id  VARCHAR(100),
    CONSTRAINT uk_ingestion_errors_error_id UNIQUE (error_id)
);

CREATE INDEX idx_ingestion_errors_received ON ingestion_errors (received_at);

-- What each Idempotency-Key produced, so retries return the original answer.
CREATE TABLE idempotency_keys (
    id              BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash    VARCHAR(64)     NOT NULL,
    outcome         VARCHAR(20)  NOT NULL,
    reference       VARCHAR(80)  NOT NULL,
    created_at      TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_idempotency_key UNIQUE (idempotency_key)
);
