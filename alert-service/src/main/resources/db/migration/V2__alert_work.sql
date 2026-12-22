-- Assigning and closing alerts, and the case an alert belongs to (§7).

ALTER TABLE alerts ADD COLUMN assignee_name VARCHAR(120);
ALTER TABLE alerts ADD COLUMN case_id VARCHAR(20);

CREATE INDEX idx_alerts_status ON alerts (status, severity_rank);
CREATE INDEX idx_alerts_case ON alerts (case_id);

-- What people (or a linked case) did with an alert. Only ever added to.
CREATE TABLE alert_actions (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    alert_id   BIGINT       NOT NULL,
    action     VARCHAR(40)  NOT NULL,
    detail     VARCHAR(2000),
    actor_id   VARCHAR(80)  NOT NULL,
    actor_name VARCHAR(120) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_alert_actions_alert FOREIGN KEY (alert_id) REFERENCES alerts (id)
);
