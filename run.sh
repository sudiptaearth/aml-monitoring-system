#!/usr/bin/env bash
# FD-AML one-command runner. Usage: ./run.sh [up|demo-data|down|reset|status|diagnose|logs <service>|test]
# Works on macOS, Linux and Windows (WSL2, Git Bash, or run.cmd from PowerShell and the Command Prompt).
#   up      build the jars and start the whole stack in Docker (default)
#   demo-data  send the made-up demo transactions to the running system (extra options go to the generator)
#   down    stop the stack (keeps the database)
#   reset   stop the stack and delete its data volumes (fresh database next time)
#   status  show container health
#   logs    follow logs, e.g. ./run.sh logs identity-service
#   diagnose  show containers that are not healthy, with their state and last log lines
#   test    run backend and frontend tests
#
# The business services share one container to save memory. SEPARATE=1 ./run.sh runs one container per service
# instead (needs about 6 GB for Docker); use SEPARATE=1 with status, logs and diagnose as well.
set -euo pipefail
cd "$(dirname "$0")"

say() { printf '\n\033[1;34m==> %s\033[0m\n' "$*"; }
die() { printf '\n\033[1;31mERROR: %s\033[0m\n' "$*" >&2; exit 1; }

case "$(uname -s)" in
  Darwin) OS=mac ;;
  MINGW*|MSYS*|CYGWIN*) OS=windows ;;  # Git Bash
  *) OS=linux ;;                       # includes Ubuntu under WSL2
esac

# Git Bash rewrites arguments that look like Unix paths before it starts a Windows program: "-w /src" would reach
# Docker as "-w C:/Program Files/Git/src". These two turn that off and pass folders in the form Docker Desktop reads.
docker_run() { MSYS_NO_PATHCONV=1 MSYS2_ARG_CONV_EXCL='*' docker run --rm "$@"; }
host_path() { if [ "$OS" = windows ]; then cygpath -m "$1"; else printf '%s\n' "$1"; fi; }

