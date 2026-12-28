# FD-AML: Fraud Detection & Anti-Money Laundering Monitoring System

A training build of the enterprise case study in `Fraud_Detection_AML_Monitoring_Case_Study.pdf`: Java 21,
Spring Boot 4.1.1 microservices, Spring Security, React 19, MySQL 8, Kafka, Docker and Jenkins.
**Synthetic data only.** An alert is an indication for review, not proof of wrongdoing.

## Walkthrough
See the main flow, from a transaction to a closed case and its report:
- **[Video](docs/walkthrough/walkthrough.mp4)**: 4½ minutes, with narration and captions
- **[Flowchart](docs/walkthrough/flow.md)**: the whole flow on one page
- **[Guide](docs/walkthrough/guide.md)**: the same steps to try yourself, role by role

For how it works inside, read the **[technical overview](docs/technical-overview.md)**: architecture, services, event flow,
data, security and approvals.

## Quick start
There are two ways to run the same system. [RUNNING.md](RUNNING.md) has the details and the help for problems.

### Without Docker
Made for Windows, and needs no administrator rights. Install these first:

| Program | Version | Notes |
|---|---|---|
| Java | 21 or newer | The full JDK, not a JRE |
| Maven | 3.9 or newer | The one inside IntelliJ IDEA also works |
| Node.js | 22 or newer | Includes npm |
| MySQL Server | 8 or 9 | Only the program is used: it runs a separate copy on port 3307, so your own databases stay untouched |
| Python | 3.9 or newer | Only for the demo data |

- **You don't need to install Kafka**: Maven fetches it with the other libraries.
- **You don't need to change the PATH** if the programs are in their usual folders. `check` shows what was found.
- On Windows, a missing program is downloaded into this folder. On macOS and Linux, install Java, Node, MySQL and Python
  yourself.
- The first start needs internet access for the Maven and npm libraries. If your company blocks the public sites, see
  [On a company computer](RUNNING.md#on-a-company-computer-where-downloads-are-blocked).

Run these in the repository folder:

| Step | Git Bash, macOS, Linux | PowerShell, Command Prompt |
|---|---|---|
| 1. See which programs are found | `./run-local.sh check` | `.\run-local.cmd check` |
| 2. Build and start | `./run-local.sh` | `.\run-local.cmd` |
| 3. Load the demo data | `./run-local.sh demo-data` | `.\run-local.cmd demo-data` |
| Stop, and keep the data | `./run-local.sh stop` | `.\run-local.cmd stop` |

### With Docker
Install [Docker Desktop](https://www.docker.com/products/docker-desktop/) and give it 4 GB of memory. On Windows, also
install [Git for Windows](https://git-scm.com/download/win). Java 21 is optional and makes the build faster.

| Step | Git Bash, macOS, Linux, WSL2 | PowerShell, Command Prompt |
|---|---|---|
| 1. Build and start | `./run.sh` | `.\run.cmd` |
| 2. Load the demo data | `./run.sh demo-data` | `.\run.cmd demo-data` |
| Stop, and keep the data | `./run.sh down` | `.\run.cmd down` |

### Sign in
Wait for **"FD-AML is running"**, then open http://localhost:3000. The users are `analyst`, `investigator`, `mlro`, `admin`,
`fraud`, `auditor` and `viewer`, all with the password `Demo@2026!`. See [who has which role](RUNNING.md#demo-users).

## Layout
| Path | What |
|---|---|
| `api-gateway/`, `discovery-server/` | Spring Cloud Gateway, Eureka |
| `identity-service/` … `audit-service/` | 8 business services (§3), one MySQL schema each |
| `local-services/` | Runs the business services in one JVM to save memory on a laptop |
| `tools/run-local/` | Runs the whole stack without Docker |
| `common-lib/` | Error model, correlation-ID filter, versioned event schemas, Kafka topics |
| `frontend-react/` | React 19 + Vite compliance portal |
| `infra/` | Dockerfiles, MySQL init, object storage config |
| `docs/` | [Walkthrough](docs/walkthrough/README.md), [technical overview](docs/technical-overview.md), requirements, architecture, wireframes, deployment guide, ADRs, [completeness tracker](docs/FD-AML_completeness_checklist.xlsx) |
| `Jenkinsfile`, `.github/workflows/` | CI |

## Development
- Backend tests: `./mvnw verify` (in PowerShell `.\mvnw.cmd verify`)
- Frontend: in `frontend-react/`, run `npm install`, then `npm run dev` (proxies `/api` to http://localhost:8080)
