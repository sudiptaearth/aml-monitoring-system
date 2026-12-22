# Running FD-AML on your Mac

What to run, what to click and what you should see.

## One-time setup

1. **Docker Desktop** (required): https://www.docker.com/products/docker-desktop/ — start it. The stack needs
   about 1.5 GB of memory in 6 containers, so Docker Desktop's usual 4 GB (Settings > Resources) is enough.
2. **Java 21** (recommended, for faster builds and for running tests): `brew install --cask temurin@21`.
   Without it, `./run.sh` builds inside a Maven container instead.
3. **Node 22** (only for the frontend dev server and frontend tests): `brew install node@22`.

Maven itself is not needed: the repo ships the Maven wrapper (`./mvnw`).

## Everyday commands

Run these from `/Users/sudipta/Code/2026/AML/aml-monitoring-system`:

| Command | What it does |
|---|---|
| `./run.sh` | Build the jars and start everything in Docker, then wait until all containers are healthy |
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
cd /Users/sudipta/Code/2026/AML/aml-monitoring-system
./run.sh reset                                       # optional: wipes old demo data so the numbers below match
./run.sh
python3 tools/demo-data/generate_transactions.py     # about 5,000 made-up transactions, under a minute
```

Wait until `./run.sh` says **"FD-AML is running"** before you start the generator. The first start can take 10 minutes on
a laptop. `./run.sh status` shows the containers at any time: all 6 must say `healthy`. If you start the generator too
early, it says that the services are not ready and waits up to 5 minutes for them.

Use this folder only. The older `wt-transactions`, `wt-monitoring`, `wt-cases` and `wt-customer-risk` folders are
all merged into it. They share its containers, so running `./run.sh` in one of them would replace this version.

The generator ends with `created 5000`, `quarantined 50` (the 50 are broken on purpose). Give the alerts another
minute, then open **http://localhost:3000**. Every user's password is `Demo@2026!`.

No Python 3 on the Mac? Run the generator in Docker:
`docker run --rm -v "$PWD/tools/demo-data:/app:ro" python:3.13-alpine python /app/generate_transactions.py
--base-url http://host.docker.internal:8080`.

## The walkthrough

The main flow is one story in four roles. Do the parts in order, because each continues the one before.
[docs/flow.md](docs/flow.md) shows the same flow as a chart.

### 1. Analyst: from transaction to case (`analyst`)

1. **Overview** shows 229 open alerts (5 critical, 5 high, about 219 medium), no cases, and 5,000 transactions, all
   checked, 273 of which matched a rule.
2. Click **Transactions that matched a rule**. Each row says "Rule matched". Click one to see its details.
3. Open **Alerts**, type `TM-002` in Rule and click **Apply filters**. You see 5 *Possible Structuring* alerts. Open
   one. It says in words why it was raised, for example "9 cash deposits between 40,000.00 INR and just under
   50,000.00 INR within 48 hours", with the customer's risk rating and the transactions behind it.
4. Click **Assign**, choose Arjun Analyst, **Assign**. The alert is now "In review" and a **Close alert** button appears.
5. Click **Open case**. The dialog is filled in from the alert. Click **Open case** in it.
6. On the case, **Assign** it to Arjun Analyst, then **Start investigation** and **Confirm**. Add a note. The
   **Evidence** tab shows the alert and its transactions.
7. Click **Submit for approval**, choose a reason and write at least 20 characters. The page says it is waiting for a
   reviewer: you can't close your own case.
8. Go back to **Alerts** and open a `TM-001` alert. **Assign** it to Arjun Analyst, then **Close alert** with an
   outcome and a reason. The reason stays in the alert's history.

### 2. Manager: decide and tune a rule (`mlro`)

1. **Overview** lists the case under "Cases waiting for your approval". Open it and read the history.
2. Click **Close case**, give a reason and a rationale. Then click the linked alert: a second or two later it says
   "Closed with case". (**Reopen case** brings both back.)
3. Open **Rule Management**, click `TM-001`, **Change thresholds**, set INR to `800000`, give a reason and
   **Send for approval**. Version 2 appears as "Pending approval". Click it: you can withdraw it, but not approve it.

### 3. Administrator: approve the rule (`admin`)

1. Open **Rule Management** and click the pending version. Old and new thresholds are shown together. Click
   **Approve**. Version 2 is active and version 1 is retired.