# Make the Docker CLI find Docker Desktop's helpers (credential helper, compose) by absolute path.
# Go-based tools refuse helpers found through relative PATH entries such as "." ("resolves to executable in
# current directory"), so drop those and put Docker Desktop's bin folder first.
fix_docker_env() {
  local clean="" entry
  local IFS=:
  for entry in $PATH; do
    case "$entry" in /*) clean="${clean:+$clean:}$entry" ;; esac
  done
  [ -d /Applications/Docker.app/Contents/Resources/bin ] && clean="/Applications/Docker.app/Contents/Resources/bin:$clean"
  export PATH="$clean"

  # If config.json names a credential store whose helper can't be found, pulls of public images fail.
  # Fall back to a throwaway config without a credential store (public images need no login).
  local cfg="${DOCKER_CONFIG:-$HOME/.docker}"
  local store
  store=$(sed -n 's/.*"credsStore"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p' "$cfg/config.json" 2>/dev/null | head -1) || true
  if [ -n "$store" ] && ! command -v "docker-credential-$store" >/dev/null 2>&1; then
    local tmp="${TMPDIR:-/tmp}/fdaml-docker-config"
    mkdir -p "$tmp"
    local ctx
    ctx=$(sed -n 's/.*"currentContext"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p' "$cfg/config.json" 2>/dev/null | head -1)
    if [ -n "$ctx" ]; then
      printf '{"auths":{},"currentContext":"%s"}\n' "$ctx" > "$tmp/config.json"
    else
      echo '{"auths":{}}' > "$tmp/config.json"
    fi
    local d
    for d in cli-plugins contexts; do
      [ -d "$cfg/$d" ] && ln -sfn "$cfg/$d" "$tmp/$d"
    done
    export DOCKER_CONFIG="$tmp"
    printf '\n\033[1;33mNOTE: docker-credential-%s not found; using a temporary Docker config without a credential\n' "$store"
    printf 'store for this run (fine for public images). See RUNNING.md > Troubleshooting to fix it permanently.\033[0m\n'
  fi
}

need_docker() {
  fix_docker_env
  command -v docker >/dev/null || die "Docker is not installed. Install Docker Desktop: https://www.docker.com/products/docker-desktop/"
  docker info >/dev/null 2>&1 || die "Docker is installed but not running. Start Docker Desktop and try again."
  find_compose
}

# Docker Desktop ships Compose as a CLI plugin. If ~/.docker/cli-plugins holds broken links (for example after
# Docker Desktop was moved or reinstalled), "docker compose" silently turns into plain "docker" and fails.
DD_PLUGINS=/Applications/Docker.app/Contents/Resources/cli-plugins
COMPOSE=()
find_compose() {
  if docker compose version >/dev/null 2>&1; then
    COMPOSE=(docker compose)
  elif command -v docker-compose >/dev/null 2>&1 && docker-compose version >/dev/null 2>&1; then
    COMPOSE=(docker-compose)
  else
    [ "$OS" = mac ] || die 'Docker Compose is not available ("docker compose" does not work). On Windows, start Docker Desktop and, for WSL2, turn on Settings > Resources > WSL integration for your Ubuntu. On Linux, install the Docker Compose plugin.'
    cat >&2 <<MSG

ERROR: Docker Compose is not available ("docker compose" does not work).

On a Mac this usually means the links in ~/.docker/cli-plugins point to a Docker Desktop that has moved.
Fix it by re-linking the plugins Docker Desktop ships, then try again:

    mkdir -p ~/.docker/cli-plugins
    for p in ${DD_PLUGINS}/docker-*; do ln -sfn "\$p" ~/.docker/cli-plugins/; done
    docker compose version        # should print a version, e.g. "Docker Compose version v2.x"
    ./run.sh

If ${DD_PLUGINS} does not exist, reinstall Docker Desktop from
https://www.docker.com/products/docker-desktop/ and start it once.
MSG
    exit 1
  fi
  if ! docker buildx version >/dev/null 2>&1; then
    printf '\n\033[1;33mWARNING: "docker buildx" is not available; image builds may fail. Re-link the plugins as\n'
    printf 'shown in RUNNING.md (Troubleshooting) if the build step errors.\033[0m\n'
  fi
}
dc() { "${COMPOSE[@]}" "$@"; }

java_ok() {
  command -v java >/dev/null || return 1
  local v; v=$(java -version 2>&1 | awk -F\" '/version/ {print $2}' | cut -d. -f1)
  [ "${v:-0}" -ge 21 ]
}

# Maven network settings: retry flaky downloads, keep the dependency cache in ~/.m2 between runs, and
# optionally use a mirror (MAVEN_MIRROR_URL=https://... ./run.sh) when Maven Central is unreachable.
MVN_NET_OPTS=(-Daether.transport.http.retryHandler.count=5 -Daether.connector.http.retryHandler.count=5
              -Dmaven.wagon.http.retryHandler.count=5 -Daether.transport.http.connectTimeout=30000
              -Daether.transport.http.requestTimeout=120000)

mvn_settings_args() {
  if [ -n "${MAVEN_MIRROR_URL:-}" ]; then
    mkdir -p .mvn
    cat > .mvn/run-mirror-settings.xml <<XML
<settings><mirrors><mirror><id>run-sh-mirror</id><mirrorOf>*</mirrorOf><url>${MAVEN_MIRROR_URL}</url></mirror></mirrors></settings>
XML
    echo "-s" ".mvn/run-mirror-settings.xml"
  fi
}

build_once() {
  local settings; settings=$(mvn_settings_args)
  if java_ok; then
    # shellcheck disable=SC2086
    ./mvnw -B -q -DskipTests ${settings} "${MVN_NET_OPTS[@]}" package
  else
    mkdir -p "$HOME/.m2"
    # shellcheck disable=SC2086
    docker_run -v "$(host_path "$PWD"):/src" -v "$(host_path "$HOME/.m2"):/root/.m2" -w /src \
      maven:3.9-eclipse-temurin-21 mvn -B -q -DskipTests ${settings} "${MVN_NET_OPTS[@]}" package
  fi
}

build_jars() {
  if java_ok; then
    say "Building service jars with Maven (first run downloads dependencies, ~2-5 min)"
  else
    say "Java 21 not found locally, so building the jars inside a Maven container"
  fi
  local attempt
  for attempt in 1 2 3; do
    if build_once; then return 0; fi
    if [ "$attempt" -lt 3 ]; then
      say "Build failed (attempt $attempt of 3). Retrying; files already downloaded are kept in ~/.m2"
      sleep 5
    fi
  done
  cat >&2 <<'MSG'

ERROR: The Maven build failed 3 times.

If the errors above say "Could not transfer artifact", "handshake" or "Connection reset", it's a network problem
reaching Maven Central (repo.maven.apache.org), not a code problem. Try, in order:
  1. Run ./run.sh again (downloads resume from ~/.m2).
  2. Turn off VPN / proxy / iCloud Private Relay, or switch network (e.g. phone hotspot), then ./run.sh.
  3. Use a mirror:  MAVEN_MIRROR_URL=https://maven-central.storage-download.googleapis.com/maven2 ./run.sh
If the errors mention a Java file or a test instead, the problem is in the code: start from the first error listed.
MSG
  exit 1
}

# Runs a command but gives up after N seconds with exit code 124 (macOS has no `timeout`), so a hung Docker call
# can't block us. Notes go to stderr only: callers read stdout and must never mistake a note for Docker's answer.
with_timeout() {
  local secs=$1; shift
  "$@" & local pid=$!
  # No output from the guard: its "sleep" outlives it, and would keep a $(...) around this call waiting.
  ( sleep "$secs"; kill "$pid"; sleep 2; kill -9 "$pid" ) >/dev/null 2>&1 & local guard=$!
  local rc=0
  wait "$pid" 2>/dev/null || rc=$?
  kill "$guard" 2>/dev/null || true; wait "$guard" 2>/dev/null || true
  if [ "$rc" -gt 128 ]; then echo "   (no answer after ${secs}s: $*)" >&2; return 124; fi
  return "$rc"
}

# Everything about containers comes from one plain "docker ps -a": no --format templates (some Compose and Docker
# versions reject them) and no guessing of names. These are the long-running services in docker-compose.yml;
# the two one-shot init jobs are not listed.
PROJECT=fd-aml
SEPARATE_ONLY="object-storage identity-service customer-risk-service transaction-service monitoring-service
  alert-service case-management-service compliance-reporting-service audit-service"
if [ "${SEPARATE:-0}" = 1 ]; then
  SERVICES="mysql kafka discovery-server api-gateway $SEPARATE_ONLY frontend"
  OTHER_MODE="business-services"
  BUSINESS_SERVICES=8 NEEDS_GB=6
  export COMPOSE_PROFILES=separate
  UP_ARGS=(-d --build --scale business-services=0)
else
  SERVICES="mysql kafka discovery-server api-gateway business-services frontend"
  OTHER_MODE="$SEPARATE_ONLY object-storage-init"
  BUSINESS_SERVICES=7 NEEDS_GB=3
  UP_ARGS=(-d --build)
fi
SERVICE_COUNT=$(echo $SERVICES | wc -w | tr -d ' ')
container() { echo "$PROJECT-$1-1"; }

PS_ROWS=""
refresh_ps() {  # reads the project's rows into PS_ROWS; fails when Docker gives no answer
  local all
  all=$(with_timeout 20 docker ps -a 2>/dev/null) || return 1
  PS_ROWS=$(printf '%s\n' "$all" | grep -E " $PROJECT-[a-z-]+-[0-9]+ *$" || true)
}
state_of() {  # healthy | unhealthy | starting | running | exited | created | restarting | missing, as of refresh_ps
  local row
  row=$(printf '%s\n' "$PS_ROWS" | grep -E " $(container "$1") *$" || true)
  case "$row" in
    "") echo missing ;;
    *"(healthy)"*) echo healthy ;;
    *"(unhealthy)"*) echo unhealthy ;;
    *"(health: starting)"*) echo starting ;;
    *Restarting*) echo restarting ;;
    *Exited*) echo exited ;;
    *Created*) echo created ;;
    *) echo running ;;
  esac
}
not_healthy() {  # the services that are not healthy, as of refresh_ps
  local svc
  for svc in $SERVICES; do [ "$(state_of "$svc")" = healthy ] || echo "$svc"; done
}

# Containers left from the other mode (or from before the services shared one container) would run next to the new
# ones, use memory and read the same Kafka messages. The databases are volumes and stay.
remove_other_mode() {
  local svc old=""
  refresh_ps || { docker_stuck_help; die "Docker did not answer 'docker ps' within 20 s."; }
  for svc in $OTHER_MODE; do
    [ "$(state_of "$svc")" = missing ] || old="$old $(container "$svc")"
  done
  [ -z "$old" ] && return 0
  say "Removing containers this mode does not use (your data is kept)"
  # shellcheck disable=SC2086
  with_timeout 120 docker rm -f $old || die "Could not remove the old containers. Restart Docker Desktop, then run ./run.sh again."
}

# State of one service's container: status, restarts, exit code, out-of-memory, last health probe.
inspect_service() {
  with_timeout 15 docker inspect "$(container "$1")" 2>/dev/null \
    | grep -E '^ *"(Status|OOMKilled|ExitCode|Error|StartedAt|RestartCount|Output)":' | cut -c1-300 | tail -12 \
    || echo "   no details for $1"
}
docker_facts() {
  with_timeout 15 docker info 2>/dev/null | grep -E '^ *(Server Version|Operating System|CPUs|Total Memory):' || true
}
memory_use() {
  echo "   Memory and CPU per container:"
  with_timeout 30 docker stats --no-stream 2>/dev/null || echo "   Docker did not answer 'docker stats'."
}

# Everything we need to see why MySQL is not up. Called automatically after 90s and by ./run.sh diagnose.
mysql_report() {
  say "MySQL is not healthy yet: details"
  docker_facts
  echo "   host: $(uname -sm), $(dc version --short 2>/dev/null | sed 's/^/compose /')"
  if command -v lsof >/dev/null 2>&1; then
    local holders
    holders=$(lsof -nP -iTCP:"${MYSQL_PORT:-3306}" -sTCP:LISTEN 2>/dev/null | awk 'NR>1 && $1 !~ /docker|vpnkit|com.docke/ {print $1" (pid "$2")"}' | sort -u) || true
    [ -n "$holders" ] && echo "   WARNING: port ${MYSQL_PORT:-3306} is already used on this computer by: $holders  "
  fi
  inspect_service mysql
  say "Last 80 MySQL log lines"
  with_timeout 20 docker logs --tail 80 "$(container mysql)" 2>&1 || true
}

mysql_healthy() {
  refresh_ps && [ "$(state_of mysql)" = healthy ]
}

# Start MySQL on its own first, with plain (non-animated) output, so a stall is visible and diagnosable
# instead of hidden behind the animated "Starting" line. Its report is also saved to run-diagnose.txt.
MYSQL_CHECK_AFTER=${MYSQL_CHECK_AFTER:-90}
MYSQL_GIVE_UP_AFTER=${MYSQL_GIVE_UP_AFTER:-240}
start_mysql_first() {
  say "Starting MySQL first (normally healthy within 30-60 s)"
  dc up -d --build mysql > run-mysql-up.log 2>&1 &
  local pid=$! waited=0 reported=0 start=$SECONDS
  while true; do
    waited=$((SECONDS - start))
    if mysql_healthy; then
      wait "$pid" 2>/dev/null || true
      printf '\r   MySQL healthy after %ss\n' "$waited"; return 0
    fi
    if [ "$waited" -ge "$MYSQL_CHECK_AFTER" ] && [ "$reported" -eq 0 ]; then
      reported=1; echo
      { echo "--- docker compose up mysql output ---"; cat run-mysql-up.log; mysql_report; } 2>&1 | tee run-diagnose.txt
    fi
    if [ "$waited" -ge "$MYSQL_GIVE_UP_AFTER" ]; then
      kill "$pid" 2>/dev/null || true
      { echo; echo "--- after ${waited}s ---"; mysql_report; } 2>&1 | tee -a run-diagnose.txt
      die "MySQL did not become healthy in ${waited}s. See run-diagnose.txt (in this folder) for details."
    fi
    printf '\r   waiting for MySQL... %ss' "$waited"
    sleep 5
  done
}

# "docker compose up" waits for each dependency to be healthy and can sit silently on a stuck container.
# Run it in the background and stop after STARTUP_TIMEOUT with a diagnosis.
STARTUP_TIMEOUT=${STARTUP_TIMEOUT:-600}
start_with_watchdog() {
  dc up "${UP_ARGS[@]}" &
  local pid=$! waited=0
  while kill -0 "$pid" 2>/dev/null; do
    sleep 5; waited=$((waited + 5))
    if [ "$waited" -ge "$STARTUP_TIMEOUT" ]; then
      kill "$pid" 2>/dev/null || true
      diagnose 2>&1 | tee run-diagnose.txt
      die "Startup took longer than ${STARTUP_TIMEOUT}s. See run-diagnose.txt (in this folder) for details."
    fi
  done
  if ! wait "$pid"; then
    diagnose 2>&1 | tee run-diagnose.txt
    die "docker compose up failed. See run-diagnose.txt (in this folder) for details."
  fi
}

# Prints the containers that are not healthy, with their state and last log lines.
diagnose() {
  say "Docker"
  docker_facts
  echo "   compose: $(dc version 2>/dev/null | head -1)"
  if ! refresh_ps; then
    echo "   Docker did not answer 'docker ps' within 20 s, so the state of the containers is unknown."
    docker_stuck_help
    return
  fi
  say "Containers"
  printf '%s\n' "${PS_ROWS:-   none}"
  local svc bad
  bad=$(not_healthy)
  if [ -z "$bad" ]; then echo; echo "   All $SERVICE_COUNT containers are healthy."; return; fi
  memory_use
  for svc in $bad; do
    if [ "$svc" = mysql ]; then mysql_report; continue; fi
    say "$svc is not healthy ($(state_of "$svc"))"
    [ "$(state_of "$svc")" = missing ] && continue
    inspect_service "$svc"
    echo "   Last 40 log lines:"
    with_timeout 20 docker logs --tail 40 "$(container "$svc")" 2>&1 || true
  done
}

docker_stuck_help() {
  cat <<MSG
   This often means Docker Desktop is short of memory. Quit other large apps, check that Docker Desktop >
   Settings > Resources > Memory is at least $NEEDS_GB GB (on Windows, see "Memory on Windows" in RUNNING.md), restart
   Docker Desktop, then run ./run.sh again.
   Your data is kept.
MSG
}

# Asks the running system itself, without Docker: the portal and gateway answer, and the gateway and all
# the services are registered in Eureka as UP.
answers_directly() {
  local up
  curl -fs -m 5 -o /dev/null http://localhost:"${FRONTEND_PORT:-3000}"/ || return 1
  curl -fs -m 5 -o /dev/null http://localhost:"${GATEWAY_PORT:-8080}"/actuator/health || return 1
  up=$(curl -fs -m 5 -H 'Accept: application/xml' http://localhost:8761/eureka/apps | grep -o '<status>UP</status>' | wc -l) || return 1
  [ "$up" -ge $((BUSINESS_SERVICES + 1)) ]
}

HEALTHY_TIMEOUT=${HEALTHY_TIMEOUT:-600}
wait_healthy() {
  say "Waiting for all $SERVICE_COUNT containers to become healthy (up to $((HEALTHY_TIMEOUT / 60)) min)"
  local start=$SECONDS bad count docker_answers=1
  while [ $((SECONDS - start)) -lt "$HEALTHY_TIMEOUT" ]; do
    if refresh_ps; then
      docker_answers=1
      bad=$(not_healthy)
      count=$((SERVICE_COUNT - $(echo $bad | wc -w)))
      printf '\r   %s/%s healthy after %ss          ' "$count" "$SERVICE_COUNT" "$((SECONDS - start))"
      if [ -z "$bad" ]; then echo; return 0; fi
    else
      [ "$docker_answers" = 1 ] && printf '\n   Docker is slow to answer, so I am also asking the services directly.\n'
      docker_answers=0
      if answers_directly; then
        echo "   The portal, the gateway and all $BUSINESS_SERVICES services answer, so the system is ready."
        return 0
      fi
    fi
    sleep 5
  done
  echo
  diagnose 2>&1 | tee run-diagnose.txt
  if [ "$docker_answers" = 0 ]; then die "Docker stopped answering, so I can't tell whether the containers are healthy. See above."; fi
  die "Not healthy after $((HEALTHY_TIMEOUT / 60)) min: $(echo $bad). See run-diagnose.txt (in this folder) for details."
}

# Sends the demo transactions with the Python on this computer or, without one, with Python in Docker. On Windows
# "python3" can be a stub that only opens the Microsoft Store, so each candidate has to prove that it runs.
demo_data() {
  local gateway_port=${GATEWAY_PORT:-8080} script=tools/demo-data/generate_transactions.py py
  for py in python3 python py; do
    if "$py" -c 'import sys; sys.exit(sys.version_info < (3, 9))' >/dev/null 2>&1; then
      "$py" "$script" --base-url "http://localhost:$gateway_port" "$@"
      return
    fi
  done
  say "Python 3.9 or newer not found, so running the generator in Docker"
  need_docker
  docker_run --add-host host.docker.internal:host-gateway -v "$(host_path "$PWD/tools/demo-data"):/app:ro" \
    python:3.13-alpine python /app/generate_transactions.py \
    --base-url "http://host.docker.internal:$gateway_port" "$@"
}

# Says how much memory Docker has, and warns when it is probably too little.
check_memory() {
  local mem
  mem=$(with_timeout 15 docker info 2>/dev/null | sed -n 's/^ *Total Memory: *//p') || true
  [ -z "$mem" ] && return 0
  say "Docker has $mem of memory"
  local whole=${mem%%[!0-9]*}
  case "$mem" in
    *GiB) [ "${whole:-0}" -ge "$NEEDS_GB" ] && return 0 ;;
    *MiB) ;;
    *) return 0 ;;
  esac
  echo "   WARNING: this may be too little. Set it to at least $NEEDS_GB GB in Docker Desktop > Settings > Resources"
  echo "   (on Windows, see \"Memory on Windows\" in RUNNING.md)."
}

