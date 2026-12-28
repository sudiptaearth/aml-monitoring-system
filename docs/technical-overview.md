# Technical overview

How Sentinel AML (the FD-AML case study build) is put together and how a transaction travels through it. This page describes
the code as it runs today. [architecture.md](architecture.md) has the full target design, and [RUNNING.md](../RUNNING.md)
explains how to start it.

**On this page:** [In short](#in-short) · [Technology](#technology) · [Architecture](#architecture) ·
[Services](#services) · [Event flow](#event-flow) · [Data](#data) · [Detection rules](#detection-rules) ·
[Life cycles](#life-cycles) · [Security](#security) · [Audit trail](#audit-trail) · [Running it](#running-it) ·
[Tests and CI](#tests-and-ci) · [Repository layout](#repository-layout) · [Roadmap](#roadmap)

## In short
- Transactions arrive over REST. They are validated, stored once, and sent on through Kafka.
- Three configurable rules check every transaction. A match becomes an alert that explains itself in plain words.
- Analysts close alerts or open cases from them. Whoever owns or submits a case can't close it.
- Rule changes also need two people: one proposes, another approves.
- Closed cases can lead to a compliance report, which a second person approves. Sending it to a regulator is simulated.
- User actions on alerts, cases, rules, reports, customer risk and accounts go to an audit trail in which later edits can be
  detected.

## Technology
| Area | Used here |
|---|---|
| Language | Java 21 |
| Services | Spring Boot 4.1.1, Spring Security, Spring Data JPA (Hibernate 7.4), Flyway, Spring for Apache Kafka |
| Platform | Spring Cloud 2025.1.6: Gateway (WebFlux) and Netflix Eureka |
| Messaging | Apache Kafka 4.1.1 in KRaft mode, so without ZooKeeper |
| Database | MySQL: 8.4 in Docker, 8 or 9 without Docker |
| Portal | React 19, React Router 7, Axios, Vite 8 |
| Tests | JUnit 6 with Spring Boot Test, Vitest 5 with Testing Library |
| Build and CI | Maven, npm, GitHub Actions, Jenkins |

The reasons behind the main choices are in the [decision records](adr/).

## Architecture
```mermaid
flowchart TB
  user["Browser"] --> portal["React portal<br/>:3000"]
  portal -->|"/api"| gw["API gateway<br/>:8080"]
  src["Transaction source"] -->|"POST /transactions/events"| gw
  gw -.->|"looks up services"| eureka["Eureka<br/>:8761"]
  services["<b>Business services</b> :8081 to :8088<br/>identity · customer-risk · transaction · monitoring<br/>alert · case-management · reporting · audit"]
  gw --> services
  services --> mysql[("MySQL<br/>one schema per service")]
  services <--> kafka{{"Kafka"}}
```

- **One entry point.** The browser only talks to one address. The portal's web server passes `/api` to the gateway, so
  the cookies stay on the same origin.
- **The gateway** finds services through Eureka, checks the access token and gives each request a correlation ID. The ID
  travels through the services, Kafka messages, logs and audit records.
- **Communication.** Services exchange versioned Kafka events. The transaction service also retrieves monitoring
  results over HTTP. The reporting service calls the alert, case and transaction summaries for the dashboard, and checks a
  report's case with the case service. With risk screening on, monitoring also asks the customer risk service for the rating.
- **Circuit breakers.** Resilience4j protects five service-to-service HTTP calls independently: monitoring results, the
  three dashboard summaries and the report's case check. The optional customer risk lookup retries instead. After at least
  five calls, a 50% failure rate in the last ten opens the affected circuit for 30 seconds. The next requests allow two
  trial calls; successful trials close it. Client-specific HTTP 4xx responses do not trip a shared circuit. Gateway
  routes and Kafka consumers are not covered by these breakers.

**Operational analytics.** `GET /api/v1/alerts/analytics` returns daily alert creation counts for the last 30 UTC
dates. `GET /api/v1/cases/analytics` returns daily case openings and closure events plus current open-case ageing
buckets (under 7, 7 to under 30, 30 to under 90, and 90 or more days since creation). Repeat closures after reopening
are counted as separate closure events. Both endpoints are restricted to management, senior investigators,
auditors and compliance administrators. False-positive rates are not included.

## Services
| Service | Port | Responsible for | API under `/api/v1` |
|---|---|---|---|
| `api-gateway` | 8080 | Routing, first token check, correlation IDs | all |
| `discovery-server` | 8761 | Eureka service registry | |
| `identity-service` | 8081 | Sign-in, tokens, users and roles | `/auth`, `/users`, `/roles` |
| `customer-risk-service` | 8082 | Customer risk profiles, reviews and versioned assessments | `/customers` |
| `transaction-service` | 8083 | Receiving, validating and searching transactions | `/transactions` |
| `monitoring-service` | 8084 | Detection rules, their versions and approvals | `/rules`, `/monitoring-results` |
| `alert-service` | 8085 | Alerts, their evidence, assignment and closing | `/alerts` |
| `case-management-service` | 8086 | Cases, decisions, evidence metadata and files, tasks and reminders | `/cases`, `/tasks`, `/notifications` |
| `compliance-reporting-service` | 8087 | Dashboard summary and compliance report workflows | `/dashboard`, `/compliance-reports` |
| `audit-service` | 8088 | Audit trail and its integrity check | `/audit-events` |

Every service reports its state at `/actuator/health`. Errors share one JSON format, defined in `common-lib`.

**Customer risk score.** Seven weighted factors, such as geography, screening and account behaviour, give a score from 0 to
100: Low below 30, Medium from 30, High from 60 and Very high from 80. Missing information is rated 60, never as "no
risk", and sends the profile to review. Every score keeps the version of the method behind it.
An optional fixed policy, `RISK-001 v1`, retrieves the current customer-risk snapshot for each new transaction and
creates a separate risk alert for every High or Very High result. Low and Medium results do not produce this alert.
The snapshot records the score, band, methodology and assessment time. This fixed policy is not a configurable or
maker-checker-governed database rule; its code is reserved. Other transaction rules continue to run independently.

Risk screening is **disabled by default**. To enable it, provision a dedicated high-entropy secret of at least
32 characters as `FDAML_MONITORING_RISK_KEY` in both monitoring and customer-risk services, set
`FDAML_MONITORING_RISK_ENABLED=true` on monitoring, and configure `FDAML_MONITORING_RISK_URL` if needed.
Only loopback may use HTTP; remote connections must use HTTPS. Restrict access to the customer-risk internal endpoint
and manage the credential as a secret. The endpoint does not accept a user token as a replacement for this key.
When the lookup fails or a customer profile is missing, monitoring retries rather than skipping the check. This can
block the affected Kafka partition and delay unrelated customers on that partition until the issue is resolved.
Enabling the policy does not retrospectively rescreen already-processed transactions.

## Event flow
```mermaid
flowchart LR
  src["Transaction source"] -->|"REST"| txn["transaction-service"]
  txn -->|"transactions.received"| mon["monitoring-service"]
  mon -->|"transactions.monitored"| txn
  mon -->|"monitoring.results"| alr["alert-service"]
  cas["case-management-service"] -->|"cases.status-changed"| alr
  idn["identity-service"] & crs["customer-risk-service"] & rep["compliance-reporting-service"] & mon & alr & cas -->|"audit.events"| aud["audit-service"]
```

| Topic | Event | From | To |
|---|---|---|---|
| `fdaml.transactions.received.v1` | A transaction was stored | transaction | monitoring |
| `fdaml.transactions.monitored.v1` | A transaction was checked, with the outcome | monitoring | transaction |
| `fdaml.monitoring.results.v1` | A rule matched, with the evidence | monitoring | alert |
| `fdaml.alerts.created.v1` | A new alert was raised | alert | open for new consumers |
| `fdaml.cases.status-changed.v1` | An alert was linked to a case, or a case changed status | case-management | alert |
| `fdaml.audit.events.v1` | Someone did, or was refused, something | identity, customer-risk, monitoring, alert, case-management, compliance-reporting | audit |

Each topic has 3 partitions. Events are JSON in a common envelope: event ID, type, schema version, time, producer and
correlation ID.

**Repeats are safe:**
- Sending a transaction needs an `Idempotency-Key`. The same request again returns the first result, and a known event or
  transaction ID is refused.
- Invalid transactions are quarantined with their reasons.
- Monitoring checks each transaction once, an alert takes in each match once, and the audit trail stores each event once.
- When the transaction, monitoring or alert service can't process a message, Kafka delivers it again, with growing
  pauses of up to 30 seconds.

### Transaction monitoring result API

`GET /api/v1/transactions/{transactionId}/monitoring-results` returns the monitoring result and matched rule details
for an existing transaction. For Postman, use the gateway URL
`http://localhost:8080/api/v1/transactions/TXN-1/monitoring-results`, replacing `TXN-1` with an existing transaction ID.
Send an analyst, fraud analyst, senior investigator or compliance manager access token as a Bearer token.

A `200` response includes the transaction and customer IDs, outcome (`MATCHED` or `NO_MATCH`), evaluated rules,
warnings, evaluation time and a `matches` array. The array can be empty. A `404` means the transaction does not exist
or monitoring has not recorded its result yet; monitoring runs asynchronously, so retry later for a pending transaction.
A `503` means the monitoring service is unavailable. The transaction service retrieves the result from the monitoring
service and forwards the authenticated user's token; it does not read the monitoring database.

## Data
Each service has its own schema and its own MySQL account, which can only reach that schema. Flyway creates and updates the
tables, and Hibernate checks them at start-up.

| Schema | Tables |
|---|---|
| `identity_db` | `users`, `roles`, `user_roles`, `sessions`, `refresh_tokens` |
| `customer_risk_db` | `customer_profiles`, `risk_assessments`, `risk_factors`, `risk_reviews` |
| `transaction_db` | `transactions`, `ingestion_errors`, `idempotency_keys` |
| `monitoring_db` | `monitoring_rules`, `rule_versions`, `monitored_transactions`, `monitoring_results`, `rule_matches` |
| `alert_db` | `alerts`, `alert_evidence`, `alert_transactions`, `alert_actions` |
| `case_db` | `cases`, `case_alert_links`, `case_assignments`, `case_status_changes`, `investigation_notes`, `case_evidence`, `evidence_documents`, `evidence_file_versions`, `evidence_access_logs`, `case_decisions`, `case_notifications`, `case_tasks` |
| `reporting_db` | `compliance_reports`, `report_history` |
| `audit_db` | `audit_events`, `audit_integrity_checks` |

Times are stored in UTC. Alerts and cases carry a version number, so two people can't overwrite each other's changes.

## Detection rules
| Rule | Looks for | Starting thresholds | Severity |
|---|---|---|---|
| `TM-001` High-Value Transaction | One transaction at or above the limit for its currency | INR 1,000,000 · USD 12,000 · EUR 11,000 · AED 44,000 | Medium |
| `TM-002` Possible Structuring | Repeated cash deposits just below a limit | 4 or more from INR 40,000 to under 50,000 within 48 hours | High |
| `TM-003` Rapid Movement of Funds | A large credit that mostly leaves again | 80% or more within 60 minutes, from INR 500,000 · USD 6,000 · EUR 5,500 · AED 22,000 | Critical |

- The thresholds are examples for training, not regulatory advice. Amounts are never converted between currencies.
- Rules look at transaction time in both directions, so a transaction that arrives late still counts.
- Each alert keeps the rule version, the thresholds, the transactions and a sentence that explains the match.
- A new match joins an open alert for the same customer, rule and rule version when the activity is within 7 days.
  Otherwise it opens a new alert.

## Life cycles
### Alert
```mermaid
stateDiagram-v2
  [*] --> NEW
  NEW --> IN_REVIEW: assigned
  NEW --> LINKED_TO_CASE: case opened
  IN_REVIEW --> LINKED_TO_CASE: case opened
  IN_REVIEW --> CLOSED_FALSE_POSITIVE
  IN_REVIEW --> CLOSED_NO_CONCERN
  LINKED_TO_CASE --> CLOSED_WITH_CASE: case closed
  CLOSED_WITH_CASE --> LINKED_TO_CASE: case reopened
```

Closing needs an outcome and a written reason. Analysts close their own alerts; senior investigators and managers can close
any, including new ones. Once a case is open, the alert follows the case.

### Case
```mermaid
stateDiagram-v2
  [*] --> NEW
  NEW --> ASSIGNED
  ASSIGNED --> UNDER_INVESTIGATION
  UNDER_INVESTIGATION --> INFORMATION_REQUESTED
  INFORMATION_REQUESTED --> UNDER_INVESTIGATION
  UNDER_INVESTIGATION --> ESCALATED
  UNDER_INVESTIGATION --> PENDING_APPROVAL
  ESCALATED --> PENDING_APPROVAL
  PENDING_APPROVAL --> UNDER_INVESTIGATION: returned
  PENDING_APPROVAL --> CLOSED_REVIEWED: approved
  CLOSED_REVIEWED --> REOPENED
  REOPENED --> ASSIGNED
```

Escalating, submitting, returning, closing and reopening need a listed reason and at least 20 characters of explanation. Any
move that isn't in the diagram is refused.

### Rule version
```mermaid
stateDiagram-v2
  [*] --> DRAFT: saved as draft
  [*] --> PENDING_APPROVAL: proposed directly
  DRAFT --> PENDING_APPROVAL: submitted
  PENDING_APPROVAL --> ACTIVE: approved
  PENDING_APPROVAL --> REJECTED
  ACTIVE --> RETIRED: a newer version is approved
```

A new version applies to transactions dated from the day of its approval (UTC). The earlier version still applies to older
transactions, even when they arrive later.

### Two-person approval
| Decision | Who can make it | Who can't |
|---|---|---|
| Close a case | Senior investigator or manager | The owner of the case, and whoever submitted it |
| Record a case decision, such as "report review needed" | Manager | The owner of the case, and whoever submitted it |
| Approve or return a compliance report | Manager | Whoever prepared it |
| Approve a rule change | Manager or administrator | Whoever proposed it |

The services enforce this, not only the portal. Refused attempts are recorded in the audit trail as `DENIED`.

## Security
### Sign-in and tokens
- Passwords are hashed with BCrypt (strength 12). Five wrong passwords in a row lock the account.
- The access token is a signed JWT (HS256) that lasts 15 minutes. The portal keeps it in memory only.
- The refresh token is random, stored only as a hash, and kept in an `HttpOnly`, `SameSite=Strict` cookie. A session lasts
  up to 8 hours.
- Each refresh token works once. Using one again ends the whole session, because it may have been stolen.
- Refresh and sign-out use the cookie, so they also need a matching CSRF header.
- The gateway checks the token's signature, issuer, audience and expiry. Each service checks them again and applies its own
  permissions.

### Roles
| | AML Analyst | Fraud Analyst | Senior Investigator | Manager / MLRO | Administrator | Auditor | Read-only Management |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Overview | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| Transactions, risk profiles | ✓ | ✓ | ✓ | ✓ | | | |
| Start risk reviews, record risk assessments | ✓ | | ✓ | ✓ | | | |
| See alerts | ✓ | ✓ | ✓ | ✓ | | ✓ | |
| Assign and close alerts | own | own | ✓ | ✓ | | | |
| Work on cases | own | | ✓ | ✓ | | | |
| Approve and close cases | | | ✓ | ✓ | | | |
| Record case decisions | | | | ✓ | | | |
| Reopen cases | | | | ✓ | | | |
| Notifications and task reminders | own | | own | own | | | |
| Prepare compliance reports | | | ✓ | ✓ | | | |
| Approve reports, record submission | | | | ✓ | | | |
| See compliance reports | | | ✓ | ✓ | | final | final |
| Export reports (CSV, PDF) | | | | ✓ | | ✓ | |
| Operational analytics | | | ✓ | ✓ | ✓ | ✓ | ✓ |
| See rules | ✓ | ✓ | ✓ | ✓ | ✓ | | |
| Propose and approve rule changes | | | | ✓ | ✓ | | |
| Audit trail | own | | own | ✓ | ✓ | ✓ | |
| Users and roles | | | | | ✓ | | |

"Own" also covers picking up alerts and cases that nobody owns yet. In the audit trail it means the user's own actions.
"Final" means reports that are approved or further along.

The passwords and the token secret in this repository are for local use. [deployment.md](deployment.md) explains what to
replace elsewhere.

## Audit trail
Each record says who did what, to what, when, with which outcome and reason.

```mermaid
flowchart LR
  g["64 zeros"] --> r1["Record 1<br/>hash = SHA-256(previous hash + fields)"]
  r1 --> r2["Record 2<br/>hash = SHA-256(previous hash + fields)"]
  r2 --> r3["Record 3 …"]
```

- Every record includes the hash of the one before it. Changing, removing or reordering a record inside the chain breaks it.
- `POST /api/v1/audit-events/integrity-checks` recalculates the chain and reports the first record that doesn't fit.
  Auditors and administrators can run it.
- The service offers no way to edit or delete a record.
- Successful changes are published after they are saved, so the trail never shows something that was rolled back.
  Delivery is best effort; there is no durable outbox guaranteeing that every audit event reaches Kafka.

## Running it
Both ways run the same services, with the same portal address, demo users and data.

| | With Docker | Without Docker |
|---|---|---|
| Command | `./run.sh` | `./run-local.sh` or `.\run-local.cmd` |
| MySQL | `mysql:8.4` image, not reachable from the computer by default | A separate copy of the installed MySQL, port 3307 |
| Kafka | `apache/kafka:4.1.1` image, port 9094 | Kafka 4.1.1 fetched by Maven unless installed, port 9094 |
| Portal | nginx, port 3000 | The gateway serves it, port 3000 |
| Business services | One container | One Java process |
| Data and logs | Docker volumes and container logs | The `.run-local/` folder |

On a laptop, the eight business services share one Java process to save memory (`local-services/`). Each has its own
port, Eureka entry and database. `SEPARATE=1 ./run.sh` gives each its own container instead. Both Compose modes are
configured to start an S3-compatible store. Evidence upload is disabled until a private bucket and credentials are
configured; see [case evidence API](case-evidence-and-decisions-api.md). A local-directory mode is available for
synthetic development data only; it is not object storage. Real SeaweedFS interoperability still needs verification
in the target environment.

## Tests and CI
| What | How | Covers |
|---|---|---|
| Backend | `./mvnw verify` | Rules, permissions, token handling, APIs, event formats and the audit chain. Services run against an in-memory H2 database, so no MySQL or Kafka is needed. |
| Portal | `npm test`, `npm run lint` and `npm run build` in `frontend-react/` | Screens, role-based access, the API client and session refresh |

GitHub Actions runs both for every pull request and every push to `main`. The `Jenkinsfile` has the same steps for Jenkins.

`tools/demo-data/` sends 5,000 made-up transactions and 50 invalid ones through the real API. That is a quick check of the
whole flow.

## Repository layout
| Path | Contents |
|---|---|
| `*-service/`, `api-gateway/`, `discovery-server/` | One Maven module per service, each split into `controller`, `service`, `rules`, `entity`, `repository` and `events` |
| `common-lib/` | Shared error format, correlation ID, audit helper, event types and topic names |
| `local-services/` | Runs the business services in one Java process |
| `frontend-react/` | The portal, with one folder per feature in `src/features/` |
| `infra/` | Dockerfiles, MySQL set-up, evidence store settings |
| `tools/` | Demo data and the launcher for running without Docker |
| `docs/` | This page, the [walkthrough](walkthrough/README.md), requirements, architecture, wireframes and decision records |

## Roadmap
Current gaps include:

- **Compliance reports**: real regulatory submission integration. Submission is currently simulated.
- **Evidence files**: malware scanning, and a check against a real object store. Upload, versions, checksums and access logs
  work, and are off until storage is configured.
- **Rule simulation enhancements**: version comparisons and false-positive estimates require suitable labelled data.
- **Analytics and notifications**: false-positive rates, email or push reminders and additional notification types.
- **Guaranteed event delivery**: an outbox and dead-letter topics, so that events also survive a long Kafka outage.
- **Delivery pipeline**: add image publishing and deployment to the CI steps.

[RUNNING.md](../RUNNING.md#what-is-not-built-yet) has the current scope in detail.
