-- Case management schema (case study §8, §14). Notes, assignments and status changes are only ever added.

CREATE TABLE cases (
    id               BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    -- CASE-<year>-<id>; set right after the insert in the same transaction, so readers never see it empty.
    case_id          VARCHAR(20),
    title            VARCHAR(200) NOT NULL,
    customer_id      VARCHAR(40),
    priority         VARCHAR(20)  NOT NULL,
    status           VARCHAR(30)  NOT NULL,
    owner_id         VARCHAR(40),
    owner_name       VARCHAR(120),
    created_by       VARCHAR(40)  NOT NULL,
    created_by_name  VARCHAR(120) NOT NULL,
    idempotency_key  VARCHAR(80),
    created_at       TIMESTAMP(6) NOT NULL,
    updated_at       TIMESTAMP(6) NOT NULL,
    version          BIGINT       NOT NULL,
    CONSTRAINT uk_cases_case_id UNIQUE (case_id),
    CONSTRAINT uk_cases_idempotency UNIQUE (created_by, idempotency_key)
);

CREATE INDEX idx_cases_owner_status ON cases (owner_id, status);
CREATE INDEX idx_cases_status ON cases (status);

CREATE TABLE case_alert_links (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_ref   BIGINT       NOT NULL,
    alert_id   VARCHAR(40)  NOT NULL,
    linked_by  VARCHAR(40)  NOT NULL,
    linked_at  TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_case_alert UNIQUE (case_ref, alert_id),
    CONSTRAINT fk_case_alert_case FOREIGN KEY (case_ref) REFERENCES cases (id)
);

CREATE INDEX idx_case_alert_alert ON case_alert_links (alert_id);

CREATE TABLE case_assignments (
    id               BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_ref         BIGINT       NOT NULL,
    assignee_id      VARCHAR(40)  NOT NULL,
    assignee_name    VARCHAR(120) NOT NULL,
    assigned_by      VARCHAR(40)  NOT NULL,
    assigned_by_name VARCHAR(120) NOT NULL,
    assigned_at      TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_case_assignment_case FOREIGN KEY (case_ref) REFERENCES cases (id)
);

CREATE TABLE case_status_changes (
    id              BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_ref        BIGINT       NOT NULL,
    from_status     VARCHAR(30)  NOT NULL,
    to_status       VARCHAR(30)  NOT NULL,
    reason_code     VARCHAR(60),
    rationale       VARCHAR(2000),
    changed_by      VARCHAR(40)  NOT NULL,
    changed_by_name VARCHAR(120) NOT NULL,
    changed_at      TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_case_status_change_case FOREIGN KEY (case_ref) REFERENCES cases (id)
);

CREATE TABLE investigation_notes (
    id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_ref    BIGINT        NOT NULL,
    body        VARCHAR(4000) NOT NULL,
    author_id   VARCHAR(40)   NOT NULL,
    author_name VARCHAR(120)  NOT NULL,
    created_at  TIMESTAMP(6)  NOT NULL,
    CONSTRAINT fk_investigation_note_case FOREIGN KEY (case_ref) REFERENCES cases (id)
);
