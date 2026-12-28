# Running FD-AML on macOS, Windows or Linux

How to set up, start and troubleshoot the system. There are two ways to run it:

- **With Docker**: the rest of this page.
- **[Without Docker](#run-without-docker-windows)**: the same MySQL, Kafka, Eureka and services, started directly. Made for
  Windows; also works on macOS and Linux.

## One-time setup

1. **Docker Desktop** (required): https://www.docker.com/products/docker-desktop/ — start it. The stack needs
   roughly 1.5 GB of memory in 7 containers, so Docker Desktop's usual 4 GB (Settings > Resources) is enough.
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

To save memory, the eight business services (identity, customer risk, transaction, monitoring, alert, case, reporting,
audit) run together in one container, `business-services`. Each has its own code, port and entry in Eureka, and
`./run.sh logs alert-service` still shows only that service.

`SEPARATE=1 ./run.sh` runs one container per service instead, as a real environment would. That is 14
containers, about 3.5 GB; give Docker 6 GB. Add `SEPARATE=1` to `status`, `logs` and `diagnose` too. You can switch either way: the data is kept.

| Memory after loading 5,000 transactions | Before | Now |
|---|---|---|
| Business services | 2,447 MB | 536 MB |
| MySQL | 499 MB | 236 MB |
| Kafka | 465 MB | 204 MB |
| Gateway and Eureka | 417 MB | 439 MB |
| **Total** (without nginx) | **3.8 GB** | **1.4 GB** |

"Now" was measured on 28 December 2026 with all eight services, running without Docker, so expect somewhat different numbers
in `docker stats`. The evidence store (`object-storage`), which only the Docker setup starts, is not included.

## Start it

```sh
./run.sh reset         # optional: wipes old demo data so the numbers in the walkthrough match
./run.sh
./run.sh demo-data     # about 5,000 made-up transactions, under a minute
```

Wait until `./run.sh` says **"FD-AML is running"** before you start the generator. The first start can take 10 minutes on
a laptop. `./run.sh status` shows the containers at any time: all 7 must say `healthy`. If you start the generator too
early, it says that the services are not ready and waits up to 5 minutes for them.

Use this folder only. The older `wt-transactions`, `wt-monitoring`, `wt-cases` and `wt-customer-risk` folders are
all merged into it. They share its containers, so running `./run.sh` in one of them would replace this version.

The generator ends with `created 5000`, `quarantined 50` (the 50 are broken on purpose). Give the alerts another
minute, then open **http://localhost:3000** and sign in as one of the [demo users](#demo-users).

`demo-data` uses Python 3.9 or newer if you have it, and otherwise runs the generator in Docker. Options go straight to
the generator, for example `./run.sh demo-data --help`.

## Demo users

Both ways of running create these users. The password is the same for all of them: **`Demo@2026!`**

| Username | Password | Name | Role |
|---|---|---|---|
| `analyst` | `Demo@2026!` | Arjun Analyst | AML Analyst |
| `investigator` | `Demo@2026!` | Ira Investigator | Senior Investigator |
| `mlro` | `Demo@2026!` | Meera Manager | Compliance Manager / MLRO |
| `admin` | `Demo@2026!` | Asha Admin | Compliance Administrator |
| `fraud` | `Demo@2026!` | Farhan Fraud | Fraud Analyst |
| `auditor` | `Demo@2026!` | Anil Auditor | Auditor |
| `viewer` | `Demo@2026!` | Vani Viewer | Read-only Management |

Five wrong passwords lock an account; `admin` can unlock it in Users & Roles. These are made-up people for local use only:
a real environment must not turn on `fdaml.demo.seed-users`.

## Run without Docker (Windows)

`run-local.cmd` starts the same parts as the Docker setup directly on Windows: MySQL 8, Kafka, Eureka, the eight services,
the gateway and the portal. Together they use about 1.4 GB of memory. You don't need Docker, WSL or administrator rights.

### What it needs

It looks for these programs first and uses the ones it finds. It downloads only what is missing, into the folder
`.run-local` in this repository, and installs nothing in Windows.

| Program | Also looks here | If it is missing or too old |
|---|---|---|
| Java 21 or newer, the full JDK | `JAVA_HOME` | Downloads Eclipse Temurin 21 |
| Node 20.19 or newer | | Downloads Node 22 |
| Maven 3.6.3 or newer | `MAVEN_HOME`, and inside IntelliJ IDEA | The Maven wrapper in this repository downloads it |
| MySQL 8 or 9, not MariaDB | `MYSQL_HOME`, and the MySQL service in Windows | Downloads MySQL 8.4 |
| Kafka 4 | `KAFKA_HOME` | Maven fetches Kafka 4.1.1, as it does the other libraries |
| Python 3.9 or newer, for `demo-data` only | | Downloads Python 3.13 |

**You don't have to change the PATH.** It looks there and in `Program Files`. For Maven, MySQL and Kafka it also looks in
`C:\`, `D:\`, `E:\`, `C:\tools`, your user folder with its Downloads, Documents and Desktop, and next to this repository.
If a program is somewhere else, set its variable to the program's main folder. In PowerShell:
`$env:MAVEN_HOME = "D:\programs\maven"`. In Git Bash: `export MAVEN_HOME='D:\programs\maven'`.

#### On a company computer where downloads are blocked

Install these from the company's software portal. With all of them present, the script downloads no programs. Kafka does
not have to be in the portal: Kafka is a set of Java libraries, and Maven fetches them (43 MB).

| Program | What to pick |
|---|---|
| Java 21 | The full JDK, not a JRE |
| Maven 3.9 or newer | The zip file is fine, unpacked in one of the places above |
| Node 22 or newer | The normal installer, which includes npm |
| MySQL Server 8 or 9 | The server, not only Workbench. No database has to be set up |
| Python 3.9 or newer | For `demo-data` only; add it to the PATH |

The first start also downloads libraries with Maven and npm. If the public sites are blocked, ask IT for:

1. The address of the company's **Maven repository** (often Artifactory or Nexus) that includes Maven Central, and whether
   it needs a sign-in. For Kafka it must offer `org.apache.kafka:kafka_2.13:4.1.1`.
2. The address of the company's **npm registry** that includes the packages of registry.npmjs.org.

Then set them once. For npm: `npm config set registry <address>`. For Maven, put this in the file `.m2\settings.xml` in your
user folder. If that file already exists, the computer may be set up already, so try without changing it first.

```xml
<settings>
  <mirrors><mirror>
    <id>company</id><mirrorOf>*</mirrorOf><url>ADDRESS</url>
  </mirror></mirrors>
  <!-- Only if the repository needs a sign-in. -->
  <servers><server>
    <id>company</id><username>USER</username><password>ACCESS TOKEN</password>
  </server></servers>
</settings>
```

If Maven then says `PKIX path building failed`, let it use the certificates Windows trusts, in PowerShell:
`$env:MAVEN_OPTS = "-Djavax.net.ssl.trustStore=NONE -Djavax.net.ssl.trustStoreType=Windows-ROOT"`

If you already have MySQL or Kafka, only the installed program is used. It runs as a **separate copy with its own data and
port** (MySQL 3307, Kafka 9094), so your own server can keep running and your databases and topics are not touched.

To see what it finds, without downloading any of them except Java, run `./run-local.sh check` in Git Bash or
`.\run-local.cmd check` in PowerShell.

### Start it

In the repository folder, in **Git Bash**:

```sh
./run-local.sh
./run-local.sh demo-data
```

In **PowerShell** or the **Command Prompt**:

```powershell
.\run-local.cmd
.\run-local.cmd demo-data
```

1. The first command says which programs it found and what it downloads, builds the system and starts each part in turn.
   Allow 10 to 20 minutes the first time, depending on the downloads. Later starts take a minute or two. It ends with
   **"FD-AML is running"**.
2. The second command ends with `created 5000` and `quarantined 50` (those 50 are broken on purpose). Give the alerts another
   minute.
3. Open **http://localhost:3000** and sign in as one of the [demo users](#demo-users). As `analyst`, Overview shows 229 open
   alerts.
4. Follow [the click-through guide](docs/walkthrough/guide.md).

The system keeps running in the background when you close the window. It does not start again by itself after you restart
the computer.

| Command | What it does |
|---|---|
| `.\run-local.cmd check` | Show which programs were found and what would be downloaded |
| `.\run-local.cmd` | Start everything. Builds first if a source file changed |
| `.\run-local.cmd demo-data` | Load the made-up transactions. Running it again adds nothing |
| `.\run-local.cmd status` | Show whether each part answers |
| `.\run-local.cmd logs services` | Show the end of a log: `mysql`, `kafka`, `discovery`, `services` or `gateway` |
| `.\run-local.cmd stop` | Stop everything it started (your data is kept) |
| `.\run-local.cmd reset` | Stop everything and delete this system's own data. Downloads are kept |
| `.\run-local.cmd build` | Build again, even if nothing changed |

In **Git Bash**, type `./run-local.sh` instead of `.\run-local.cmd`, for example `./run-local.sh status`: Git Bash does not
understand `.\`. On macOS and Linux use `./run-local.sh` too, and install Java, Node, MySQL and Python yourself.

### Use a server you run yourself

Set these before you start. In PowerShell:

```powershell
$env:MYSQL_ADDRESS = "127.0.0.1:3306"
$env:KAFKA_BOOTSTRAP_SERVERS = "127.0.0.1:9092"
```

- **MySQL**: first run `infra/mysql/init/01-schemas.sql` on it as an administrator. It adds eight databases and eight
  accounts, and leaves others alone.
- **Kafka**: the script adds the six `fdaml.` topics if they are missing, and changes nothing else.

The script never starts or stops these servers, and `reset` does not delete their data.

### What is different from Docker

- The gateway serves the portal, instead of nginx.
- Kafka never cleans up old messages, because Kafka on Windows can stop when it deletes files that are in use. The demo data
  is small, and `reset` deletes it all.
- The two setups keep separate data. They share the ports 3000, 8080, 8761 and 9094, so stop one before you start the other.
- Other computers can't connect to it.

### If something goes wrong

- **"Another program already uses port ..."**: stop the Docker version with `.\run.cmd down`, or find the program:
  `netstat -ano | findstr :8080` ends with its process ID, which Task Manager > Details lists. The ports are 3000, 3307, 8080
  to 8086, 8088, 8761, 9094 and 9095.
- **"MySQL could not create its data folder"**: MySQL needs the Microsoft Visual C++ runtime, which most computers have. Install
  it with `winget install Microsoft.VCRedist.2015+.x64` and try again.
- **`CRYPT_E_NO_REVOCATION_CHECK`, or `PKIX path building failed`**: company networks cause these. The script works around both:
  if Windows can't ask whether a certificate was withdrawn, it goes on without that answer, and it lets Maven and Node use the
  certificates Windows trusts. If you still see one of them, get the newest version of this repository.
- **A download fails**: run the same command again. If a company network blocks it, install the program yourself, for example
  `winget install EclipseAdoptium.Temurin.21.JDK`, `winget install OpenJS.NodeJS.LTS` or
  `winget install Python.Python.3.13`, and open a new window.
- **"... stopped while starting"**: the lines above the message say why. The whole logs are in `.run-local\logs`.
- **A start fails after you installed another MySQL or Kafka version, or updated the code**: `.\run-local.cmd reset`, then
  start again.

## The walkthrough

Once the demo data is loaded, follow [the click-through guide](docs/walkthrough/guide.md): analyst, manager, investigator,
administrator, auditor. The [walkthrough folder](docs/walkthrough/README.md) also has a video and a flowchart.

## What is not built yet

The reporting workflow and CSV/PDF exports are implemented, but submission is simulated.
The analytics page shows an operational snapshot, 30-day alert and case trends, and case ageing; false-positive
rates are not implemented. Case tasks and in-app due reminders are available; email or push reminders and system
settings are not implemented.

- Uploaded evidence files and versions require explicitly configured storage. A private local-directory option is
  available for synthetic development data only; the case-study design requires object storage. The separate legacy
  evidence-metadata records remain unverified. Malware scanning is not implemented.
- Risk reviews and assessments can be recorded, but review completion and linking reviews to assessments are not yet
  implemented. Risk-based transaction screening is available but disabled by default and uses a fixed High/Very High
  policy; it is not configurable through the rule-approval workflow.
- Rule simulation is available, but version comparisons and false-positive estimates are not implemented.

Configure the optional evidence and risk features as described in [the deployment guide](docs/deployment.md). They
are not enabled automatically when the project starts.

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
