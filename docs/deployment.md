# FD-AML deployment guide

For day-to-day local use see [RUNNING.md](../RUNNING.md). This page covers what runs where and what changes for a
real environment.

## Local stack (Docker Compose)
| Container | Port (host) | Notes |
|---|---|---|
| frontend (nginx) | 3000 | Serves the React build, proxies `/api` to the gateway |
| api-gateway | 8080 | Spring Cloud Gateway |
| discovery-server | 8761 | Eureka |
| business-services | internal 8081-8086, 8088 | The seven services in one JVM (`local-services/`), local use only. Reached only through the gateway |
| mysql | 3306 (inside Docker only) | One schema and one account per service (`infra/mysql/init`) |
| kafka | 9094 (host), 9092 (internal) | KRaft single node; `kafka-init` creates topics |

`SEPARATE=1 ./run.sh` replaces `business-services` with one container per service (8081-8088), as a real environment
runs them, and adds `object-storage` (SeaweedFS S3 API, port 8333, with `object-storage-init` creating the evidence bucket).

Build: `./mvnw -DskipTests package` produces `*/target/app.jar`; `infra/docker/service.Dockerfile` packages any module
(`MODULE` build arg) on a non-root JRE 21 image. The frontend image builds with Node 22 and serves with nginx.

Without Docker, `run-local.cmd` or `run-local.sh` starts MySQL (3307), Kafka (9094), Eureka, the services in one JVM and the
gateway directly on the computer. The gateway then also serves the portal on port 3000. Local use only.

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
