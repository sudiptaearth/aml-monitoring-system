# ADR 0004: SeaweedFS (S3 API) for private evidence storage

- Status: Accepted (2026-12-21). Supersedes the plan's MinIO choice.

## Context
§3 and §14 require private object storage with metadata and checksums for case evidence. The plan picked MinIO, but
MinIO community images are no longer pullable from Docker Hub (401 on pull, verified 2026-12-21).

## Decision
Run SeaweedFS 4.59 in Compose with its S3-compatible API on port 8333, no anonymous access, and credentials from
`infra/seaweedfs/s3.json`. Services use the AWS SDK S3 client, so a later switch to MinIO, AWS S3 or another
S3-compatible store is configuration only.

## Consequences
- Evidence metadata (storage key, SHA-256 checksum, classification, uploader) lives in MySQL; the bytes live in the bucket.
- Development credentials are in the repo for Compose only; real environments must inject secrets.
