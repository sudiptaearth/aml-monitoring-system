# FD-AML architecture

> **This is the target design from the case study, not a description of the code.** The [technical overview](technical-overview.md)
> describes what runs today. The main differences:
> - The gateway has no rate limit.
> - Services call each other with Spring's `RestClient`, not Feign.
> - Monitoring publishes rule matches (`fdaml.monitoring.results.v1`), and the alert service turns them into alerts.
> - Reports are started by hand in the portal. The reporting service doesn't use Kafka for case events or store files.
> - Some table names differ, and sign-in has no MFA step.

Diagrams use Mermaid (renders on GitHub and in most Markdown viewers).

## Logical architecture (§3)
```mermaid
flowchart TB
  users["Analysts · Investigators · Managers · Auditors · Admins"] --> portal["React 19 compliance portal<br/>(nginx, /api proxied)"]
  portal --> gw["Spring Cloud Gateway<br/>routing · JWT check · rate limit · correlation ID"]
  gw -. registers .-> eureka["Eureka discovery"]
  gw --> idn["identity-service"]
  gw --> risk["customer-risk-service"]
  gw --> txn["transaction-service"]
  gw --> mon["monitoring-service"]
  gw --> alr["alert-service"]
  gw --> cas["case-management-service"]
  gw --> rpt["compliance-reporting-service"]
  gw --> aud["audit-service"]
  subgraph data["Data and messaging"]
    mysql[("MySQL 8<br/>one schema per service")]
    kafka{{"Kafka 4 (KRaft)"}}
    s3[("SeaweedFS S3<br/>private evidence")]
  end
  idn & risk & txn & mon & alr & cas & rpt & aud --> mysql
  txn & mon & alr & cas & rpt --> kafka
  cas & rpt --> s3
```

## Event flow (§6, §19)
```mermaid
flowchart LR
  src["Core banking / payments"] -->|POST /transactions/events<br/>Idempotency-Key| txn[transaction-service]
  txn -->|invalid| q[(ingestion_errors)]
  txn -->|TransactionReceived.v1| k1{{fdaml.transactions.received.v1}}
  k1 --> mon[monitoring-service]
  mon -->|Feign + circuit breaker| risk[customer-risk-service]
  mon -->|AlertCreated.v1| k2{{fdaml.alerts.created.v1}}
  k2 --> alr[alert-service]
  alr -->|link to case| cas[case-management-service]
  cas -->|CaseStatusChanged.v1| k3{{fdaml.cases.status-changed.v1}}
  k3 --> rpt[compliance-reporting-service]
  txn & mon & alr & cas & rpt -->|AuditEvent.v1| k4{{fdaml.audit.events.v1}}
  k4 --> aud[audit-service]
```

## Authentication sequence (§16)
```mermaid
sequenceDiagram
  participant U as React portal
  participant G as API gateway
  participant I as identity-service
  participant S as Any service
  participant A as audit-service
  U->>G: POST /api/v1/auth/login (username, password)
  G->>I: forward
  I->>I: BCrypt check, account status, MFA policy
  I-->>U: access JWT (15 min) + refresh cookie (HttpOnly)
  I-)A: AuditEvent LOGIN_SUCCEEDED
  U->>G: GET /api/v1/... Authorization: Bearer
  G->>G: validate signature, issuer, audience, expiry
  G->>S: forward + X-Correlation-Id
  S->>S: method-level authorisation
  S-->>U: response
  U->>G: POST /api/v1/auth/refresh (cookie, CSRF header)
  G->>I: rotate refresh token, new access JWT
```

## Investigation sequence (§8)
```mermaid
sequenceDiagram
  participant M as Monitoring
  participant AL as Alert service
  participant C as Case service
  participant INV as Investigator
  participant MG as Compliance manager
  participant R as Reporting
  M->>AL: matched rule + evidence
  AL->>C: create/link case
  C->>INV: assign
  INV->>C: findings, evidence, recommendation
  C->>MG: escalation / review
  MG->>C: authorised decision
  C->>R: request report preparation
  C->>C: record final state + audit history
```

## Case state machine (§8)
```mermaid
stateDiagram-v2
  [*] --> NEW
  NEW --> ASSIGNED
  ASSIGNED --> UNDER_INVESTIGATION
  UNDER_INVESTIGATION --> INFORMATION_REQUESTED
  INFORMATION_REQUESTED --> UNDER_INVESTIGATION
  UNDER_INVESTIGATION --> ESCALATED
  ESCALATED --> PENDING_APPROVAL
  UNDER_INVESTIGATION --> PENDING_APPROVAL
  PENDING_APPROVAL --> UNDER_INVESTIGATION: returned
  PENDING_APPROVAL --> CLOSED_REVIEWED
  CLOSED_REVIEWED --> REOPENED
  REOPENED --> ASSIGNED
```

## Deployment topology (§19, Docker Compose)
```mermaid
flowchart TB
  browser[Browser] -->|:3000| fe[frontend nginx]
  fe -->|/api| gw[api-gateway :8080]
  gw --> svc["8 services :8081-8088"]
  svc --> eureka[discovery-server :8761]
  gw --> eureka
  svc --> mysql[(mysql :3306)]
  svc --> kafka{{kafka :9092 / host :9094}}
  svc --> s3[(object-storage S3 :8333)]
```
Production would add network isolation, independently scaled services, managed databases, secret management and
centralised observability (§19); see [deployment.md](deployment.md).

## Data ownership (§14)
| Service | Schema | Tables |
|---|---|---|
| identity | `identity_db` | users, roles, user_roles, sessions, refresh_tokens |
| customer risk | `customer_risk_db` | customer_profiles, risk_assessments, risk_factors, risk_reviews |
| transaction | `transaction_db` | transactions, transaction_events, ingestion_errors |
| monitoring | `monitoring_db` | monitoring_rules, rule_versions, rule_approvals, monitoring_results |
| alert | `alert_db` | alerts, alert_evidence, alert_dispositions |
| case | `case_db` | cases, case_alert_links, case_assignments, case_status_changes, investigation_notes, case_decisions, evidence_metadata, evidence_versions, evidence_access_logs |
| reporting | `reporting_db` | compliance_reports, report_reviews, report_submissions |
| audit | `audit_db` | audit_events, audit_integrity_checks |
