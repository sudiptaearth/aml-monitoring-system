CREATE INDEX idx_case_created_at ON cases (created_at);
CREATE INDEX idx_case_status_changed_at ON case_status_changes (to_status, changed_at);
