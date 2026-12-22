# FD-AML: Fraud Detection & Anti-Money Laundering Monitoring System

A training build of the enterprise case study in `Fraud_Detection_AML_Monitoring_Case_Study.pdf`: Java 21,
Spring Boot 4.1.1 microservices, Spring Security, React 19, MySQL 8, Kafka, Docker and Jenkins.
**Synthetic data only.** An alert is an indication for review, not proof of wrongdoing.

## Walkthrough
See the main flow, from a transaction to a closed case:
- **[Video](docs/walkthrough/walkthrough.mp4)**: 3 minutes, with narration and captions
- **[Flowchart](docs/walkthrough/flow.md)**: the whole flow on one page
- **[Guide](docs/walkthrough/guide.md)**: the same steps to try yourself, role by role

## Quick start
```sh
./run.sh          # build and start everything in Docker (macOS, Linux, WSL2 or Git Bash)
```
On Windows, use `.\run.cmd` in PowerShell or the Command Prompt.

**No Docker?** Run `.\run-local.cmd` on Windows, or `./run-local.sh` elsewhere. It runs the same stack directly. See
[Run without Docker](RUNNING.md#run-without-docker-windows).

Then open http://localhost:3000. Prerequisites, commands and what to expect: **[RUNNING.md](RUNNING.md)**.

## Layout
| Path | What |
|---|---|
| `api-gateway/`, `discovery-server/` | Spring Cloud Gateway, Eureka |
| `identity-service/` … `audit-service/` | 8 business services (§3), one MySQL schema each |
| `local-services/` | Runs the business services in one JVM to save memory on a laptop |
| `tools/run-local/` | Runs the whole stack without Docker, for Windows |
| `common-lib/` | Error model, correlation-ID filter, versioned event schemas, Kafka topics |
| `frontend-react/` | React 19 + Vite compliance portal |
| `infra/` | Dockerfiles, MySQL init, object storage config |
| `docs/` | [Walkthrough](docs/walkthrough/README.md), requirements, architecture, wireframes, deployment guide, ADRs, [completeness tracker](docs/FD-AML_completeness_checklist.xlsx) |
| `Jenkinsfile`, `.github/workflows/` | CI |

## Development
- Backend tests: `./mvnw verify` (in PowerShell `.\mvnw.cmd verify`)
- Frontend: in `frontend-react/`, run `npm install`, then `npm run dev` (proxies `/api` to http://localhost:8080)
