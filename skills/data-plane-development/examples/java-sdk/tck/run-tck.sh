#!/usr/bin/env bash
# Builds this example and runs the pinned DPS TCK against it with the shared Compose runner, which removes the
# environment afterwards (unless KEEP_TCK_ENV=1). Exits 0 only if all 28 scenarios pass; the per-scenario result is
# written to build/reports/tck/summary.txt. See ../../../tck/README.md for the runner's options.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew shadowJar --quiet
exec ../../tck/run-tck.sh tck/compose.yaml
