-- Starter rules for synthetic training data. The thresholds are illustrative, not regulatory advice (§7: parameters
-- require validation, calibration and formal approval).

INSERT INTO monitoring_rules (rule_code, rule_name, description, rule_type) VALUES
('TM-001', 'High-Value Transaction',
 'Flags a single transaction at or above the review threshold for its currency.', 'HIGH_VALUE'),
('TM-002', 'Possible Structuring',
 'Flags repeated cash deposits just below 50,000 INR within a short window, a pattern that can indicate splitting a larger sum.',
 'STRUCTURING'),
('TM-003', 'Rapid Movement of Funds',
 'Flags a large incoming credit when most of it leaves the account again within the window.', 'RAPID_MOVEMENT');

INSERT INTO rule_versions (rule_id, rule_version, status, severity, parameters, effective_from, created_by, approved_by, created_at)
SELECT id, 1, 'ACTIVE', 'MEDIUM',
       '{"thresholds":{"INR":1000000,"USD":12000,"EUR":11000,"AED":44000}}',
       '2026-01-01', 'SYSTEM_SEED', 'SYSTEM_SEED', '2026-01-01 00:00:00'
FROM monitoring_rules WHERE rule_code = 'TM-001';

INSERT INTO rule_versions (rule_id, rule_version, status, severity, parameters, effective_from, created_by, approved_by, created_at)
SELECT id, 1, 'ACTIVE', 'HIGH',
       '{"transactionType":"CASH_DEPOSIT","currency":"INR","amountFrom":40000,"amountBelow":50000,"minimumCount":4,"windowHours":48}',
       '2026-01-01', 'SYSTEM_SEED', 'SYSTEM_SEED', '2026-01-01 00:00:00'
FROM monitoring_rules WHERE rule_code = 'TM-002';

INSERT INTO rule_versions (rule_id, rule_version, status, severity, parameters, effective_from, created_by, approved_by, created_at)
SELECT id, 1, 'ACTIVE', 'CRITICAL',
       '{"minimumIncoming":{"INR":500000,"USD":6000,"EUR":5500,"AED":22000},"minimumOutflowRatio":0.8,"windowMinutes":60}',
       '2026-01-01', 'SYSTEM_SEED', 'SYSTEM_SEED', '2026-01-01 00:00:00'
FROM monitoring_rules WHERE rule_code = 'TM-003';
