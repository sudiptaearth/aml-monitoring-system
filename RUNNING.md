# Running FD-AML on macOS, Windows or Linux

How to set up, start and troubleshoot the system.

## One-time setup

1. **Docker Desktop** (required): https://www.docker.com/products/docker-desktop/ — start it. The stack needs
   about 1.5 GB of memory in 6 containers, so Docker Desktop's usual 4 GB (Settings > Resources) is enough.
2. **Java 21** (recommended, for faster builds and for running tests). Without it, `./run.sh` builds inside a Maven
   container instead.
3. **Node 22** (only for the frontend dev server and frontend tests).

| | macOS | Windows (PowerShell) | Ubuntu, also under WSL2 |
|---|---|---|---|
| Java 21 | `brew install --cask temurin@21` | `winget install EclipseAdoptium.Temurin.21.JDK` | `sudo apt install openjdk-21-jdk` |
| Node 22 | `brew install node@22` | Installer from https://nodejs.org | Follow https://nodejs.org/en/download |

Maven itself is not needed: the repo ships the Maven wrapper (`./mvnw`, or `mvnw.cmd` on Windows).

### On Windows

Install Docker Desktop with its WSL2 engine (the default) and [Git for Windows](https://git-scm.com/download/win), which
includes Git Bash. Then choose one way and stay with it:

| Where | How to run the commands on this page |
|---|---|
| **PowerShell or Command Prompt** | Type `.\run.cmd` instead of `./run.sh`, for example `.\run.cmd status`. It runs `run.sh` with Git Bash. |
| **Git Bash** | As written: `./run.sh` |
| **Ubuntu under WSL2** | As written: `./run.sh`. First turn on Docker Desktop > Settings > Resources > WSL integration for your Ubuntu, and clone the repo inside Ubuntu (for example in `~/code`, not under `/mnt/c`), which is much faster. |

Settings in front of a command, such as `SEPARATE=1 ./run.sh`, work in Git Bash and Ubuntu. In PowerShell, set them first
and clear them afterwards:

```powershell
$env:SEPARATE = "1"
.\run.cmd
Remove-Item Env:SEPARATE
```

**Memory on Windows:** with the WSL2 engine, Docker Desktop has no memory slider and can use up to half of the computer's
memory. That is enough on a computer with 8 GB or more. To change it, put this in the file `.wslconfig` in your Windows
user folder, run `wsl --shutdown`, then start Docker Desktop again:

```ini
[wsl2]
memory=6GB
```

If you cloned the repo before it had a `.gitattributes` file, clone it again: older copies can have Windows line endings,
which stop `run.sh` from starting.

## Everyday commands

Run these from the repository folder. In PowerShell, type `.\run.cmd` instead of `./run.sh`.

| Command | What it does |
|---|---|
| `./run.sh` | Build the jars and start everything in Docker, then wait until all containers are healthy |
| `./run.sh demo-data` | Load about 5,000 made-up transactions into the running system |
| `./run.sh status` | Show each container and its health |
| `./run.sh diagnose` | Show any container that isn't healthy, with its last 40 log lines |
| `./run.sh logs identity-service` | Follow one service's logs |
| `./run.sh down` | Stop everything (the database is kept) |
| `./run.sh reset` | Stop everything and wipe the data (fresh seed data next start) |
| `./run.sh test` | Run backend tests (`mvnw verify`) and frontend tests |

After code changes, just run `./run.sh` again: it rebuilds and restarts only what changed.

### One container for the services, or one each

To save memory, the seven business services (identity, customer risk, transaction, monitoring, alert, case, audit) run
together in one container, `business-services`. Each still has its own code, port, database and entry in Eureka, and
`./run.sh logs alert-service` still shows only that service.

`SEPARATE=1 ./run.sh` runs one container per service instead, as a real environment would. It also starts the evidence
store and the empty compliance-reporting service, which no feature uses yet. That is 14 containers, about 3.5 GB; give
Docker 6 GB. Add `SEPARATE=1` to `status`, `logs` and `diagnose` too. You can switch either way: the data is kept.

| Memory after loading 5,000 transactions | Before | Now |
|---|---|---|
| Business services | 2,447 MB | 480 MB |
| MySQL | 499 MB | 205 MB |
| Kafka | 465 MB | 219 MB |
| Gateway and Eureka | 417 MB | 394 MB |
| **Total** (without nginx) | **3.8 GB** | **1.3 GB** |

Measured with the same programs and settings outside Docker, so expect somewhat different numbers in `docker stats`.

## Start it

```sh
./run.sh reset         # optional: wipes old demo data so the numbers in the walkthrough match
./run.sh
./run.sh demo-data     # about 5,000 made-up transactions, under a minute
```

Wait until `./run.sh` says **"FD-AML is running"** before you start the generator. The first start can take 10 minutes on
a laptop. `./run.sh status` shows the containers at any time: all 6 must say `healthy`. If you start the generator too
early, it says that the services are not ready and waits up to 5 minutes for them.

Use this folder only. The older `wt-transactions`, `wt-monitoring`, `wt-cases` and `wt-customer-risk` folders are
all merged into it. They share its containers, so running `./run.sh` in one of them would replace this version.

The generator ends with `created 5000`, `quarantined 50` (the 50 are broken on purpose). Give the alerts another
minute, then open **http://localhost:3000**. Every user's password is `Demo@2026!`.

`demo-data` uses Python 3.9 or newer if you have it, and otherwise runs the generator in Docker. Options go straight to
the generator, for example `./run.sh demo-data --help`.

## The walkthrough

Once the demo data is loaded, follow [the click-through guide](docs/walkthrough/guide.md): analyst, manager,
administrator, auditor. The [walkthrough folder](docs/walkthrough/README.md) also has a video and a flowchart.

## What is not built yet

These are left out of the menu, and their pages say "Not built yet" if you type the address:

- Compliance reports, analytics charts, notifications and system settings.
- Uploading documents as evidence. The Evidence tab shows alerts and transactions only.
- Testing a rule on past data before it goes live, and creating new rule types.
- Changing a customer's risk rating. Ratings are seeded and shown read-only.

Known limits:

- People you can assign to come from a fixed list in each service's settings, so a role change in Users & Roles doesn't
  change it.
- A case's effect on its alert travels through Kafka. If Kafka is down at that moment, the case is saved but the alert
  doesn't follow, and the audit record is only written to the service's log.
- An alert number typed by hand into **New case** isn't checked against the alerts.

## Troubleshooting

- **No alerts, or transactions stay "Monitoring pending"**: wait a minute after loading, then look at
  `./run.sh logs monitoring-service` and `./run.sh logs alert-service`.

- **`./run.sh` sits on "Container fd-aml-mysql-1 Starting" and the services stay "Created"** — MySQL isn't
  coming up, so everything that needs a database waits. Press Ctrl+C, then:

  ```sh
  ./run.sh reset        # stops everything and deletes the old database volume
  ./run.sh              # builds and starts again with a fresh database
  ```

  `./run.sh` now starts MySQL on its own first and waits up to 4 minutes for it. If MySQL is not healthy after
  90 seconds it prints a block headed "MySQL is not healthy yet" (container state, restart count, health-check
  results, Docker memory, the last 80 MySQL log lines) and saves it to `run-diagnose.txt` in this folder. Look
  there first for the cause. `./run.sh diagnose` prints the same at any time.

  What the compose file already does about it: MySQL runs from a small image with the schema script baked in
  (no folder shared from your computer), it no longer publishes port 3306 on your computer (the services reach it inside
  Docker; for a SQL client use `docker compose -f docker-compose.yml -f docker-compose.mysql-port.yml up -d mysql`),
  it has a normal open-files limit, and it gets 2 minutes for its first start. If Docker itself seems stuck
  (even `docker ps` hangs), quit Docker Desktop from the menu bar (on Windows, the system tray), start it again, then run the two commands above.

- **`./run.sh diagnose` says `format value ... could not be parsed`** — fixed: `run.sh` no longer uses
  `docker compose ps --format`, which some Compose versions reject. Sync and run it again.

- **`error getting credentials - err: docker-credential-desktop resolves to executable in current directory`** —
  seen on macOS. Docker can't find its credential helper by an absolute path. `./run.sh` now works around it for the run (it puts
  Docker Desktop's `bin` folder first on PATH and, if needed, uses a temporary Docker config). To fix it for good,
  add this line to `~/.zshrc`, then open a new terminal:

  ```sh
  export PATH="/Applications/Docker.app/Contents/Resources/bin:$PATH"
  ```

  Also remove `.` from your PATH if you added it (check with `echo $PATH`).

- **Maven build fails with "Could not transfer artifact", "Remote host terminated the handshake" or "Connection
  reset"** — a network hiccup reaching Maven Central. `./run.sh` already retries 3 times and keeps whatever it
  downloaded in `~/.m2`, so just run it again. If it keeps failing: turn off VPN / proxy / iCloud Private Relay or
  switch network, or use Google's Maven Central mirror:

  ```sh
  MAVEN_MIRROR_URL=https://maven-central.storage-download.googleapis.com/maven2 ./run.sh
  ```

- **`unknown shorthand flag: 'd' in -d`, or "Invalid Plugins ... compose ... no such file or directory"** — on
  macOS, Docker Desktop's plugin links in `~/.docker/cli-plugins` are broken (usually after Docker Desktop was moved or reinstalled).
  Re-link them, then run `./run.sh` again:

  ```sh
  mkdir -p ~/.docker/cli-plugins
  for p in /Applications/Docker.app/Contents/Resources/cli-plugins/docker-*; do ln -sfn "$p" ~/.docker/cli-plugins/; done
  docker compose version
  ```

  If `/Applications/Docker.app` isn't there, reinstall Docker Desktop and start it once.

- **Windows: `$'\r': command not found`, `invalid option name: pipefail`, or `/usr/bin/env: 'bash\r'`** — the files have
  Windows line endings. Clone the repo again.
- **Windows: `.\run.cmd` says that Git for Windows was not found** — install it from https://git-scm.com/download/win, then
  open a new PowerShell window.
- **WSL2: `docker` is not found or "not running"** — turn on Docker Desktop > Settings > Resources > WSL integration for
  your Ubuntu, then open a new Ubuntu window.
- **Windows: a port gives "An attempt was made to access a socket in a way forbidden"** — Windows has reserved it. Restart
  the computer, or choose other ports as described below.
- `Docker is installed but not running` — open Docker Desktop and wait for it to say "Running".
- **A container stays unhealthy, or `run.sh` says Docker is slow to answer**: this is often too little memory. Check that
  Docker Desktop > Settings > Resources > Memory is at least 3 GB (6 GB with `SEPARATE=1`) and restart Docker Desktop.
  `./run.sh diagnose` shows what is not healthy and why; `./run.sh logs <service>` shows one service's log.
- Port already in use (3000, 8080, 8761, 9094) — stop the other program, or set `FRONTEND_PORT` /
  `GATEWAY_PORT` in a `.env` file (copy `.env.example`).
