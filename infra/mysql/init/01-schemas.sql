-- One schema and one least-privilege account per service (no cross-schema access).
-- Development passwords only; real environments inject secrets (see docs/deployment.md).
-- Synthetic data only: never load real customer records into this database.

CREATE DATABASE IF NOT EXISTS identity_db        CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS customer_risk_db   CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS transaction_db     CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS monitoring_db      CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS alert_db           CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS case_db            CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS reporting_db       CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS audit_db           CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'identity_svc'@'%'   IDENTIFIED BY 'identity_dev_pw';
CREATE USER IF NOT EXISTS 'risk_svc'@'%'       IDENTIFIED BY 'risk_dev_pw';
CREATE USER IF NOT EXISTS 'transaction_svc'@'%' IDENTIFIED BY 'transaction_dev_pw';
CREATE USER IF NOT EXISTS 'monitoring_svc'@'%' IDENTIFIED BY 'monitoring_dev_pw';
CREATE USER IF NOT EXISTS 'alert_svc'@'%'      IDENTIFIED BY 'alert_dev_pw';
CREATE USER IF NOT EXISTS 'case_svc'@'%'       IDENTIFIED BY 'case_dev_pw';
CREATE USER IF NOT EXISTS 'reporting_svc'@'%'  IDENTIFIED BY 'reporting_dev_pw';
CREATE USER IF NOT EXISTS 'audit_svc'@'%'      IDENTIFIED BY 'audit_dev_pw';

GRANT ALL PRIVILEGES ON identity_db.*      TO 'identity_svc'@'%';
GRANT ALL PRIVILEGES ON customer_risk_db.* TO 'risk_svc'@'%';
GRANT ALL PRIVILEGES ON transaction_db.*   TO 'transaction_svc'@'%';
GRANT ALL PRIVILEGES ON monitoring_db.*    TO 'monitoring_svc'@'%';
GRANT ALL PRIVILEGES ON alert_db.*         TO 'alert_svc'@'%';
GRANT ALL PRIVILEGES ON case_db.*          TO 'case_svc'@'%';
GRANT ALL PRIVILEGES ON reporting_db.*     TO 'reporting_svc'@'%';
-- The audit account may create its tables via Flyway; Phase 1 tightens runtime access to INSERT and SELECT only.
GRANT ALL PRIVILEGES ON audit_db.*         TO 'audit_svc'@'%';

FLUSH PRIVILEGES;
