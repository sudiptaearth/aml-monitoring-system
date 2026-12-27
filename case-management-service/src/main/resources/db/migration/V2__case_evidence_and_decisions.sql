CREATE TABLE case_evidence (
    id                 BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_ref           BIGINT        NOT NULL,
    file_name          VARCHAR(255)  NOT NULL,
    external_reference VARCHAR(200)  NOT NULL,
    declared_sha256    VARCHAR(64)   NOT NULL,
    added_by           VARCHAR(40)   NOT NULL,
    added_by_name      VARCHAR(120)  NOT NULL,
    added_at           TIMESTAMP(6)  NOT NULL,
    CONSTRAINT fk_case_evidence_case FOREIGN KEY (case_ref) REFERENCES cases (id)
);

CREATE INDEX idx_case_evidence_case ON case_evidence (case_ref, id);

CREATE TABLE case_decisions (
    id              BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_ref        BIGINT        NOT NULL,
    submission_ref  BIGINT        NOT NULL,
    decision        VARCHAR(40)   NOT NULL,
    rationale       VARCHAR(2000) NOT NULL,
    decided_by      VARCHAR(40)   NOT NULL,
    decided_by_name VARCHAR(120)  NOT NULL,
    decided_at      TIMESTAMP(6)  NOT NULL,
    CONSTRAINT fk_case_decision_case FOREIGN KEY (case_ref) REFERENCES cases (id),
    CONSTRAINT fk_case_decision_submission FOREIGN KEY (submission_ref) REFERENCES case_status_changes (id),
    CONSTRAINT uk_case_decision_submission UNIQUE (submission_ref)
);

CREATE INDEX idx_case_decision_case ON case_decisions (case_ref, id);
