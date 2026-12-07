# Shared TCK setup

Implementation-independent files for running the pinned
[DPS TCK `v1.3.3`](https://github.com/eclipse-dataspacetck/dps-tck/tree/v1.3.3) data-plane suite against a data plane
in Docker Compose. They use the image `eclipsedataspacetck/dps-tck-runtime:1.3.3` in its
[Docker mode](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/README.md#docker-mode). The environment is a
local, synthetic development fixture: the TCK acts as control plane, and nothing here is a production deployment.

| File | Purpose |
| --- | --- |
| [`compose.yaml`](compose.yaml) | The `tck` service, the `tck` network and the `tck-config` volume. Included by each implementation. |
| [`run-tck.sh`](run-tck.sh) | Runs the TCK in an implementation's Compose project, stores redacted logs, evaluates the result and removes the environment. |
| [`evaluate-tck.sh`](evaluate-tck.sh) | Evaluates TCK console output. Also usable for TCK runs outside Compose. |
| [`scenario-map.md`](scenario-map.md) | Maps each scenario to the requirement IDs it exercises; lists known TCK issues and untested requirements. |

The [Java SDK example](../examples/java-sdk/README.md#running-the-tck) is the reference implementation of this setup.
The [Siglet example](../examples/siglet-file-sharing/README.md#conformance-execution-and-evidence) applies it to a
pre-built component image without control-plane registration.

## Adding the TCK to an implementation

Create a Compose file in the implementation, for example `tck/compose.yaml`, that includes the shared file and adds:

- **The system under test**, attached to the `tck` network. It must reach the TCK's callback server at
  `http://tck:8083`, and its advertised transfer addresses must be reachable from the TCK container.
- **Supporting services** the SUT needs, such as an OAuth server. Use only synthetic, local fixtures.
- **A one-shot service named `setup`**, attached to the `tck` network, that mounts the `tck-config` volume and:
  1. waits until the SUT and its supporting services are ready;
  2. registers the TCK as control plane with callback endpoint `http://tck:8083`, if the implementation requires
     registration (the mechanism is implementation-specific, not defined by the specification);
  3. writes `/etc/tck/config.properties` with mode 0644 (the TCK runs as UID 10100), containing at least
     `dataspacetck.dps.dataplane.url` (the signaling base URL; the TCK appends `/dataflows/...`) and
     `dataspacetck.dps.dataplane.authorization` (the complete `Authorization` header value the SUT accepts);
  4. exits 0, or non-zero if any step failed.

```yaml
name: dps-tck-<implementation>

include:
  - <relative path to this directory>/compose.yaml

services:
  sut:
    # build or image of the implementation
    networks: [tck]
  setup:
    # any image with the tools the setup needs, e.g. the TCK image, which provides sh and curl
    volumes: [tck-config:/etc/tck]
    depends_on: [sut]
    networks: [tck]
```

Then run, from the directory that should receive `build/reports/tck`:

```bash
<path to this directory>/run-tck.sh <implementation compose file>
```

The shared `tck` service fixes the test package, `local.connector=false`, the listener `0.0.0.0:8083`, the callback
address `http://tck:8083` and `ansi=false` through `DATASPACETCK_*` environment variables. These take precedence over
the properties file, so the full data-plane suite always runs. Do not add scenario filters. Per-scenario parameters of
the pinned tests (`DP_<class>_<NN>_<NN>_AGREEMENTID`, `_DATASETID`, `_PROFILE`) can be set in the properties file.

## Runner behavior

`run-tck.sh` removes any leftover environment of the project, runs
`docker compose run --build --rm --use-aliases tck` (Compose starts the dependencies and waits for `setup` to complete),
then stores in `$TCK_REPORTS` (default `build/reports/tck`):

- `tck-output.log`: the full TCK console output;
- `<service>.log`: the log of each other service;
- `summary.txt`: the result of `evaluate-tck.sh`.

JWT-shaped strings and `Bearer` values are replaced with `[REDACTED]` in all stored logs. Review them before sharing.
Finally, the runner removes the containers, network and volumes, unless `KEEP_TCK_ENV=1` is set. `TCK_WAIT` (default
15 seconds) and `TCK_DEBUG` (default `false`) are passed to the TCK.

The pinned TCK process exits 0 even when scenarios fail. `evaluate-tck.sh` therefore exits 0 only if the TCK container
exited 0, the output contains `Test run complete` and no failure section, and each of the 28 pinned scenario IDs
reported exactly one success. Its summary lists each scenario as PASSED, FAILED, ABORTED or NOT_REPORTED, with the
first line of the failure reason. The scenario list and output format are specific to TCK `v1.3.3`; update the script
together with an approved baseline upgrade.

Requirements: Linux or macOS with Bash, and Docker with the Compose plugin. Verified on Linux only. The published TCK
image is Linux AMD64; ARM machines need AMD64 emulation.

## Interpreting and recording results

The summary tells which scenarios passed, not which requirements are met. Use [`scenario-map.md`](scenario-map.md) to
relate each scenario to the requirement IDs it exercises and to classify failures, then record the reviewed result in
the implementation's README and ledger as described in
[AGENTS.md](../AGENTS.md#recording-conformance-results). The stored reports are regenerated by every run and are not
committed.
