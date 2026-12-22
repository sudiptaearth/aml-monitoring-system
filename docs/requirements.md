# FD-AML business requirements and functional specification

Source: *Fraud Detection & AML Monitoring System* case study, §1-10. Training build with synthetic data only (§22).
A monitoring alert is an indication for review, not proof of fraud or money laundering.

## 1. Purpose and scope
An enterprise-style web application for a bank or regulated payment provider that evaluates customer risk, monitors
transactions, raises explainable alerts, supports investigation workflows and keeps evidence for compliance reporting.

**In scope:** risk profiling, transaction ingestion and monitoring, rule-based alerts, case management, compliance
reporting workflow, audit trail, role-based access, Docker Compose deployment, Jenkins CI.
**Out of scope (training build):** enterprise SSO/OIDC, production certification, real customer data, regulator
connectivity (submission is simulated and tracked by reference only).

## 2. Business objectives
| ID | Objective |
|---|---|
| BO-1 | Establish customer risk profiles using approved, documented risk factors |
| BO-2 | Monitor transactions using configurable rules and risk signals |
| BO-3 | Generate alerts for review without assuming criminal intent |
| BO-4 | Support assignment, investigation, escalation and closure of cases |
| BO-5 | Maintain controlled compliance reporting and suspicious-activity escalation |
| BO-6 | Record access, changes, decisions and report exports |
| BO-7 | Provide dashboards for alert volume, case ageing and operational performance |

## 3. Users and roles
| Role code | Role | Responsibilities |
|---|---|---|
| `COMPLIANCE_ADMIN` | Compliance Administrator | Manage roles, rule-configuration permissions, reference data |
| `AML_ANALYST` | AML Analyst | Review alerts, examine patterns, document findings |
| `SENIOR_INVESTIGATOR` | Senior Investigator | Investigate complex cases, review evidence, request checks |
| `COMPLIANCE_MANAGER` | Compliance Manager / MLRO | Review escalations, authorise decisions and reports |
| `FRAUD_ANALYST` | Fraud Analyst | Review fraud-related patterns and alerts |
| `AUDITOR` | Auditor | Read approved audit records, controls and reporting evidence |
| `READ_ONLY_MANAGEMENT` | Read-only Management | View authorised aggregate metrics and reports |

### Permission matrix (§16)
| Action | Analyst | Senior Inv. | Manager/MLRO | Auditor | Admin |
|---|---|---|---|---|---|
| Review assigned alerts | Yes | Yes | Authorised | Read-only | Explicit grant |
| Update investigation notes | Assigned cases | Authorised cases | Review scope | No | Explicit grant |
| Escalate a case | Yes | Yes | Yes | No | Explicit grant |
| Approve designated reports | No | Delegated | Yes | No | Explicit grant |
| Activate monitoring rule | No | No | If authorised | No | Approved governance |
| View audit records | Limited | Limited | Authorised | Read-only | Authorised |
| Manage user roles | No | No | No by default | No | Yes |

Maker-checker applies: rule authors cannot approve their own rules; report preparers cannot approve their own reports.

## 4. Functional requirements

### FR-RISK Customer risk profiling (§4.1, §5)
- FR-RISK-1 Record identity and due-diligence status per customer.
- FR-RISK-2 Record approved risk factors: customer type, geography, product/service, expected activity, screening results, account behaviour, due-diligence freshness.
- FR-RISK-3 Score = Σ(weight × normalised factor rating), 0-100, with a versioned methodology (`RISK-MODEL-1.x`), documented normalisation, weight validation and missing-data handling.
- FR-RISK-4 Bands (illustrative): 0-29 Low, 30-59 Medium, 60-79 High, 80-100 Very High.
- FR-RISK-5 Store score, band, reason codes and model version on every assessment; keep history.
- FR-RISK-6 Flag manual review, incomplete or overdue reviews; reassess on material change or schedule.
- FR-RISK-7 Do not use protected characteristics as unjustified risk proxies.

### FR-TXN Transaction ingestion (§4.2, §6)
- FR-TXN-1 Accept events through an authenticated API (`POST /api/v1/transactions/events`) with an `Idempotency-Key`.
- FR-TXN-2 Validate and normalise timestamps (UTC), amounts (`DECIMAL(19,2)`), currency (ISO 4217) and identifiers.
- FR-TXN-3 Reject or quarantine invalid events with a reason in `ingestion_errors`.
- FR-TXN-4 Enforce unique `source_event_id`; replays change nothing.
- FR-TXN-5 Track processing status: RECEIVED, VALIDATED, MONITORING_PENDING, MONITORED, QUARANTINED, FAILED.
- FR-TXN-6 Publish `TransactionReceived.v1` for monitoring.

