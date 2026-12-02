#!/usr/bin/env bash
# Builds this example and runs the pinned DPS TCK against it with the shared Compose runner.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew shadowJar --quiet
exec ../../tck/run-tck.sh tck/compose.yaml
