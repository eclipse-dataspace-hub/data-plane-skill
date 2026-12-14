#!/usr/bin/env bash
# Runs the pinned DPS TCK against the pinned, unmodified Siglet image with the shared Compose runner.
set -euo pipefail
cd "$(dirname "$0")/.."
exec ../../tck/run-tck.sh tck/compose.yaml
