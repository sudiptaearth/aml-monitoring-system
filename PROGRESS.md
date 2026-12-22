# FD-AML build progress

Resume point if a work session breaks. Plan: [delivery plan](https://claude.ai/artifact/YYuXFWFkPUeUqoQ1oinVvR).
Scorecard: [completeness checklist](https://claude.ai/artifact/1HRdbXVkdRVkdvne8Ud36z).

**Rules:** never push to GitHub or open a PR unless Sudipta explicitly says so. Commit locally only.

## Where the work lives

- Main working copy: `/Users/sudipta/Code/2026/AML/aml-monitoring-system` on Sudipta's Mac, branch `local-dev`.
- `local-dev` merges the Phase 0 backend branch (`claude/project-thread-eh04kp`) and the frontend shell
  branch (`frontend-shell`). Both cloud threads that built those have stopped; all work now continues on `local-dev`.
- `origin` is GitHub with push disabled (`git remote -v` shows `DISABLED-...` as the push URL).
- Where Phase 0 and the frontend thread both created `frontend-react/`, the frontend thread's fuller shell was kept.

## MVP: everything merged into `local-dev` (2026-12-22)

`phase2-transactions`, `phase3-monitoring`, `phase4-cases` and `phase3-customer-risk` are merged. The `wt-*` worktrees are
no longer needed. The sections below describe each slice as it was built; this one says what changed since.

### Done
- Alerts: assign, close with an outcome and rationale, history. An alert follows its case (linked, closed, reopened) through
  Kafka. One open case per alert.
- Rules: threshold changes proposed by one administrator or manager and approved by another. An approved version applies to
  transactions dated from that day.
- Transactions show what monitoring found (`fdaml.transactions.monitored.v1`, relayed by monitoring-service).
- Overview with real counts from `GET /alerts/summary`, `/cases/summary` and `/transactions/summary`, plus work lists.
- Case Evidence tab with the linked alerts and their transactions. Customer risk shown on alerts and cases.
- All 500 demo customers have a risk rating. `RuleMatchedV1` and the audit publisher (`AuditTrail`) live in common-lib.
- Screens that are not built are off the menu. RUNNING.md is one path; [docs/flow.md](docs/flow.md) has the flowchart.

### Checked
- Unit and slice tests for all modules (H2) and the frontend, plus lint and production build.
- The full flow in a browser as analyst, mlro, admin and auditor, on the real jars with MySQL 8.0, Kafka 4.1.1, Eureka and
  the gateway as plain processes. Also refused actions (403), a second case on one alert (409), reopening, and the new rule
  version on a live transaction.
- **Not checked:** `./run.sh` and the Docker images with this version, MySQL 8.4, and upgrading a database that already
  holds data from one of the worktrees.

### Next
- Compliance reports; evidence upload; rule simulation; notifications and analytics.
- An outbox, so a Kafka outage can't lose a case-to-alert update or an audit event (Phase 6).
- Move the copied `SecurityConfig` into common-lib. Read assignees from identity-service instead of a fixed list.

### Less memory (2026-12-22)
- On Sudipta's Mac, Docker has 3.8 GB. The 14 containers needed more, so services restarted and health checks timed out.
- The seven business services now share one container (`local-services/`, a class loader per service). MySQL and Kafka
  use small settings, Kafka's health check no longer starts a JVM, and the containers no feature uses are off.
  `SEPARATE=1 ./run.sh` still runs one container per service.
- Measured on real jars outside Docker with 5,000 transactions: 3.8 GB before, 1.3 GB after. The full browser flow passed.
  Not yet run in Docker.

## Phase 0: Setup and design

### Done
- Maven parent POM (Java 21, Spring Boot 4.1.1, Spring Cloud 2025.1.6) with 11 modules. `mvn verify` green.
- `common-lib`: §13 error model, correlation-ID filter + auto-configuration, versioned event envelope and v1 event schemas, Kafka topic names.
- Skeletons for discovery-server, api-gateway (routes for all 8 services, correlation-ID filter) and the 8 business services (§15 package layout, health test each).
- `docker-compose.yml`: MySQL 8.4 (per-service schemas from `infra/mysql/init`, baked into a small image by `infra/mysql/Dockerfile`), Kafka 4.1.1 KRaft + topic init,
  SeaweedFS S3 evidence storage (MinIO images no longer on Docker Hub), Eureka, gateway, 8 services, frontend (nginx).
- Shared `infra/docker/service.Dockerfile`, `.env.example`.

- Full `docker compose up -d --build` verified 2026-12-21: all 14 containers healthy, 9 apps in Eureka, portal 200.
- `Jenkinsfile` stub (checkout, Maven build, unit tests, React tests/build; Phase 6 placeholders) and GitHub Actions CI.
- `docs/`: requirements/functional spec (24.01), architecture + sequence + deployment diagrams in Mermaid (24.02),
  wireframes for all 20 screens (24.06), deployment guide, ADRs 0001-0005.
- `README.md`, `RUNNING.md` (what Sudipta runs and sees per slice), `./run.sh` one-command runner, Maven wrapper.

Phase 0 is complete locally.

## Frontend (React shell, `frontend-react/`)

### Done
- Vite + React 19 + React Router 7 + Axios, ESLint, Vitest (19 tests), production build OK.
- Roles, nav and registry of all 20 screens (`src/config/`); AuthContext (login, MFA step, logout, refresh-cookie restore, dev mock sign-in).
- apiClient: in-memory bearer token, single shared refresh on 401, correlation IDs, idempotency keys, safe error mapping.
- Service modules per domain; ProtectedRoute + router; Auth/Analyst/Investigator/Admin layouts; 10 reusable components.
- Live screens: Login (1), Overview (2), Alert Queue (5), Audit Trail (17); the other 16 are placeholders.
- Dockerfile + nginx.conf (proxies `/api` to the gateway).

### Next
- Update scorecard statuses (01.05-01.07, 13, 14, 15, 19, 24.07).
- Page 18 User and Role Administration in Phase 1.

## How we work now (Sudipta, 2026-12-21)
- Sudipta builds and runs the code on the Mac. Claude writes code, scripts and RUNNING.md and only runs quick sanity
  checks (unit tests, compile), not full Compose runs.
- Work in thin vertical slices that are visible in the running app. After each slice, update RUNNING.md
  ("What you can see") and report the exact commands.

## Phase 1: Foundation, identity and audit

### Done
- Slice 1, real sign-in (identity-service): Flyway schema (users, roles, user_roles, sessions, refresh_tokens),
  7 roles seeded, 7 demo users (one per role, password `Demo@2026!`, only when `fdaml.demo.seed-users=true`).
  `POST /api/v1/auth/login|refresh|logout`, `GET /api/v1/auth/me`. HS256 JWT (iss/aud/exp/sub/roles/sid, 15 min),
  rotating one-time refresh token in an HttpOnly cookie, reuse revokes the session, CSRF double-submit on
  refresh/logout, BCrypt(12), lockout after 5 failures, same 401 for unknown user/bad password/locked.
  15 tests (H2 in MySQL mode). Sanity-checked against MySQL 8.4 (migrations + seeding + login + me).

- Slice 2, audit trail: identity-service publishes AuditEvent v1 (LOGIN_SUCCEEDED, LOGIN_FAILED with reason,
  ACCOUNT_LOCKED, LOGOUT, SESSION_REVOKED) to `fdaml.audit.events.v1` (JSON envelope, max.block 2 s so a broker
  outage never blocks sign-in). audit-service consumes it, stores append-only (`@Immutable`, repository without
  delete/update) with a SHA-256 hash chain, idempotent on envelope eventId; `GET /api/v1/audit-events`
  (filters, paging, sort; Auditor/Manager/Admin see all, Analyst/Senior Investigator only their own, others 403);
  `POST /api/v1/audit-events/integrity-checks` (Auditor/Admin). Own JWT validation in audit-service.
  Tests: identity 17, audit 11. Sanity-checked with MySQL + Kafka + both jars (events round-trip, chain valid).
- `run.sh` detects a working Compose (`docker compose`, else `docker-compose`) and explains how to re-link
  Docker Desktop's CLI plugins if they are broken (Sudipta's Mac hit this 2026-12-21).

- Slice 3, Users & Roles (Page 18): `GET /api/v1/users`, `GET /api/v1/roles`, `PUT /api/v1/users/{id}/roles`,
  `PUT /api/v1/users/{id}/status` (COMPLIANCE_ADMIN only, reason code required, no self-change (422, audited as
  DENIED), change revokes the user's sessions, audited USER_ROLES_CHANGED / USER_STATUS_CHANGED). React page with
  table, edit-roles and lock/unlock dialogs (3 Vitest tests). identity tests: 23.
- Gateway JWT validation: every `/api/**` call except login/refresh/logout needs a valid HS256 token (iss, aud, exp);
  401/403 in the §13 shape with correlation ID; `/actuator/**` other than health/info is admin-only. 6 tests.
  **Note for the transactions thread:** transaction endpoints now need `Authorization: Bearer <token>` through the
  gateway; validate the same token in the service (see audit-service `SecurityConfig` for the pattern).
- MySQL fix for Docker Desktop (nofile ulimit, 120 s start period); `./run.sh diagnose`; startup watchdog.
- MySQL still stuck on Sudipta's Mac (18:08Z): init script now baked into an image (no bind mount); run.sh prints
  MySQL state, health log and logs after 90 s; fixed run.sh exiting silently when ~/.docker/config.json is missing.
  22 Dec: stack reached 14/14 healthy on Sudipta's Mac after 48a6e59 (MySQL first, no host port 3306).
- Screens with no backend yet (Overview, Alerts) show "Not available yet" (404 without the §13 body), and the
  gateway no longer duplicates X-Correlation-Id on proxied responses.

### Next
- Move the resource-server config (JWT decoder + roles converter + §13 error writer) into common-lib so every
  service shares it.
- Phase 1 leftovers: gateway rate limiting, MFA (optional, likely N/A), audit DB grants to INSERT/SELECT only.

## Phase 2: Transactions (parallel thread, branch `phase2-transactions`)

Worktree on the Mac: `/Users/sudipta/Code/2026/AML/wt-transactions` (branch `phase2-transactions`, based on
`local-dev` 398bbb1). Kept to transaction-service, the Transaction Explorer screen and `tools/demo-data/`, plus
two lines in the transaction-service block of `docker-compose.yml` and one domain in `StatusBadge`.
Not merged into `local-dev` yet; never pushed.

### Done
- transaction-service: Flyway V1 (`transactions` with unique `transaction_id`/`source_event_id`, DECIMAL(19,2),
  UTC TIMESTAMP(6), status, version; `ingestion_errors`; `idempotency_keys`).
- `POST /api/v1/transactions/events` (COMPLIANCE_ADMIN or a future TRANSACTION_INGESTION service role): requires
  `Idempotency-Key`; same key + same body returns the original answer (200, `Idempotent-Replayed: true`), same key +
  different body 409; validation/normalisation (ids, offset required and converted to UTC, no future times,
  amount > 0 with at most 2 decimals, ISO 4217, type/channel/direction enums) collecting every failure;
  invalid events quarantined in `ingestion_errors` (field + reason codes only, no raw payload) and answered
  400 with the `ING-` reference; an already stored event under a new key is 409 DUPLICATE_EVENT.
- `TransactionReceived` v1 in the common envelope to `fdaml.transactions.received.v1`, keyed by customer id,
  sent after commit; broker ack moves VALIDATED → MONITORING_PENDING. Broker down: row stays VALIDATED.
- `GET /api/v1/transactions` (customer, transaction, direction, status, type, channel, currency, amount range,
  UTC date range; paging; sort), `GET /api/v1/transactions/{id}`, `GET /api/v1/transactions/ingestion-errors`
  (Admin/MLRO). Own JWT validation + `@PreAuthorize` (analysts, fraud, investigator, MLRO read).
- Transaction Explorer (Page 4): FilterPanel, server-paged DataTable, status badges, details dialog; 5 Vitest tests.
- `tools/demo-data/generate_transactions.py` (stdlib Python): 500 customers, 5,000 events by default (50k with a
  flag), deterministic so a rerun is a pure replay; planted UNUSUAL_AMOUNT, STRUCTURING, RAPID_MOVEMENT,
  ACTIVITY_DEVIATION customers; 1% invalid events for quarantine.
- Tests: transaction-service 15 (validator, controller incl. replay/conflict/quarantine/roles, repository
  duplicate rejection). Frontend 27 total pass. Sanity-checked on MySQL 8.0 with the jar (Kafka off):
  2,000 created + 20 quarantined, rerun = 2,000 replayed, 0 new rows.

### Next
- Sudipta: run the slice (RUNNING.md, "Phase 2 slice: transactions"), then merge `phase2-transactions` into
  `local-dev`.
- `GET /transactions/{id}/monitoring-results` and the MONITORED status (Phase 3, monitoring-service consumer).
- Outbox/republish for rows left VALIDATED when Kafka was down (Phase 6); `TRANSACTION_INGESTION` service
  account in identity; counterparty fields for the high-risk relationship scenario.
- Customer Risk Profile (Page 3) and customer-risk-service, the other half of Phase 2.

## Phase 3: Monitoring and alerts (branch `phase3-monitoring`, on top of `phase2-transactions` 7171c4c)

Worktree `/Users/sudipta/Code/2026/AML/wt-monitoring`. Not merged into `local-dev`.

### Done
- monitoring-service: consumes `fdaml.transactions.received.v1`, keeps its own copy, applies the ACTIVE effective-dated
  rules and stores a result per transaction. Rules and parameters live in `monitoring_db` (V2 seed): TM-001 high value,
  TM-002 structuring, TM-003 rapid movement. Sends `RuleMatched` v1 on `fdaml.monitoring.results.v1`; an unsent match
  is re-sent on redelivery. `GET /api/v1/rules`, `GET /api/v1/monitoring-results/summary`.
- alert-service: one alert per customer + rule version, joining matches within 7 days of transaction time while the
  alert is open. Keeps evidence, thresholds and transactions; publishes `AlertCreated` v1. `GET /api/v1/alerts`, `/{id}`.
- Portal: Alert Queue, Alert Details, Rule Management (read-only), "Open case" link for the Cases page.
- `docker-compose.yml`: JWT secret and kafka-init dependency for these two services only.
- Checked 22 Dec outside Docker with real MySQL 8.0, Kafka 4.1.1, gateway, identity and transaction-service: 5,000 demo
  transactions gave exactly the 5 planted structuring and 5 planted rapid-movement customers; portal walked in a browser.
  Not run: `./run.sh`, the Docker images, MySQL 8.4.

### Next
- Alert disposition and assignment; rule drafting, approval and simulation; TM-014 activity deviation.
- transaction-service should move transactions to MONITORED (owned by the transactions thread).
- `RuleMatchedV1` is copied in both services; move it to common-lib when the branches merge.
- Customer risk context (FR-MON-1) once customer-risk-service exists; dead-letter topic (Phase 6).

## Phase 4: Case management (branch `phase4-cases`, worktree `wt-cases`; includes `phase3-monitoring` 7ed2163)

### Done
- One flow end to end: open a case (optionally from an alert id), assign, change status, add notes, see it all in the
  Audit Trail. case-management-service: Flyway schema (cases, case_alert_links, case_assignments, case_status_changes,
  investigation_notes), `GET/POST /api/v1/cases`, `GET /cases/{id}`, `GET /cases/assignees`,
  `POST /cases/{id}/assignments|status-changes|notes`. No gateway change was needed.
- State machine as in docs/architecture.md (`CaseTransition`); illegal moves 409, stale version 409, reasons and
  rationale enforced by the service. The case response lists what the user may do next, and the portal draws its
  buttons from that.
- Access: analysts see their own, unassigned and self-opened cases (others are 404); senior investigators and managers
  see all. The person who owns or submitted a case can't close it. Refused attempts are audited as DENIED.
- Audit events are sent after the database commit, with the same Kafka publisher pattern as identity-service.
- Alert Details opens a case through `/cases?fromAlert=<alertId>&customerId=<id>&priority=<level>`; look up with
  `GET /api/v1/cases?alertId=<alertId>`.
- Tests: 12 backend (H2), 7 frontend. With `phase3-monitoring` merged in, the whole chain was checked in a browser on
  2026-12-22: demo transactions, alert, Open case, assign, investigate, note, approve, close, Audit Trail. That ran
  against MySQL 8.0, Kafka, Eureka and the real services as plain processes, not in Docker Compose.

### Known limits
- Assignees are a fixed list in application.yml (identity-service's user list is admin-only).
- The alert id is not checked against alert-service, and the alert's own status does not change.
- Audit delivery is best effort: if Kafka is down, the change is saved but its audit event is only logged. Phase 6 adds
  an outbox. The audit record doesn't name the assignee; case_assignments does.

### Next
- Evidence, Findings, and Escalation & review screens; due dates; publish `CaseStatusChanged.v1`.
## Customer risk profiles (parallel thread, branch `phase3-customer-risk`)

Worktree on the Mac: `/Users/sudipta/Code/2026/AML/wt-customer-risk`, based on `local-dev` abb9d00. Kept to
customer-risk-service, the Risk Profiles screen and that service's block in `docker-compose.yml`. The gateway route
already existed. Not merged into `local-dev`; never pushed. Deliberately small: a read-only view that works end to end.

### Done
- customer-risk-service: Flyway V1 (`customer_profiles`, `risk_assessments`, `risk_factors`); `RISK-MODEL-1.0`, a
  weighted score over the seven §5 factors with documented ratings, reason codes and a default for missing data;
  the case study's four bands (Low, Medium, High, Very high); append-only assessment history.
- `GET /api/v1/customers` (search, band, type, due diligence, review status; paging; sort) and
  `GET /api/v1/customers/{id}/risk-profile`, for analyst, fraud, investigator and MLRO roles only.
- 60 fictional customers seeded on first start (`fdaml.demo.seed-customers`), CUS-10001 to CUS-10060, the same IDs the
  transaction generator uses. Scores are computed by the model, not typed in.
- Risk Profiles screen: list with filters, and a detail view with factors and history.
- Tests: customer-risk-service 21, frontend 29. Also checked in a browser against the real jars (Eureka, identity,
  gateway, customer-risk) on MySQL 8.0. Not run in Docker.

### Not built (on purpose)
- Starting reviews, recording new assessments, automatic reassessment, audit events for profile views.
- Ratings come from seeded facts, not from the transactions in transaction-service.
- `SecurityConfig` is copied from transaction-service; move it to common-lib with the others.

### Next
- Sudipta: run it (RUNNING.md, "Customer risk profiles"), then merge into `local-dev`. Expect small conflicts with
  `phase2-transactions` in RUNNING.md and PROGRESS.md only; keep both sections.
