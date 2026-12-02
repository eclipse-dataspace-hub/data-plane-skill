#!/usr/bin/env bash
# Evaluates the console output of the pinned DPS TCK runtime (v1.3.3, data-plane package).
# Usage: evaluate-tck.sh <tck-output.log> [<container-exit-code>]
# Prints a per-scenario summary and exits 0 only if the run completed and every pinned scenario
# passed exactly once. Needed because the TCK process exits 0 even when scenarios fail.
set -euo pipefail

log=${1:?usage: evaluate-tck.sh <tck-output.log> [<container-exit-code>]}
exit_code=${2:-0}
[ -r "$log" ] || { echo "Cannot read TCK output: $log" >&2; exit 2; }

expected="DP_C_HTTP_PULL:01-01 DP_C_HTTP_PULL:02-01
DP_C_PULL:01-01 DP_C_PULL:01-02 DP_C_PULL:02-01 DP_C_PULL:02-02 DP_C_PULL:03-01 DP_C_PULL:04-01
DP_C_PUSH:01-01 DP_C_PUSH:01-02 DP_C_PUSH:02-01 DP_C_PUSH:02-02 DP_C_PUSH:03-01 DP_C_PUSH:04-01
DP_P_HTTP_PULL:01-01 DP_P_HTTP_PULL:02-01 DP_P_HTTP_PULL:02-02
DP_P_PULL:01-01 DP_P_PULL:01-02 DP_P_PULL:02-01 DP_P_PULL:02-02 DP_P_PULL:04-01
DP_P_PUSH:01-01 DP_P_PUSH:01-02 DP_P_PUSH:02-01 DP_P_PUSH:02-02 DP_P_PUSH:03-01 DP_P_PUSH:04-01"

tr -d '\r' < "$log" | awk -v expected="$expected" -v exit_code="$exit_code" '
    BEGIN {
        n = split(expected, ids, /[[:space:]]+/)
        for (i = 1; i <= n; i++) known[ids[i]] = 1
        ts = "^\\[[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]T[^]]+\\] "
        id_re = "DP_[A-Z_]+:[0-9][0-9]-[0-9][0-9]"
    }
    # TckExecutionListener prints "[<timestamp>] <status>: <scenario ID>[: <description>]".
    $0 ~ (ts "(SUCCESSFUL|FAILED|ABORTED): " id_re "(:.*)?[[:space:]]*$") {
        line = $0
        sub(ts, "", line)
        status = substr(line, 1, index(line, ":") - 1)
        rest = substr(line, index(line, ":") + 2)
        match(rest, "^" id_re)
        id = substr(rest, 1, RLENGTH)
        if (status == "SUCCESSFUL") status = "PASSED"
        count[id]++
        result[id] = status
        if (!(id in known)) unexpected = unexpected " " id
        next
    }
    $0 ~ (ts "Test run complete[[:space:]]*$") { completed = 1; next }
    $0 ~ (ts "There were failing tests:") { failure_section = 1; next }
    # DpsTckSuite lists failures as "- <display name> (<exception>)"; the reason starts at the
    # fully qualified exception class because display names may contain parentheses.
    $0 ~ ("^- " id_re ":") {
        match($0, id_re)
        id = substr($0, RSTART, RLENGTH)
        if ((id in reason) == 0 && match($0, / \(([a-z_][A-Za-z0-9_$]*\.)+[A-Z][A-Za-z0-9_$]*/)) {
            text = substr($0, RSTART + 2)
            sub(/[[:space:]]+$/, "", text)
            sub(/\)$/, "", text)
            sub(/[[:space:]]+$/, "", text)
            reason[id] = text
        }
    }
    END {
        passed = 0
        for (i = 1; i <= n; i++) {
            id = ids[i]
            if (count[id] == 1) {
                outcome[id] = result[id]
                if (result[id] == "PASSED") passed++
            } else {
                outcome[id] = "NOT_REPORTED"
                if (count[id] > 1) reason[id] = "Reported " count[id] " times"
            }
        }
        printf "Image: eclipsedataspacetck/dps-tck-runtime:1.3.3\n"
        printf "Container exit code: %s\n", exit_code
        printf "Run completed: %s\n", completed ? "true" : "false"
        printf "Passed: %d/%d\n", passed, n
        if (unexpected != "") printf "Unexpected scenario IDs:%s\n", unexpected
        printf "\n"
        for (i = 1; i <= n; i++) {
            id = ids[i]
            line = sprintf("%-22s %-12s", id, outcome[id])
            if (reason[id] != "") line = line " " reason[id]
            print line
        }
        ok = exit_code == 0 && completed && passed == n && unexpected == "" && !failure_section
        printf "\nStatus: %s\n", ok ? "PASSED: all pinned data-plane scenarios" : "FAILED"
        exit ok ? 0 : 1
    }'
