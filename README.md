# FD-AML: Fraud Detection & Anti-Money Laundering Monitoring System

A training build of the enterprise case study in `Fraud_Detection_AML_Monitoring_Case_Study.pdf`: Java 21,
Spring Boot 4.1.1 microservices, Spring Security, React 19, MySQL 8, Kafka, Docker and Jenkins.
**Synthetic data only.** An alert is an indication for review, not proof of wrongdoing.

## Quick start
```sh
./run.sh          # build and start everything in Docker
```
Then open http://localhost:3000. Prerequisites, commands and what to expect: **[RUNNING.md](RUNNING.md)**.

## Layout
| Path | What |
|---|---|
| `api-gateway/`, `discovery-server/` | Spring Cloud Gateway, Eureka |
| `identity-service/` … `audit-service/` | 8 business services (§3), one MySQL schema each |
| `local-services/` | Runs the business services in one JVM to save memory on a laptop |
| `common-lib/` | Error model, correlation-ID filter, versioned event schemas, Kafka topics |
| `frontend-react/` | React 19 + Vite compliance portal |
| `infra/` | Dockerfiles, MySQL init, object storage config |
| `docs/` | Requirements, architecture, [flowchart of the main flow](docs/flow.md), wireframes, deployment guide, ADRs, [completeness tracker](docs/FD-AML_completeness_checklist.xlsx) |
| `Jenkinsfile`, `.github/workflows/` | CI |

## Development
- Backend tests: `./mvnw verify`
- Frontend: `cd frontend-react && npm install && npm run dev` (proxies `/api` to http://localhost:8080)
