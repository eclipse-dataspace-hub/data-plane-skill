#!/usr/bin/env bash
# Runs the pinned DPS TCK against an implementation in a local, synthetic Docker Compose environment.
# Usage: run-tck.sh <implementation-compose-file>
# The compose file must include tck/compose.yaml and define `setup` and the system under test.
# Reports are written to $TCK_REPORTS (default: build/reports/tck, relative to the working directory).
# TCK_TEST_PACKAGES (comma-separated: pull, push, http; default: all) restricts the run to the TCK
# packages of the transfer types the implementation supports; see tck/README.md.
set -euo pipefail

compose_file=${1:?usage: run-tck.sh <implementation-compose-file>}
here=$(cd "$(dirname "$0")" && pwd)
reports=${TCK_REPORTS:-build/reports/tck}
compose=(docker compose -f "$compose_file")
command -v docker >/dev/null || { echo "Missing required tool: docker" >&2; exit 2; }

# Maps the package names to the TCK's Java packages, which compose.yaml passes to the TCK. Without a
# selection, the TCK runs the whole data-plane package, which contains exactly these three.
base=org.eclipse.dataspacetck.dps.verification.dataplane
selection=""
if [ -n "${TCK_TEST_PACKAGES:-}" ]; then
    IFS=',' read -ra packages <<< "$TCK_TEST_PACKAGES"
    for package in "${packages[@]}"; do
        package=${package// /}
        case "$package" in
            pull|push|http) selection="${selection:+$selection,}$base.$package" ;;
            *) echo "Unknown TCK package in TCK_TEST_PACKAGES: $package (expected pull, push or http)" >&2; exit 2 ;;
        esac
    done
fi
export TCK_PACKAGE_SELECTION=${selection:-$base}

cleanup() {
    local status=$?
    if [ "${KEEP_TCK_ENV:-0}" = 1 ]; then
        echo "Environment kept; remove it with: ${compose[*]} down --volumes" >&2
    else
        "${compose[@]}" down --volumes --remove-orphans >/dev/null 2>&1 || true
    fi
    exit "$status"
}
trap cleanup EXIT

redact() {
    sed -E -e 's/eyJ[A-Za-z0-9_-]*\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]*/[REDACTED]/g' \
           -e 's/([Bb][Ee][Aa][Rr][Ee][Rr][[:space:]]+)[^[:space:]"'"'"',}]+/\1[REDACTED]/g'
}

mkdir -p "$reports"
rm -f "$reports"/*.log "$reports/summary.txt"
"${compose[@]}" down --volumes --remove-orphans >/dev/null 2>&1 || true

# `run` starts the dependencies (SUT, setup, ...), waits for setup to complete and then runs the TCK
# in the foreground. The TCK prints the run-specific token, so only redacted output is stored.
set +e
"${compose[@]}" run --build --quiet-build --quiet-pull --rm --use-aliases tck 2>&1 \
    | tr -d '\r' | redact | tee "$reports/tck-output.log"
exit_code=${PIPESTATUS[0]}
set -e

for service in $("${compose[@]}" config --services); do
    [ "$service" = tck ] && continue
    "${compose[@]}" logs --no-color --no-log-prefix "$service" 2>&1 | tr -d '\r' | redact > "$reports/$service.log" || true
done

status=0
"$here/evaluate-tck.sh" "$reports/tck-output.log" "${exit_code:-unknown}" > "$reports/summary.txt" || status=$?
echo
cat "$reports/summary.txt"
echo "Reports: $reports/summary.txt, $reports/tck-output.log and one log per service in $reports"
exit "$status"