cmd=${1:-up}
case "$cmd" in
  up)
    need_docker
    check_memory
    remove_other_mode
    build_jars
    start_mysql_first
    say "Starting the rest of the stack (first run pulls images and builds the frontend, ~3-5 min)"
    start_with_watchdog
    wait_healthy
    cat <<'MSG'

  FD-AML is running.
    Portal:   http://localhost:3000
    Gateway:  http://localhost:8080/actuator/health
    Eureka:   http://localhost:8761

  Load the demo transactions with: ./run.sh demo-data
  See RUNNING.md for what to try in this build. Stop with: ./run.sh down
MSG
    ;;
  demo-data) shift; demo_data "$@" ;;
  down)   need_docker; COMPOSE_PROFILES=separate dc down ;;
  reset)  need_docker; COMPOSE_PROFILES=separate dc down -v --remove-orphans; say "Removed containers and data volumes. Start again with: ./run.sh" ;;
  status)
    need_docker
    refresh_ps || { docker_stuck_help; die "Docker did not answer 'docker ps' within 20 s."; }
    for svc in $SERVICES; do printf '   %-30s %s\n' "$svc" "$(state_of "$svc")"; done
    echo "   $((SERVICE_COUNT - $(echo $(not_healthy) | wc -w)))/$SERVICE_COUNT healthy" ;;
  diagnose) need_docker; diagnose ;;
  logs)
    need_docker
    svc=${2:-}
    if [ -z "$svc" ]; then
      dc logs -f --tail=200
    elif [ "${SEPARATE:-0}" != 1 ] && echo $SEPARATE_ONLY | tr ' ' '\n' | grep -qxF -- "$svc"; then
      # The service shares a container, so show only its own lines. They start with time, level and [service-name.
      dc logs -f --no-log-prefix --tail=5000 business-services | grep --line-buffered -F "[$svc,"
    else
      dc logs -f --tail=200 "$svc"
    fi ;;
  test)
    java_ok || die "Tests need Java 21 on this computer. See One-time setup in RUNNING.md."
    say "Backend tests"; ./mvnw -B -q verify
    say "Frontend tests"; (cd frontend-react && npm ci && npm test)
    ;;
  *) die "Unknown command '$cmd'. Use: up | demo-data | down | reset | status | diagnose | logs <service> | test" ;;
esac