### FR-MON Monitoring and detection (§4.3, §6, §7)
- FR-MON-1 Load active, effective-dated rules and the customer's risk context.
- FR-MON-2 Support transaction-level and time-window rules for the seven §6 scenarios: unusual amount, activity deviation (TM-014), rapid movement of funds, repeated transactions, high-risk relationship, unusual account activity, screening alert.
- FR-MON-3 Rules are deterministic per input and version, return a reason code and explanation, and never modify transactions.
- FR-MON-4 Persist monitoring results with the evidence needed to reproduce them.
- FR-MON-5 Simulate a draft rule against stored synthetic history without creating alerts.

### FR-RULE Rule governance (§4.4, §7)
- FR-RULE-1 Rule fields: ruleCode, ruleName, ruleVersion, description, conditions/parameters (JSON), severity (INFO, MEDIUM, HIGH, CRITICAL), effectiveFrom/To, status, createdBy/approvedBy.
- FR-RULE-2 Lifecycle: DRAFT → PENDING_APPROVAL → ACTIVE → RETIRED; activation needs approval by someone other than the author.
- FR-RULE-3 Every change creates a new version; alerts keep the version that produced them.

### FR-ALERT Alerts (§4.4, §7)
- FR-ALERT-1 Create alerts with evidence: triggering transactions, rule code/version, evaluated parameters, matched conditions, time window, source event IDs, processing timestamps, risk profile version, data-quality warnings.
- FR-ALERT-2 Deduplicate repeat alerts within a configured window; prioritise with a documented score.
- FR-ALERT-3 Analysts record a disposition and rationale (close as no concern / false positive, or link to a case).
- FR-ALERT-4 Track alert volume and false-positive trends.

### FR-CASE Case management (§4.5, §8)
- FR-CASE-1 States: NEW, ASSIGNED, UNDER_INVESTIGATION, INFORMATION_REQUESTED, ESCALATED, PENDING_APPROVAL, CLOSED_REVIEWED, REOPENED. Illegal transitions return 409.
- FR-CASE-2 Link many alerts and transactions to one case; assign by team, workload, skill or priority.
- FR-CASE-3 Record notes, structured findings, evidence, tasks and deadlines.
- FR-CASE-4 Escalation, independent review and controlled reopen; closure rationale required.
- FR-CASE-5 Case closure and filing decision are separate records.
- FR-CASE-6 Users cannot open or modify another team's restricted cases (IDOR protection).
- FR-CASE-7 Evidence stored in private object storage with checksum, versions and access log.

### FR-RPT Compliance reporting (§4.6, §9)
- FR-RPT-1 Workflow: DRAFT → VALIDATED → PENDING_APPROVAL → APPROVED or RETURNED → SUBMITTED → ACKNOWLEDGED → AMENDED.
- FR-RPT-2 Report types: internal case summary, monitoring, risk review, ageing, rule performance, audit, regulatory.
- FR-RPT-3 Record approval and submission metadata (reference, timestamps, approver).
- FR-RPT-4 Export (PDF/CSV) restricted by role and audited.

### FR-AUD Audit trail (§4.7, §10)
- FR-AUD-1 Record actor, role, action, entity type and ID, timestamp, outcome, reason code and correlation ID.
- FR-AUD-2 Record rule, model, threshold, permission and decision changes; case assignment; report creation, approval, export and submission; logins.
- FR-AUD-3 Append-only storage, no update/delete endpoints, tamper-evident hash chain.
- FR-AUD-4 Restrict audit access to approved roles; never log passwords, tokens or unnecessary personal data.

### FR-AUTH Authentication (§4.8, §16)
- FR-AUTH-1 Login, refresh, logout and current-user endpoints; BCrypt password hashing.
- FR-AUTH-2 JWT access tokens with signature, issuer, audience and short expiry validated; rotating refresh tokens.
- FR-AUTH-3 Account status (active, locked, disabled); MFA step where configured.
- FR-AUTH-4 Least privilege: authentication alone does not grant access to every record.

## 5. Non-functional requirements
| ID | Requirement |
|---|---|
| NFR-1 | Every request carries an `X-Correlation-Id`, propagated across services and events |
| NFR-2 | Errors use the §13 shape: timestamp, status, code, message, correlationId; 401/403/404/409/422 as specified |
| NFR-3 | Money in exact decimals with explicit currency; timestamps in UTC |
| NFR-4 | Optimistic locking for concurrent case and rule changes |
| NFR-5 | Server-side pagination and filtering for lists |
| NFR-6 | Logs, metrics and traces redact sensitive data |
| NFR-7 | Duplicate events and service failures do not corrupt state |
| NFR-8 | Throughput and latency are measured under representative load before tuning |

## 6. Acceptance criteria (§18)
1. Users authenticate and receive only authorised access.
2. Risk profiles contain documented, versioned assessments.
3. Transaction events are validated and deduplicated.
4. Rules produce explainable and reproducible results.
5. Alerts retain the rule version and evidence that generated them.
6. Analysts investigate cases, record findings and escalate decisions.
7. Compliance reports support review and approval workflows.
8. Sensitive operations generate audit records.
9. Duplicate events and service failures do not corrupt state.
10. Restricted users cannot export or inspect unauthorised records.
