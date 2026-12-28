# FD-AML deployment guide

For day-to-day local use see [RUNNING.md](../RUNNING.md). This page covers what runs where and what changes for a
real environment.

## Local stack (Docker Compose)
| Container | Port (host) | Notes |
|---|---|---|
| frontend (nginx) | 3000 | Serves the React build, proxies `/api` to the gateway |
| api-gateway | 8080 | Spring Cloud Gateway |
| discovery-server | 8761 | Eureka |
| business-services | internal 8081-8088 | The eight services in one JVM (`local-services/`), local use only. Reached only through the gateway |
| mysql | 3306 (inside Docker only) | One schema and one account per service (`infra/mysql/init`) |
| kafka | 9094 (host), 9092 (internal) | KRaft single node; `kafka-init` creates topics |
| object-storage | 8333 | SeaweedFS S3 API for evidence files; `object-storage-init` creates the bucket. Unused until configured, see below |

`SEPARATE=1 ./run.sh` replaces `business-services` with one container per service (8081-8088), as a real environment
runs them. Both Compose modes are configured to start `object-storage` (SeaweedFS S3 API, port 8333) and initialize
the evidence bucket. Actual storage access remains disabled until configured as described below. Docker and real
SeaweedFS startup and interoperability still need verification in the target environment.

Build: `./mvnw -DskipTests package` produces `*/target/app.jar`; `infra/docker/service.Dockerfile` packages any module
(`MODULE` build arg) on a non-root JRE 21 image. The frontend image builds with Node 22 and serves with nginx.

Without Docker, `run-local.cmd` or `run-local.sh` starts MySQL (3307), Kafka (9094), Eureka, the services in one JVM and the
gateway directly on the computer. The gateway then also serves the portal on port 3000. Local use only.

## Optional evidence and risk features

Both features are disabled by default. For Docker-free local development with synthetic evidence, set
`FDAML_EVIDENCE_STORAGE_ENABLED=true` and `FDAML_EVIDENCE_STORAGE_TYPE=local` in the environment used to start the
services. Local files are private to the service user but are not an object store or suitable for real evidence.
See the [case evidence API](case-evidence-and-decisions-api.md) for directory permissions and limitations.

To enable S3 evidence storage in Compose, copy `.env.example` to `.env`,
set `FDAML_EVIDENCE_STORAGE_ENABLED=true`, and supply `FDAML_EVIDENCE_STORAGE_ACCESS_KEY` and
`FDAML_EVIDENCE_STORAGE_SECRET_KEY` for the scoped identity in `infra/seaweedfs/s3.json`. Compose defaults the
bucket to `fdaml-evidence` and the endpoint to the object-storage container. Never commit `.env`. For Docker-free
use, run and initialize SeaweedFS separately, provide the same settings as environment variables before starting the
launcher, and set the endpoint to the address reachable from the host, such as `http://127.0.0.1:8333`.

To enable risk screening, set `FDAML_MONITORING_RISK_ENABLED=true` and provide a dedicated high-entropy
`FDAML_MONITORING_RISK_KEY` of at least 32 characters. In the shared-JVM mode both services receive that key and
monitoring defaults to the local customer-risk service. In separate-service mode, configure
`FDAML_MONITORING_RISK_URL` to an HTTPS endpoint reachable by monitoring, backed by customer-risk; direct HTTP
between containers is rejected. The supplied separate-service Compose configuration does not provision this HTTPS
endpoint. Missing profiles or an unavailable risk endpoint block and retry their Kafka partition; review the
[technical overview](technical-overview.md) before enabling it.

The Compose object-store connection is HTTP for local development. Use TLS, private buckets, restricted networking
and managed secrets in real environments. After changing environment settings, restart the affected services.
See [case evidence API](case-evidence-and-decisions-api.md) for upload and download requests and limitations.

## Secrets
Compose uses development passwords (`.env.example`, `infra/mysql/init`, `infra/seaweedfs/s3.json`). They are for local
training only. A real environment injects database, S3 and JWT signing secrets from a secret manager and never commits them.

## Production considerations (§19, §22)
- Network isolation: only the gateway and frontend are exposed.
- Scale services independently; run Kafka with at least three brokers.
- Managed MySQL with backups and point-in-time recovery; WORM storage for audit and evidence.
- HTTPS everywhere, rate limits at the edge, centralised logs/metrics/traces with redaction.
- Jenkins pipeline (Phase 6): static analysis, dependency scan, image build/tag/push to a private registry, deploy to
  test, smoke tests, promotion.
