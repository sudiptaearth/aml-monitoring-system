# Compliance reporting API

The reporting workflow requires the reporting database. Use synthetic data only. Submission and acknowledgement are
simulated; this service does not send anything to a regulator.

All paths below are relative to the gateway (`http://localhost:8080/api/v1`). Include
`Authorization: Bearer <access-token>` and `Content-Type: application/json`.
Create and amend also require a unique `Idempotency-Key` header (1–80 visible characters). Reuse the same key
and identical request to retry an uncertain response; a different request with the same key returns a conflict.

## Create and view

`POST /compliance-reports` (senior investigator or compliance manager):

```json
{
  "type": "INTERNAL_CASE_SUMMARY",
  "caseId": "CASE-2026-00001",
  "title": "Investigation summary",
  "narrative": "Summary of the reviewed investigation and its findings."
}
```

Types are `INTERNAL_CASE_SUMMARY`, `MONITORING`, `RISK_REVIEW`, `AGEING`, `RULE_PERFORMANCE`, `AUDIT`,
and `REGULATORY`. This implementation requires a case for internal case summaries and regulatory reports.
Any supplied case must be accessible to the caller and in `CLOSED_REVIEWED` state. The case service must be
available; the check cannot prevent a case being reopened immediately afterwards.

`GET /compliance-reports?page=0&size=20` lists reports, and `GET /compliance-reports/{reportId}` returns one
report with its history. Senior investigators and compliance managers can view drafts and completed reports.
Auditors and read-only management can view approved, submitted, acknowledged or amended reports.

`PUT /compliance-reports/{reportId}` edits the preparer's draft or returned report:

```json
{"version": 0, "title": "Updated title", "narrative": "Updated findings for the report."}
```

Every successful write returns the current report and `version`; supply that version in the next write.
On a conflict, reload the report. Editing a returned report changes it back to draft.

## Workflow

The preparer calls `POST /compliance-reports/{reportId}/validate`, then
`POST /compliance-reports/{reportId}/submit-review` with:

```json
{"version": 0}
```

Use the version returned by the immediately preceding response, not necessarily zero. Validation requires a
narrative of at least 20 characters. A different compliance manager can then call `POST
/compliance-reports/{reportId}/approve` with the current version, or `POST
/compliance-reports/{reportId}/return` with:

```json
{"version": 2, "reason": "Please add further supporting findings."}
```

For an approved report, a compliance manager records the simulated submission with `POST
/compliance-reports/{reportId}/submit` and later `POST /compliance-reports/{reportId}/acknowledge`, using the
current version and a reference:

```json
{"version": 3, "reference": "SIM-2026-001"}
```

For an acknowledged report, a senior investigator or compliance manager may call `POST
/compliance-reports/{reportId}/amend` with the current version and a new `Idempotency-Key`. This creates a new
draft linked to the prior report.

`GET /compliance-reports/{reportId}/export` downloads a CSV for an approved or later report. Only compliance managers
and auditors can export. CSV values that may be interpreted as spreadsheet formulas are prefixed with an apostrophe.
`GET /compliance-reports/{reportId}/export/pdf` downloads the same report as a PDF, with the same restrictions.
Clients should send `Accept: text/csv, application/json` for CSV or `Accept: application/pdf, application/json`
for PDF, so the requested file type is acceptable while JSON errors remain available.
Both exports emit a best-effort audit event; delivery is not guaranteed if audit fails. The PDF uses Noto Sans and
rejects text containing unsupported characters rather than silently dropping them; use CSV for such reports.

## Remaining work

Durable audit delivery is not implemented. Role access is currently
report-wide, not a separate case-team restriction on each report. Report history is persisted, but the wider audit
event uses best-effort delivery. Concurrent duplicate create requests may initially receive a conflict and should
be retried with the same key. More integration and concurrency testing is required before relying on this workflow.
