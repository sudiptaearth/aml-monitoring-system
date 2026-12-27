# Case evidence and decisions

Use the gateway at `http://localhost:8080/api/v1`. Send a Bearer access token and use **Body > raw > JSON**.
First call `GET /cases/{caseId}` and use the returned `summary.version` in each request. The examples below use
synthetic data; replace the case ID and version.

## Attach evidence metadata

**POST** `/cases/CASE-2026-00001/evidence`

```json
{
  "fileName": "statement.pdf",
  "externalReference": "EVIDENCE-123",
  "declaredSha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "version": 1
}
```

Returns `200 OK` with the updated case and `evidence` list. The assigned case owner, a senior investigator or
manager may add metadata to a case they can access, except while it is awaiting approval or closed. The external
reference is an opaque identifier, not a URL; it accepts letters, digits, `.`, `_`, `:` and `-`.

**Metadata only:** This does not upload, retrieve or verify a file, external reference or checksum. The provided
checksum is labelled `UNVERIFIED` in the response. Private object storage, file versions and evidence access logs
are not used by this endpoint. Metadata records are separate from uploaded evidence files.

## Upload and download evidence files

These endpoints require configured evidence storage. Storage is disabled by default.
Use a Bearer access token with the same case access permissions as above. In Postman select **Body > form-data**,
add a `file` field of type **File**, and do not manually set the multipart Content-Type boundary.

- **POST** `/cases/CASE-2026-00001/evidence-files?caseVersion=1` creates an evidence item and its first version.
- **POST** `/cases/CASE-2026-00001/evidence-files/1/versions?caseVersion=2` adds a version to item `1`.
- **GET** `/cases/CASE-2026-00001/evidence-files` lists the items and their versions.
- **GET** `/cases/CASE-2026-00001/evidence-files/1/versions/1` downloads that version. Send
  `Accept: application/octet-stream, application/json`.

Uploads require the current `summary.version` from `GET /cases/{caseId}`. Fetch the case again after every upload.
Each file must be nonempty and no larger than 10 MiB. The server calculates SHA-256 on upload and verifies the
stored bytes before download. Versions are retained, case access is checked on every operation, and access records
are stored in the case database. Downloads are attachments rather than inline content. No malware scanning is
implemented; do not treat uploaded files as safe to open.

For the case-study object-storage design, provision a **private** bucket and credentials, set
`FDAML_EVIDENCE_STORAGE_ENABLED=true`,
`FDAML_EVIDENCE_STORAGE_ENDPOINT`, `FDAML_EVIDENCE_STORAGE_BUCKET`, `FDAML_EVIDENCE_STORAGE_ACCESS_KEY` and
`FDAML_EVIDENCE_STORAGE_SECRET_KEY` for the case service, then restart it. Use TLS and secret management outside
local development. A disabled or unavailable store returns `503`. The service attempts to remove uploaded objects
after a database rollback; ambiguous failures or failed cleanup can leave orphan objects, so operators need storage
reconciliation and backups. SeaweedFS integration requires separate verification in the deployment environment.

For **local development with synthetic files only**, set `FDAML_EVIDENCE_STORAGE_ENABLED=true` and
`FDAML_EVIDENCE_STORAGE_TYPE=local` before starting the case service. No S3 service or credentials are needed.
Files are stored in the service user's `.fdaml-dev-evidence` directory by default. To choose another location, set
`FDAML_EVIDENCE_STORAGE_LOCAL_PATH` to an absolute path whose parent directory already exists. The storage directory
must be private and owned by the service user; startup fails if its permissions cannot be verified. Do not place it
in a repository, synchronized folder, or web-served directory.

Local files are not encrypted by the application, replicated, scanned for malware, or protected against a host
administrator. They do not meet the case-study object-storage design and must not be used for real evidence.
Back up the files and case database together; switching storage types does not move existing evidence.

## Record an authorized decision

**POST** `/cases/CASE-2026-00001/decisions`

```json
{
  "decision": "NO_FILING",
  "rationale": "The investigation found no evidence requiring a report.",
  "version": 2
}
```

Returns `200 OK` with the updated case and `decisions` list. A compliance manager may record one decision per
approval submission, only while the case is `PENDING_APPROVAL`. The manager must not be the case owner or the
person who submitted it for approval. Permitted decisions are `NO_FILING`, `CONTINUE_MONITORING`, and
`REPORT_REVIEW_NEEDED`. A nonblank rationale of at least 20 characters is required.

Recording a decision **does not close the case, file a report or submit anything externally**. Closing remains a
separate status change and is not made dependent on this new endpoint. If a case is returned and submitted again,
an independent manager can record a new decision for the new submission; earlier decisions remain in the history.

Invalid input returns `400`; unauthorized actions `403`; missing or inaccessible cases `404`; stale versions,
invalid decision state or a duplicate decision for a submission `409`. Successful changes and denied attempts use
the case audit mechanism, without copying file details, checksums or rationale into audit events. Delivery uses the
existing best-effort audit publisher.

## Assignment notifications

Assigning a case creates a notification for its assignee. Use an AML analyst, senior investigator or compliance
manager token:

- `GET /notifications?page=0&size=20` lists only the signed-in user's notifications.
- `POST /notifications/{id}/read` marks that user's notification read; no request body is needed.

The response includes the notification ID, case ID, creation time and optional read time. Other users' notification
IDs return `404`. Other notification types are not implemented.

## Tasks and due reminders

Open tasks belong to the case's current owner. Assign the case first. The owner or a reviewer can add and complete
tasks while the case is not awaiting approval or closed. Both operations return the updated case; use its current
`summary.version` for the next change.

**POST** `/cases/CASE-2026-00001/tasks`

```json
{"title":"Review supporting documents","dueAt":"2027-01-01T10:00:00Z","version":2}
```

**POST** `/cases/CASE-2026-00001/tasks/1/complete`

```json
{"version":3}
```

`GET /tasks/reminders?page=0&size=20` lists open tasks whose deadlines have passed for the authenticated case owner.
Reminders are calculated when requested; they are not emails or push notifications. Reassignment immediately moves
the reminders to the new case owner, and closed cases and completed tasks do not appear.
