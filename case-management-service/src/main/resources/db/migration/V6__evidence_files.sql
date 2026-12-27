CREATE TABLE evidence_documents (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_ref BIGINT NOT NULL,
    classification VARCHAR(30) NOT NULL,
    created_by VARCHAR(40) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_evidence_document_case FOREIGN KEY (case_ref) REFERENCES cases(id)
);

CREATE INDEX idx_evidence_documents_case ON evidence_documents(case_ref, id);

CREATE TABLE evidence_file_versions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    document_ref BIGINT NOT NULL,
    version_number INT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    object_key VARCHAR(200) NOT NULL,
    sha256 VARCHAR(64) NOT NULL,
    size_bytes BIGINT NOT NULL,
    uploaded_by VARCHAR(40) NOT NULL,
    uploaded_by_name VARCHAR(120) NOT NULL,
    uploaded_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_evidence_file_document FOREIGN KEY (document_ref) REFERENCES evidence_documents(id),
    CONSTRAINT uk_evidence_file_version UNIQUE (document_ref, version_number),
    CONSTRAINT uk_evidence_object_key UNIQUE (object_key)
);

CREATE TABLE evidence_access_logs (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_id VARCHAR(40) NOT NULL,
    document_id BIGINT,
    version_number INT,
    actor_id VARCHAR(40) NOT NULL,
    action VARCHAR(30) NOT NULL,
    outcome VARCHAR(20) NOT NULL,
    occurred_at TIMESTAMP(6) NOT NULL
);

CREATE INDEX idx_evidence_access_case ON evidence_access_logs(case_id, occurred_at);
