-- Audit service schema (case study §10, §14). Append-only: the service never updates or deletes rows.
-- Each row's record_hash = SHA-256(previous_hash | canonical fields), forming a tamper-evident chain.

CREATE TABLE audit_events (
    id              BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    audit_event_id  VARCHAR(40)  NOT NULL,
    source_event_id VARCHAR(64)  NOT NULL,
    producer        VARCHAR(60)  NOT NULL,
    actor_id        VARCHAR(40)  NOT NULL,
    actor_role      VARCHAR(255),
    action          VARCHAR(60)  NOT NULL,
    entity_type     VARCHAR(40),
    entity_id       VARCHAR(80),
    outcome         VARCHAR(20)  NOT NULL,
    reason_code     VARCHAR(60),
    correlation_id  VARCHAR(100),
    event_time      TIMESTAMP(6) NOT NULL,
    recorded_at     TIMESTAMP(6) NOT NULL,
    previous_hash   VARCHAR(64)  NOT NULL,
    record_hash     VARCHAR(64)  NOT NULL,
    CONSTRAINT uk_audit_events_audit_event_id UNIQUE (audit_event_id),
    CONSTRAINT uk_audit_events_source_event_id UNIQUE (source_event_id)
);

CREATE INDEX idx_audit_actor_time ON audit_events (actor_id, event_time);
CREATE INDEX idx_audit_action_time ON audit_events (action, event_time);
CREATE INDEX idx_audit_entity ON audit_events (entity_id);
CREATE INDEX idx_audit_correlation ON audit_events (correlation_id);

CREATE TABLE audit_integrity_checks (
    id               BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    checked_at       TIMESTAMP(6) NOT NULL,
    checked_by       VARCHAR(40)  NOT NULL,
    events_checked   BIGINT       NOT NULL,
    valid            BOOLEAN      NOT NULL,
    first_invalid_id VARCHAR(40)
);
