#!/usr/bin/env bash
# Builds and runs FD-AML without Docker, on macOS, Linux and Git Bash. On Windows, run-local.cmd does the same.
# Usage: ./run-local.sh [check | start | demo-data | status | logs | stop | reset | build | help]
set -euo pipefail
cd "$(dirname "$0")"

is_java21() {
  local major
  major=$("$1" -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1) || return 1
  [ "${major:-0}" -ge 21 ] && "$1" --list-modules 2>/dev/null | grep '^jdk\.compiler' >/dev/null
}

# Take the Java in JAVA_HOME if it is new enough, otherwise the one on the PATH.
for java in "${JAVA_HOME:-/none}/bin/java" java; do
  if is_java21 "$java"; then exec "$java" tools/run-local/RunLocal.java "$@"; fi
done
echo "ERROR: Java 21 or newer (the full JDK) was not found. See 'Run without Docker' in RUNNING.md." >&2
exit 1
