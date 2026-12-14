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

Copy `compose.yaml`, `run-tck.sh` and `evaluate-tck.sh` unchanged into the implementation, for example into
`tck/shared/`, so that its TCK run does not depend on where this skill is installed. The examples, which are part of
the skill, use this directory directly instead.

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
  - <relative path to the shared files>/compose.yaml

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
<path to the shared files>/run-tck.sh <implementation compose file>
```

The shared `tck` service fixes the test packages, `local.connector=false`, the listener `0.0.0.0:8083`, the callback
address `http://tck:8083` and `ansi=false` through `DATASPACETCK_*` environment variables. These take precedence over
the properties file, so only `TCK_TEST_PACKAGES` selects the tests (see
[Full suite and expected failures](#full-suite-and-expected-failures)). Per-scenario parameters of the pinned tests
(`DP_<class>_<NN>_<NN>_AGREEMENTID`, `_DATASETID`, `_PROFILE`) can be set in the properties file.

## Full suite and expected failures

By default, the runner executes the full pinned data-plane suite: all 28 scenarios, for both roles (provider and
consumer), pull and push, and the HTTP and Token Renewal profiles. A data plane implements only the roles, transfer
types, profiles and optional behavior, such as asynchronous preparation, that its use case needs. Not supporting the
rest is valid, so a full run of a conformant data plane can fail many scenarios, possibly more than it passes. A failed
scenario is a defect only if it exercises behavior the data plane supports or a requirement that applies to it; the
[scenario map](scenario-map.md) tells which. The full-suite results recorded for the examples include such failures.

When testing an implementation, `TCK_TEST_PACKAGES` can exclude the TCK packages of transfer types it does not
support. It takes a comma-separated list of:

| Value | TCK package | Scenarios |
| --- | --- | --- |
| `pull` | `org.eclipse.dataspacetck.dps.verification.dataplane.pull` | `DP_P_PULL`, `DP_C_PULL` |
| `push` | `org.eclipse.dataspacetck.dps.verification.dataplane.push` | `DP_P_PUSH`, `DP_C_PUSH` |
| `http` | `org.eclipse.dataspacetck.dps.verification.dataplane.http` | `DP_P_HTTP_PULL`, `DP_C_HTTP_PULL` |

```bash
TCK_TEST_PACKAGES=pull,http <path to the shared files>/run-tck.sh <implementation compose file>
```

The pinned TCK selects tests only by package, so a package always covers both roles; a provider-only data plane still
runs the consumer scenarios of its packages. Exclude a package only if none of its scenarios applies, and record the
selection and its reason with the result. Excluded scenarios are no evidence: requirements they would exercise need
other evidence unless they are not applicable. Never exclude a package to hide failures of supported behavior.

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
exited 0, the output contains `Test run complete` and no failure section, each selected pinned scenario ID reported
exactly one success, and no excluded scenario was reported. It reads `TCK_TEST_PACKAGES` like the runner. Its summary
lists each scenario as PASSED, FAILED, ABORTED, NOT_REPORTED or EXCLUDED, with the first line of the failure reason.
A FAILED status is therefore expected for a data plane that does not support every selected scenario. The scenario
list and output format are specific to TCK `v1.3.3`; update the script together with an approved baseline upgrade.

Requirements: Linux or macOS with Bash, and Docker with the Compose plugin. Verified on Linux only. The published TCK
image is Linux AMD64; ARM machines need AMD64 emulation.

## Running against a SUT outside Compose

To test a SUT started separately, for example from an IDE, run the TCK image directly and evaluate its output with
`evaluate-tck.sh`. The SUT runs on the host and the TCK in a container, so both need one address that reaches the
other. On Linux this is the `docker0` bridge address of the host, usually `172.17.0.1` (check with
`ip -4 addr show docker0`); Docker Desktop needs a different address. The [Java SDK example](../examples/java-sdk)
reproduced its recorded result this way.

1. Start the SUT and its supporting services. Configure the transfer addresses the SUT advertises with the shared
   address, so that the TCK container can reach them.
2. Perform the steps of the implementation's `setup` service by hand, using host addresses: register the TCK as
   control plane with callback endpoint `http://<shared address>:8083`, and obtain the `Authorization` header value
   the SUT accepts. Registrations kept in memory must be repeated after every SUT restart.
3. Write the per-scenario parameters, if any, to `build/tck/config.properties`; the TCK reads them only from its
   properties file. The connection settings below are passed as environment variables instead, so the file holds no
   credentials.
4. Run the TCK and evaluate its output, from the directory that should receive `build/reports/tck`:

```bash
mkdir -p build/reports/tck build/tck && touch build/tck/config.properties
docker run --rm -p 8083:8083 -v "$PWD/build/tck:/etc/tck:ro" \
  -e DATASPACETCK_TEST_PACKAGE=org.eclipse.dataspacetck.dps.verification.dataplane \
  -e DATASPACETCK_DPS_LOCAL_CONNECTOR=false \
  -e DATASPACETCK_HOST=0.0.0.0 -e DATASPACETCK_PORT=8083 -e DATASPACETCK_ANSI=false \
  -e DATASPACETCK_CALLBACK_ADDRESS=http://<shared address>:8083 \
  -e DATASPACETCK_DPS_DATAPLANE_URL=<signaling base URL via the shared address> \
  -e DATASPACETCK_DPS_DATAPLANE_AUTHORIZATION="<Authorization header value>" \
  eclipsedataspacetck/dps-tck-runtime:1.3.3 > build/reports/tck/tck-output.log 2>&1
<path to the shared files>/evaluate-tck.sh build/reports/tck/tck-output.log
```

To exclude packages, set `DATASPACETCK_TEST_PACKAGE` to the comma-separated TCK packages and `TCK_TEST_PACKAGES` for
`evaluate-tck.sh` accordingly. Further settings of the `setup` service, such as
`dataspacetck.dps.dataplane.provider.id`, are passed the same way (`DATASPACETCK_DPS_DATAPLANE_PROVIDER_ID`). If port
8083 is in use, choose another host port and use it in the `-p` mapping, the callback address and the registered
endpoint. The output is not redacted; review it before sharing.
Afterwards, stop the SUT and the supporting services.

## Interpreting and recording results

The summary tells which scenarios passed, not which requirements are met. Use [`scenario-map.md`](scenario-map.md) to
relate each scenario to the requirement IDs it exercises and to classify failures, then record the reviewed result in
the implementation's README and ledger as described in
[conformance-and-evidence.md](../references/conformance-and-evidence.md#recording-conformance-results). The stored
reports are regenerated by every run and are not committed.
