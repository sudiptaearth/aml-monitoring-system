CREATE TABLE compliance_reports (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    report_id VARCHAR(40) NOT NULL,
    report_type VARCHAR(30) NOT NULL,
    case_id VARCHAR(40),
    title VARCHAR(200) NOT NULL,
    narrative VARCHAR(4000) NOT NULL,
    status VARCHAR(30) NOT NULL,
    prepared_by VARCHAR(40) NOT NULL,
    prepared_by_name VARCHAR(120) NOT NULL,
    approved_by VARCHAR(40),
    submission_reference VARCHAR(120),
    acknowledgement_reference VARCHAR(120),
    previous_report_id VARCHAR(40),
    idempotency_key VARCHAR(80) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT uk_report_id UNIQUE (report_id),
    CONSTRAINT uk_report_request UNIQUE (prepared_by, idempotency_key)
);

CREATE INDEX idx_report_status ON compliance_reports (status);
CREATE INDEX idx_report_case ON compliance_reports (case_id);

CREATE TABLE report_history (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    report_ref BIGINT NOT NULL,
    action VARCHAR(30) NOT NULL,
    from_status VARCHAR(30),
    to_status VARCHAR(30) NOT NULL,
    actor_id VARCHAR(40) NOT NULL,
    actor_name VARCHAR(120) NOT NULL,
    reason VARCHAR(2000),
    occurred_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_report_history_report FOREIGN KEY (report_ref) REFERENCES compliance_reports (id)
);
