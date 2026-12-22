-- The seven roles from case study §2. Codes match the frontend (src/config/roles.js) and JWT "roles" claim.
INSERT INTO roles (code, name, description) VALUES
 ('COMPLIANCE_ADMIN',     'Compliance Administrator',  'Manage permitted roles, rule configuration permissions and reference data'),
 ('AML_ANALYST',          'AML Analyst',               'Review alerts, examine patterns and document findings'),
 ('SENIOR_INVESTIGATOR',  'Senior Investigator',       'Investigate complex cases, review evidence and request checks'),
 ('COMPLIANCE_MANAGER',   'Compliance Manager / MLRO', 'Review escalations and authorise designated decisions and reports'),
 ('FRAUD_ANALYST',        'Fraud Analyst',             'Review fraud-related transaction patterns and alerts'),
 ('AUDITOR',              'Auditor',                   'Review approved audit records, controls and reporting evidence'),
 ('READ_ONLY_MANAGEMENT', 'Read-only Management',      'View authorised aggregate metrics and operational reports');