2. The new version applies to transactions dated from today (UTC); older ones keep the version of their own day. To see
   it work, send one transfer of 900,000 INR dated now. The old threshold would have let it pass:

   ```sh
   TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' \
     -d '{"username":"admin","password":"Demo@2026!"}' | sed -E 's/.*"accessToken":"([^"]+)".*/\1/')
   ID=$(date +%s)
   curl -s -w '  HTTP %{http_code}\n' -X POST http://localhost:8080/api/v1/transactions/events \
     -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -H "Idempotency-Key: try-$ID" \
     -d '{"eventId":"try-'$ID'","transactionId":"TXN-TRY-'$ID'","customerId":"CUS-TRY-1",
          "transactionTimestamp":"'$(date -u +%Y-%m-%dT%H:%M:%SZ)'","amount":900000,"currency":"INR",
          "transactionType":"WIRE","channel":"ONLINE","direction":"OUTGOING"}'
   ```

   It prints `HTTP 201`. As `analyst`, filter **Alerts** by Customer `CUS-TRY-1`: the alert says `TM-001 v2`.
3. Open **Users & Roles**. Edit someone's roles or lock an account; both need a reason, and you can't change your own.

### 4. Auditor: check what happened (`auditor`)

1. **Overview** and **Alerts** are read-only: there are no Assign, Close or Open case buttons.
2. Open **Audit Trail**, type your case number (for example `CASE-2026-00001`) in Entity and apply. You see it created,
   assigned, investigated, noted, submitted and closed, with who did each step.
3. Type `TM-001-v2` in Entity for the rule change, or `LOGIN_FAILED` in Action after someone mistypes a password.

### Other things to try

- `investigator` works any case or alert. `fraud` works alerts but not cases. `viewer` sees only the Overview numbers.
- **Risk Profiles** (as `analyst`) lists 500 customers, highest risk first: 75 very high, 59 high, 146 medium, 220 low.
  `CUS-10025` is the case study's sample customer: score 68, with each factor's points and its history.
- Run the generator again: `created 0`, `replayed 5000`. Sending the same event twice never adds a row.
- Five wrong passwords lock an account. Unlock it as `admin` in Users & Roles.
- http://localhost:8761 (Eureka) lists the gateway and the 7 services.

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
  (no folder shared from your Mac), it no longer publishes port 3306 on the Mac (the services reach it inside
  Docker; for a SQL client use `docker compose -f docker-compose.yml -f docker-compose.mysql-port.yml up -d mysql`),
  it has a normal open-files limit, and it gets 2 minutes for its first start. If Docker itself seems stuck
  (even `docker ps` hangs), quit Docker Desktop from the menu bar, start it again, then run the two commands above.

- **`./run.sh diagnose` says `format value ... could not be parsed`** — fixed: `run.sh` no longer uses
  `docker compose ps --format`, which some Compose versions reject. Sync and run it again.

- **`error getting credentials - err: docker-credential-desktop resolves to executable in current directory`** —
  Docker can't find its credential helper by an absolute path. `./run.sh` now works around it for the run (it puts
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

- **`unknown shorthand flag: 'd' in -d`, or "Invalid Plugins ... compose ... no such file or directory"** — Docker
  Desktop's plugin links in `~/.docker/cli-plugins` are broken (usually after Docker Desktop was moved or reinstalled).
  Re-link them, then run `./run.sh` again:

  ```sh
  mkdir -p ~/.docker/cli-plugins
  for p in /Applications/Docker.app/Contents/Resources/cli-plugins/docker-*; do ln -sfn "$p" ~/.docker/cli-plugins/; done
  docker compose version
  ```

  If `/Applications/Docker.app` isn't there, reinstall Docker Desktop and start it once.

- `Docker is installed but not running` — open Docker Desktop and wait for it to say "Running".
- **A container stays unhealthy, or `run.sh` says Docker is slow to answer**: this is often too little memory. Check that
  Docker Desktop > Settings > Resources > Memory is at least 3 GB (6 GB with `SEPARATE=1`) and restart Docker Desktop.
  `./run.sh diagnose` shows what is not healthy and why; `./run.sh logs <service>` shows one service's log.
- Port already in use (3000, 8080, 8761, 9094) — stop the other program, or set `FRONTEND_PORT` /
  `GATEWAY_PORT` in a `.env` file (copy `.env.example`).
