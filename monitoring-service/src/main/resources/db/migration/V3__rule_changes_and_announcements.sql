-- Threshold changes that one person proposes and another approves (§7).
ALTER TABLE rule_versions ADD COLUMN change_reason VARCHAR(500);
ALTER TABLE rule_versions ADD COLUMN created_by_name VARCHAR(120);
ALTER TABLE rule_versions ADD COLUMN approved_by_name VARCHAR(120);

-- Empty until the transaction service has been told about this result. Rows from before this column existed are
-- empty too, so transactions checked earlier are announced on the next start.
ALTER TABLE monitoring_results ADD COLUMN announced_at TIMESTAMP(6);
CREATE INDEX idx_monitoring_results_announced ON monitoring_results (announced_at, id);
