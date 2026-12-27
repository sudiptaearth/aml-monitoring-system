CREATE TABLE case_tasks (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_ref BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    due_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(40) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    completed_by VARCHAR(40),
    completed_at TIMESTAMP(6),
    CONSTRAINT fk_case_task_case FOREIGN KEY (case_ref) REFERENCES cases (id)
);

CREATE INDEX idx_case_task_due ON case_tasks (case_ref, completed_at, due_at);
