# Java SDK example

The instructional example in `examples/java-sdk` uses Java 21+ and the pinned Eclipse
Dataplane SDK **1.2.1**. It transfers only the fixed JSON body of the shared
[stand-in backend](../../docs/stand-in-backend.md); dataset IDs do not select real data. It is a synthetic development fixture,
not a production data plane or control plane, and does **not** claim DPS conformance.

The application registers the **unmodified SDK `DataPlaneSignalingApiController`**
and uses **only the SDK default in-memory stores**. There are no store wrappers,
persistence gates, custom signaling controllers, or lifecycle coordination framework.
Signaling authorization uses SDK **`Oauth2ClientCredentialsAuthorization`**, not a mock.
The example uses the `oauth2_client_credentials` profile of
[profiles commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb`](https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/authorization-profiles.md#oauth-2-client-credentials-grant),
chosen because it is commonly used; authorization profiles are optional, and other implementations may choose
another. Signaling remains pinned to `v1.0-RC4`.

This guide is the module's execution contract: architecture, commands, prerequisites,
configuration, readiness, evidence, failure reporting and cleanup. Existing commands are
distinguished from planned entry points; `[TODO]` marks work that remains to make execution
reproducible.

## 1. Scope and architecture

- Unmodified SDK signaling and registration controllers; SDK default in-memory stores.
- SDK actions delegate HTTP transfer jobs to `BackendService`.
- `TransferController` serves the [stand-in backend](../../docs/stand-in-backend.md) endpoints
  `GET /transfer/pull` and `POST /transfer/push`; both push and pull are implemented in both roles.
- Preparation/startup are synchronous; transfer execution and completion callbacks run in the background.
- OAuth client credentials protect the SDK's authenticated signaling routes, with accepted SDK limitations.

[TODO]: Add a short code-navigation table and a diagram separating signaling, backend execution,
OAuth services, and development control-plane fixtures. Link to affected requirement IDs in
[the requirements map](../../docs/requirements-map.md).

Per-requirement SDK support, implementation references, and evidence for this example are tracked in
[docs/requirements-ledger.md](docs/requirements-ledger.md).

### Deviations from the stand-in backend

The example follows the shared [stand-in backend](../../docs/stand-in-backend.md) definition with one
development-only deviation:

| Stand-in definition | Current example |
| --- | --- |
| HTTPS `endpoint`; non-HTTPS addresses rejected | Plain HTTP by default for local development; received addresses are not checked for HTTPS |

Plain HTTP keeps the local setup free of certificates. It does not conform to the HTTP Transfer Profile.
The application logs a warning when `dataplane.url` or `dataplane.transfer.url` is not HTTPS.

[TODO]: Decide whether to add HTTPS transfer endpoints and HTTPS-only address validation.

### Behavior

Exactly two static backend endpoints are served by the same server. They are advertised relative to
`dataplane.transfer.url`, which defaults to `dataplane.url`:

- `GET <transfer-base>/transfer/pull` returns the
  [stand-in pull response body](../../docs/stand-in-backend.md#pull-response-body) as `application/json`.
- `POST <transfer-base>/transfer/push` consumes any request body and returns HTTP 200 with an empty body.
  As push provider, the backend sends the same JSON body with `Content-Type: application/json`.

`OnPrepareAction` returns synchronous **200 / PREPARED**: push advertises the static
sink DataAddress; pull is a no-op. `OnStartAction` accepts a push POST job and returns
synchronous **200 / STARTED**. For pull it sets the static source DataAddress and
returns success without submitting a job. The SDK sets/saves STARTED after the action.
`OnStartedAction` submits a GET/download job for a pull consumer or acknowledges push.
Both acknowledge synchronously without waiting for the transfer. The specification makes the
`dataAddress` of a started notification optional, so a pull consumer also accepts a notification
without one (**200 / STARTED**); having nothing to fetch, it asks the backend to report the transfer
as failed, which leads to an `errored` callback and TERMINATED.

Invalid input is rejected with **HTTP 400**: an unsupported or missing profile, a pull `/start`
carrying a DataAddress (DPS-API-010), a missing, foreign-typed or malformed push address on `/start`,
and an invalid pull address on `/started`. SDK 1.2.1 maps every action failure to HTTP 500 except
JAX-RS `WebApplicationException`s, which it returns unchanged, and its exception mapper cannot be
replaced. The actions therefore return `jakarta.ws.rs.BadRequestException` (see `InvalidRequest`);
other failures, such as a closed backend, remain HTTP 500. No prepared/started
callbacks or asynchronous setup modes are used.

`BackendService` has one worker. Before each HTTP request it sleeps **100 ms** to
simulate backend work. Tests can configure a shorter delay. It POSTs the fixed payload
for push or GETs and discards the downloaded response for pull. It consumes the full
response before reporting success; non-2xx or I/O failures report only error.
`submitFailure` accepts a transfer that cannot run and reports it as an error after the same delay.

In `DataplaneApplication`, `backend.onCompleted` is wired to SDK `notifyCompleted`,
and `backend.onErrored` to SDK `notifyErrored`. Only push providers and pull consumers
submit transfer jobs and originate these callbacks. Transfer and notification failures
are logged. Failed completion notification triggers an error-report attempt, except
when interrupted; interrupts are preserved. Failed error reports are logged, not retried.
An asynchronous failure cannot change an already returned HTTP 200 into an error.

### Timing and concurrency limitations

The sleep is **illustrative backend simulation, not an ordering guarantee or a
conformance solution**. Completion can race the SDK's STARTED save, the synchronous
response, and control-plane processing. Nothing guarantees STARTED arrives before
completion, even if a local test passes. No polling, persistence barriers, or remote
acknowledgment gates repair these races in this deliberately simple demo.

The SDK default in-memory stores are not thread-safe, and serializing backend jobs
does **not** serialize whole SDK read/action/callback/save commands. Use only serialized
demo sessions/jobs, with no concurrent lifecycle commands or retries. Even then, a
background callback can overlap the initiating command; the delay does not eliminate
that risk. STARTED may overwrite a terminal save, or early notification may fail.
A real integration needs explicit sequencing and concurrency handling outside this demo.

## 2. Supported versions and prerequisites

| Component                       | Current baseline or requirement                                                                |
|---------------------------------|------------------------------------------------------------------------------------------------|
| Signaling specification         | `v1.0-RC4`                                                                                     |
| Java SDK                        | `1.2.1`                                                                                        |
| Authorization profiles          | Commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb`; `oauth2_client_credentials`                 |
| JDK                             | Eclipse Temurin Java 21 or higher; compilation targets Java 21                                 |
| Gradle                          | Wrapper distribution `9.5.1`; installed Gradle must satisfy the package baseline               |
| Test framework                  | JUnit Jupiter `5.11.4`; see `build.gradle.kts` for all dependencies                            |
| TCK                             | `v1.3.3`; image `eclipsedataspacetck/dps-tck-runtime:1.3.3`                                    |
| Supported development platforms | Linux and macOS                                                                                |
| Runtime dependencies            | Externally configured OAuth token/JWKS services; a registered peer control plane for callbacks |

Ordinary build and test commands do not require Docker. Conformance execution requires Docker with
the Compose plugin; see [Running the TCK](#running-the-tck). The pinned TCK image is Linux AMD64;
other architectures require compatible emulation.

[TODO]: Select a single supported JDK release for reproducible runs; document tool installation,
proxy/network prerequisites and supported Docker configurations. Pin image digests, wrapper
distribution checksums and dependency verification/locking where appropriate. A versioned
image tag alone is not an immutable image digest. Do not change approved versions without approval.

## 3. Execution entry points

Run all commands in **`examples/java-sdk`**, not the package root.

| Interface | Available command | Inputs and outputs |
| --- | --- | --- |
| Bootstrap | No dedicated task. Gradle resolves dependencies when running `build`. | Requires a supported JDK and access to the wrapper distribution, plugins and Maven dependencies. |
| Build | `./gradlew build` | Compiles, packages and runs non-Docker tests; outputs under `build`. |
| Test | `./gradlew test` | Runs unit and ordinary integration tests. |
| Run locally | Java launch command below, after building | Requires OAuth configuration; starts the application in the foreground. No Gradle `run` task exists yet. |
| Conformance | `./tck/run-tck.sh` | Requires Docker with Compose; runs the full pinned TCK against the example in Docker Compose and removes the environment. See [Running the TCK](#running-the-tck). |
| Clean | `./gradlew clean` | Deletes module build artifacts and reports; does not stop services. |

Unit tests only:

```text
./gradlew test --tests "*ActionTest"
```

Ordinary integration tests only:

```text
./gradlew test --tests "*OAuthIntegrationTest" --tests "*BackendIntegrationTest" --tests "*TransferIntegrationTest"
```

Start the application in the foreground after building:

```bash
java -jar build/libs/Example-Java-SDK-Dataplane-all.jar
```

[TODO]: Add a foreground Gradle `run` entry point if desired. Bootstrap should reuse
Gradle resolution rather than introduce a second dependency-installation mechanism.

### Test suites

`test` and `build` discover all JUnit Jupiter tests, without contacting Docker.
`syntheticTest` remains only a
compatibility alias for `test`; the old main-based harness is removed.

- `OnPrepareActionTest`, `OnStartActionTest`, `OnStartedActionTest`,
  `OnCompletedActionTest`, and `OnTerminateActionTest` are isolated unit tests.
  Mockito mocks the final backend without HTTP or worker threads; no production
  interface redesign is needed. Tests cover addresses, exact jobs, failures, no
  unintended work, and the current completed/terminate no-ops.
- `OAuthIntegrationTest` exercises real SDK controllers with generated signed JWTs,
  local JWKS/token endpoints, fail-fast configuration, registration metadata, and
  outbound **peer** client credentials and callback identities. Missing, malformed,
  unsigned, invalid-signature, subject-less, expired and unknown-CP tokens are rejected.
  Tests also expose the SDK's missing scheme validation: an intact JWT prefixed with
  `Digest ` is accepted. This is a limitation, not Bearer enforcement.
- `BackendIntegrationTest` checks actual static routes, HTTP methods/payloads,
  whole-response consumption, truncated/non-2xx failures, submitted failures, listener
  recovery, and shutdown draining/rejection.
- `SignalingStatusIntegrationTest` checks HTTP status codes through the real SDK controllers:
  400 for invalid input without persisting or changing flows, 500 for an unavailable backend,
  and a pull `/started` without DataAddress that returns 200 and then terminates via `errored`.
- `TransferIntegrationTest` runs two data planes with unmodified SDK controllers,
  actual stand-in pull/push endpoints and real OAuth. A serialized test-only CP relay forwards
  terminal notifications. Push/pull assert STARTED, addresses, the actually received body
  compared as parsed JSON, and both peers' persisted COMPLETED states; failures terminate instead.
  Pull uses an optional backend response-handler constructor to observe downloaded
  bytes through EOF; existing constructors still discard the complete response.

Test dependencies are JUnit BOM/Jupiter 5.11.4, Platform launcher 1.11.4, Mockito
5.14.2. Nimbus 10.10 remains the SDK runtime dependency exposed to test compilation.
Reports: `examples/java-sdk/build/reports/tests/test` and
`examples/java-sdk/build/test-results/test` (generated, removed by `clean`).
Bounded latch gates serialize test acceptance and callbacks, not production behavior.
Tests do **not** prove production STARTED/completion ordering, concurrent lifecycle
safety, full JWT claim validation, external-provider integration, or TCK conformance.

## 4. Configuration and credentials

Configuration comes from the file selected by `WORKSHOP_DATAPLANE_CONFIG` or the
`workshop.dataplane.config` JVM property, then environment-variable fallback. File values take
precedence; dotted property names map to uppercase environment names with dots replaced by
underscores. Arbitrary `-Ddataplane.*` JVM properties are not read.

| Environment variable | Meaning / default |
| --- | --- |
| `DATAPLANE_ID` | Local ID; default `workshop-test-dataplane` |
| `DATAPLANE_API_PORT` | Listener port; default `8888` |
| `DATAPLANE_API_PATH` | Context path; default `/api` |
| `DATAPLANE_URL` | Advertised base URL including context; default `http://localhost:<port><path>` |
| `DATAPLANE_TRANSFER_URL` | Advertised base URL of the stand-in transfer endpoints (`/transfer/pull`, `/transfer/push`); must route to this server; default `DATAPLANE_URL` |
| `DATAPLANE_CONTROLPLANE_URL` | Optional outbound registration URL |
| `DATAPLANE_OAUTH2_JWKS_URI` | Required trusted keys for incoming control-plane JWTs |
| `DATAPLANE_OAUTH2_TOKEN_ENDPOINT` | Required token endpoint advertised in the local profile |
| `DATAPLANE_OAUTH2_CLIENT_ID` | Required advertised client ID |
| `DATAPLANE_OAUTH2_CLIENT_SECRET` | Required advertised client secret; supply externally |
| `DATAPLANE_OAUTH2_ADVERTISED_JWKS_URI` | Required advertised keys for tokens issued by the data-plane party |

There are no default credentials or mock fallback. Incoming token `sub` must match the
registered `controlplaneId`; callback token `sub` must match the data-plane ID.
Local advertised credentials and registered peer callback credentials are distinct.
Read the two subsections below before starting services.

### Required OAuth configuration

OAuth is always enabled. **There is no mock fallback or default credential.** Set all
five values before launching; missing/blank values fail before backend/server startup
with a message naming the required property/environment variable.

| Property | Environment variable | Purpose |
| --- | --- | --- |
| `dataplane.oauth2.jwks.uri` | `DATAPLANE_OAUTH2_JWKS_URI` | Trusted JWKS for **incoming control-plane JWT verification**, passed to the SDK constructor. |
| `dataplane.oauth2.token.endpoint` | `DATAPLANE_OAUTH2_TOKEN_ENDPOINT` | Token endpoint advertised in the local data-plane registration. |
| `dataplane.oauth2.client.id` | `DATAPLANE_OAUTH2_CLIENT_ID` | Client ID advertised in that local profile. |
| `dataplane.oauth2.client.secret` | `DATAPLANE_OAUTH2_CLIENT_SECRET` | Client secret advertised in that local profile; supply externally, never commit or log it. |
| `dataplane.oauth2.advertised.jwks.uri` | `DATAPLANE_OAUTH2_ADVERTISED_JWKS_URI` | Public keys for tokens issued by the **data-plane party**, advertised as profile `jwksUri`. |

The pinned profile makes `jwksUri` optional, but this demo deliberately requires
explicit inbound and advertised JWKS configuration. They can be identical only if
the same trusted key set genuinely covers both parties; no implicit reuse occurs.
Inline `jwks` is not configured. These URLs must be absolute HTTPS URLs without
user info/fragments. Explicit loopback HTTP (`localhost`, `127.0.0.1`, `[::1]`)
is allowed with a warning solely for local development/tests. This is not an HTTPS
conformance exception. No authorization server is deployed by this example; obtain
endpoints, client registrations, keys and identity mappings from your chosen provider.

### Registration, tokens and credential direction

`Dataplane.Builder.authorizationProfile(...)` stores the **local advertised** profile;
SDK `registerOn` sends it as `authorization` to
`<DATAPLANE_CONTROLPLANE_URL>/dataplanes`. This does **not** register the control plane
locally, or supply credentials for callbacks. That registration PUT has no OAuth
header in SDK 1.2.1. Protect bootstrap networking and the credential-bearing payload.

Register the **peer control plane** separately with `PUT <dataplane.url>/v1/controlplanes/`.
Its JSON must contain `controlplaneId`, `endpoint` (callback signaling base URL), and
an `authorization` object with `type: "oauth2_client_credentials"`, `tokenEndpoint`,
`clientId`, `clientSecret`, and the peer's signing `jwksUri`. These are **peer-owned**
bootstrap values, not a copy of the local configuration. For callbacks the SDK reads
that peer profile and POSTs `grant_type=client_credentials`, `client_id` and
`client_secret` as URL-encoded form fields to its `tokenEndpoint`, then sends
`Authorization: Bearer <access_token>`. It does not use the locally advertised
credentials. Peer `jwksUri` does not reconfigure the constructor's inbound trust;
configure `DATAPLANE_OAUTH2_JWKS_URI` out of band to trust the calling control plane.

For a control-plane request, obtain a token using the provider's agreed client
mapping. If the advertised local credentials are provisioned for that caller, the
following request (requires `curl` and `jq`) uses them (after setting the variables above):

```bash
TOKEN=$(curl -sS -X POST "$DATAPLANE_OAUTH2_TOKEN_ENDPOINT" \
  --data-urlencode grant_type=client_credentials \
  --data-urlencode "client_id=$DATAPLANE_OAUTH2_CLIENT_ID" \
  --data-urlencode "client_secret=$DATAPLANE_OAUTH2_CLIENT_SECRET" | jq -r .access_token)
```

Send `Authorization: Bearer $TOKEN` on signaling calls, especially `POST <dataplane.url>/v1/dataflows/prepare`
and `/start`. SDK responses for a missing/invalid header on those two routes are
HTTP **401**, not a mocked caller. The token must be a signed JWT, not an opaque
token. Configure its **`sub` to equal the registered `controlplaneId` exactly**;
an OAuth client ID or provider service-account UUID is not automatically that ID.
The fixture uses `controlplane`. For data-plane callbacks, `sub` must instead equal
`dataplaneId` (`DATAPLANE_ID`). The pinned profile requires `iss`, `sub`, `aud`
(target plane ID), `iat`, `exp`, and SHOULD include `jti`. Map both calling
identities at the provider; the SDK sends no audience/scope parameter or claim rewrite.

[TODO]: Provide a credential-free configuration template and exact provisioning/bootstrap steps
for one selected development OAuth provider. Keep real credentials and TCK bearer tokens out of
source control, logs and published results.

## 5. Ports, networking and readiness

Default application routes are rooted at `http://localhost:8888/api`.
The TCK container listens on `8083`; see [Running the TCK](#running-the-tck) for how the SUT and the
TCK reach each other.
Advertised backend addresses must also be reachable from their callers.

Startup logs `Data plane started. Listening on port ...`. A basic HTTP probe is
`GET <dataplane.transfer.url>/transfer/pull`, which should return HTTP 200 and the
[stand-in pull response body](../../docs/stand-in-backend.md#pull-response-body). This proves HTTP/backend reachability, **not** OAuth readiness,
peer registration, callback reachability or conformance.

[TODO]: Document exact probes, timeouts and expected responses for OAuth/JWKS availability,
peer registration and callbacks. Define when a complete local environment is ready, not merely
when its JVM is running. Document TLS termination; setting an HTTPS advertised URL does not
configure TLS in the embedded server.

## 6. Conformance execution and evidence

Conformance runs use the pinned TCK image `eclipsedataspacetck/dps-tck-runtime:1.3.3` in
[Docker mode](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/README.md#docker-mode). All TCK-related
files live in two places:

- [`../../tck`](../../tck/README.md): the shared, implementation-independent part. It holds the TCK Compose service,
  the runner script and the result evaluation, and documents the contract for other implementations.
- [`tck`](tck): this example's part. [`compose.yaml`](tck/compose.yaml) defines the SUT, a mock OAuth server and a
  one-shot `setup` service. [`setup.sh`](tck/setup.sh) registers the TCK and writes its configuration.
  [`run-tck.sh`](tck/run-tck.sh) builds the example and calls the shared runner.

All 28 pinned data-plane scenarios run without exclusions. The run has been executed locally: 8 of 28 scenarios pass
(see [Recorded TCK result](#recorded-tck-result)). Asynchronous variants, suspension/resumption and HTTP-profile
security/renewal remain unsupported; applicable failures must not be filtered out to obtain a pass.

| Artifact | Module-relative location |
| --- | --- |
| Ordinary JUnit HTML reports | `build/reports/tests/test` |
| Ordinary JUnit XML results | `build/test-results/test` |
| Per-scenario TCK summary | `build/reports/tck/summary.txt` |
| Full TCK output | `build/reports/tck/tck-output.log` |
| Logs of the other Compose services | `build/reports/tck/sut.log`, `oauth.log`, `setup.log` |

The runner redacts JWT-shaped strings and `Bearer` values in all logs, but they remain local development
artifacts: they are overwritten by the next run or `clean` and are not committed. The reviewed result is recorded
in [Recorded TCK result](#recorded-tck-result), following the rule in
[AGENTS.md](../../AGENTS.md#recording-conformance-results); [`../../tck/scenario-map.md`](../../tck/scenario-map.md)
relates the scenarios to requirement IDs.

### Running the TCK

Prerequisites: Docker with the Compose plugin and access to the pinned images. The published TCK `1.3.3` tag provides
Linux AMD64 only; ARM machines need working AMD64 emulation. From `examples/java-sdk`:

```bash
./tck/run-tck.sh
```

The script builds the shadow jar and runs `../../tck/run-tck.sh tck/compose.yaml`, which:

1. Runs `docker compose run --build --rm --use-aliases tck`. Compose starts the dependencies first and starts the
   TCK only after `setup` has completed successfully.
2. Streams the TCK output and stores it, redacted, as `tck-output.log`. Stores the logs of the other services.
3. Evaluates the result with [`evaluate-tck.sh`](../../tck/evaluate-tck.sh), writes and prints `summary.txt`, and
   removes all containers, the network and the configuration volume, also on failure or interrupt.

The script exits 0 only if all 28 scenarios pass. The pinned TCK process exits 0 even when scenarios fail (see its
[CLI](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/DpsTckSuite.java)),
so the evaluation requires exit code 0, `Test run complete`, no failure section, and **exactly one successful result
for each of the 28 pinned IDs**. `summary.txt` lists every scenario as PASSED, FAILED, ABORTED or NOT_REPORTED, with
the first line of the failure reason. `tck-output.log` has the failure details and stack traces, and `sut.log` shows
the SUT side, such as backend transfer errors.

**Compose environment.** All services are local, synthetic development fixtures, not production components:

| Service | Defined in | Role |
| --- | --- | --- |
| `sut` | `tck/compose.yaml` | This example, built from `build/libs/Example-Java-SDK-Dataplane-all.jar` on `eclipse-temurin:21-jre`. |
| `oauth` | `tck/compose.yaml` | [mock-oauth2-server](https://github.com/navikt/mock-oauth2-server) `7.0.2`, not part of the pinned baseline. Issues JWTs via client credentials with `sub` equal to the requested `client_id`, and accepts any secret. |
| `setup` | `tck/compose.yaml` | Runs [`tck/setup.sh`](tck/setup.sh) once in the TCK image, which already contains `sh` and `curl`. |
| `tck` | `../../tck/compose.yaml` | The pinned TCK, reachable as `tck` on the Compose network. |

The services reach each other by Compose names, so no host bridge address is involved:

| Direction | URL | Configured by |
| --- | --- | --- |
| TCK to SUT signaling API | `http://sut:8888/api/v1` | `dataspacetck.dps.dataplane.url` (written by `setup`) |
| TCK to SUT transfer endpoints | `http://sut:8888/api/transfer/...` | `DATAPLANE_TRANSFER_URL` |
| SUT to TCK callback server (control plane) | `http://tck:8083` | `DATASPACETCK_CALLBACK_ADDRESS` (shared compose file) and the registered `endpoint` |
| SUT to mock OAuth server | `http://localhost:8080/default/...` | `DATAPLANE_OAUTH2_*` and the registered `tokenEndpoint` |

The OAuth server shares the SUT's network namespace (`network_mode: service:sut`). The SUT therefore reaches it via
loopback, and the example's rule that non-loopback OAuth URLs must use HTTPS stays unchanged. Other containers
reach the OAuth server as `sut:8080`.

**What `setup` does, and why.**

1. Waits until the OAuth JWKS and the SUT's `/api/transfer/pull` respond.
2. Registers the TCK as control plane at `PUT http://sut:8888/api/v1/controlplanes/` (a Java SDK endpoint, not
   defined by the specification). The SDK accepts incoming signaling only from registered control planes and sends
   callbacks to the registered `endpoint`. The registration says: control plane `tck-control-plane` is reached at
   `http://tck:8083`, and the SUT obtains callback tokens from the mock server as client `workshop-test-dataplane`.
3. Obtains the token the TCK sends. The TCK does not fetch tokens; it sends the configured `Authorization` value
   unchanged on every signaling request. The SUT verifies the token against its JWKS and uses `sub` as the caller
   ID, so `sub` must equal the registered `controlplaneId`. Requesting the token as client `tck-control-plane`
   achieves that. The token is valid for one hour; a suite run takes about 30 seconds.
4. Writes `/etc/tck/config.properties` to the `tck-config` volume, which the TCK mounts read-only.

| Property | Value | Source |
| --- | --- | --- |
| `dataspacetck.dps.dataplane.url` | `http://sut:8888/api/v1` | SUT host + `DATAPLANE_API_PORT` (default 8888) + `DATAPLANE_API_PATH` (default `/api`) + `/v1`, where the SDK controllers are mounted. The TCK appends `/dataflows/...`; do not include it. |
| `dataspacetck.dps.dataplane.authorization` | `Bearer <token>` | The full header value from step 3. |
| `dataspacetck.dps.dataplane.provider.id` | `workshop-test-dataplane` | Sent by the TCK as `participantId`. The example does not check it. |
| `dataspacetck.dps.dataplane.counterparty.id` | `tck-counterparty` | Sent by the TCK as `counterPartyId`. The TCK default; the example does not check it. |

The shared compose file sets everything else as `DATASPACETCK_*` environment variables, which take precedence over
the file: the data-plane test package, `local.connector=false`, listener `0.0.0.0:8083`, the callback address
`http://tck:8083` and `ansi=false`. This guarantees that the full suite runs. Per-scenario parameters of the pinned
tests (`DP_<class>_<NN>_<NN>_AGREEMENTID`, `_DATASETID`, `_PROFILE`) can be added to the file in `setup.sh`; none are
needed for this example.

**Options** (environment variables of `./tck/run-tck.sh`):

| Variable | Default | Effect |
| --- | --- | --- |
| `TCK_WAIT` | `15` | Seconds the TCK waits for expected states and callbacks. |
| `TCK_DEBUG` | `false` | Verbose TCK logging. |
| `KEEP_TCK_ENV` | unset | `1` keeps the environment after the run for inspection; the script prints the command to remove it. |
| `SUT_HOST_PORT`, `OAUTH_HOST_PORT` | `8888`, `8090` | Host ports on `127.0.0.1` for inspecting the SUT and the OAuth server. The TCK does not use them. |
| `TCK_REPORTS` | `build/reports/tck` | Report directory. |

Because the Compose project is named `dps-tck-java-sdk` and the host ports are fixed per run, run only one TCK
run per Docker host at a time. Verified on Linux on 2026-11-30; Docker Desktop (macOS) should behave the same but is
untested.

**Troubleshooting**

| Symptom | Likely cause |
| --- | --- |
| `service "setup" didn't complete successfully` | See `build/reports/tck/setup.log` and `sut.log`: the SUT or OAuth server did not start, or the registration failed. |
| `Bind for 127.0.0.1:8888 failed: port is already allocated` | A local SUT is running. Stop it, or set `SUT_HOST_PORT`/`OAUTH_HOST_PORT`. |
| Every scenario fails with HTTP 401 or 403 | The token's `sub` differs from the registered `controlplaneId`. |
| Callback-related scenarios time out | The registered `endpoint` is not `http://tck:8083`, or the SUT cannot obtain callback tokens (see `sut.log`). |

#### Running against a SUT outside Compose

To test a SUT started separately, for example from an IDE, run the TCK image directly and evaluate its output with
the shared script. All configuration is passed as environment variables, so no credential file is needed. The
following reproduces the [recorded result](#recorded-tck-result) on Linux. Run all commands from
`examples/java-sdk`; use two terminals, because the SUT runs in the foreground.

The SUT runs on the host and the TCK in a container, so both need one shared address. On Linux this is the `docker0`
bridge address of the host, usually `172.17.0.1` (check with `ip -4 addr show docker0`). Docker Desktop needs a
different address.

**Step 1: Start the mock OAuth server.**

```bash
docker run -d --rm --name tck-verify-oauth -p 127.0.0.1:8090:8080 ghcr.io/navikt/mock-oauth2-server:7.0.2
until curl -sf -o /dev/null http://localhost:8090/default/jwks; do sleep 1; done   # wait until ready
```

**Step 2: Start the SUT (terminal 1).** The five OAuth variables are mandatory (see
[Required OAuth configuration](#required-oauth-configuration)); loopback HTTP is accepted with a warning.
`DATAPLANE_TRANSFER_URL` makes the advertised transfer addresses reachable from the TCK container.

```bash
./gradlew shadowJar
export DATAPLANE_ID=workshop-test-dataplane
export DATAPLANE_TRANSFER_URL=http://172.17.0.1:8888/api
export DATAPLANE_OAUTH2_JWKS_URI=http://localhost:8090/default/jwks
export DATAPLANE_OAUTH2_TOKEN_ENDPOINT=http://localhost:8090/default/token
export DATAPLANE_OAUTH2_CLIENT_ID=workshop-test-dataplane
export DATAPLANE_OAUTH2_CLIENT_SECRET=synthetic-local-secret
export DATAPLANE_OAUTH2_ADVERTISED_JWKS_URI=http://localhost:8090/default/jwks
java -jar build/libs/Example-Java-SDK-Dataplane-all.jar
```

**Step 3: Register the TCK and obtain its token (terminal 2).** Same as `setup` steps 2 and 3, with host addresses.
The SDK's default stores are in memory: repeat the registration after every SUT restart.

```bash
curl -s -o /dev/null -w '%{http_code}\n' http://172.17.0.1:8888/api/transfer/pull   # expect 200
curl -sS -o /dev/null -w '%{http_code}\n' -X PUT http://localhost:8888/api/v1/controlplanes/ \
  -H 'Content-Type: application/json' -d '{
    "controlplaneId": "tck-control-plane",
    "endpoint": "http://172.17.0.1:8083",
    "authorization": {
      "type": "oauth2_client_credentials",
      "tokenEndpoint": "http://localhost:8090/default/token",
      "clientId": "workshop-test-dataplane",
      "clientSecret": "synthetic-local-secret",
      "jwksUri": "http://localhost:8090/default/jwks"
    }
  }'   # expect 200
TOKEN=$(curl -sS -X POST http://localhost:8090/default/token \
  --data-urlencode grant_type=client_credentials \
  --data-urlencode client_id=tck-control-plane \
  --data-urlencode client_secret=synthetic \
  --data-urlencode scope=dps | jq -r .access_token)
```

**Step 4: Run the TCK and evaluate the result.** The environment variables match those of the shared compose file
and the properties written by `setup`, with the shared address instead of Compose names. The TCK listens on 8083,
published on the host so that the SUT can reach the registered callback `endpoint`.

```bash
mkdir -p build/reports/tck
docker run --rm -p 8083:8083 \
  -e DATASPACETCK_TEST_PACKAGE=org.eclipse.dataspacetck.dps.verification.dataplane \
  -e DATASPACETCK_DPS_LOCAL_CONNECTOR=false \
  -e DATASPACETCK_HOST=0.0.0.0 -e DATASPACETCK_PORT=8083 -e DATASPACETCK_ANSI=false \
  -e DATASPACETCK_CALLBACK_ADDRESS=http://172.17.0.1:8083 \
  -e DATASPACETCK_DPS_DATAPLANE_URL=http://172.17.0.1:8888/api/v1 \
  -e DATASPACETCK_DPS_DATAPLANE_AUTHORIZATION="Bearer $TOKEN" \
  -e DATASPACETCK_DPS_DATAPLANE_PROVIDER_ID=workshop-test-dataplane \
  -e DATASPACETCK_DPS_DATAPLANE_COUNTERPARTY_ID=tck-counterparty \
  eclipsedataspacetck/dps-tck-runtime:1.3.3 > build/reports/tck/tck-output.log 2>&1
../../tck/evaluate-tck.sh build/reports/tck/tck-output.log
```

This output is not redacted; review it before sharing.

**Step 5: Clean up.** Stop the SUT with Ctrl+C in terminal 1, then run `docker stop tck-verify-oauth`.

| Symptom | Likely cause |
| --- | --- |
| Connection refused or timeouts to `172.17.0.1:8888` | Different bridge address, or a host firewall blocks the Docker bridge. Check the probe in step 3. |
| `docker run` fails because port 8083 is in use | Choose another host port, and use it in the `-p` mapping, `DATASPACETCK_CALLBACK_ADDRESS` and the registered `endpoint`. |
| Every scenario fails with HTTP 401 or 403 | Token expired, or the SUT was restarted without registering again. |

#### Recorded TCK result

| Field | Value |
| --- | --- |
| Date | 2026-11-30 |
| Platform | Linux x86_64, Docker with Compose |
| Versions | Java SDK `v1.2.1`, TCK image `eclipsedataspacetck/dps-tck-runtime:1.3.3`, `ghcr.io/navikt/mock-oauth2-server:7.0.2` |
| Execution | `./tck/run-tck.sh`; equally with [a SUT outside Compose](#running-against-a-sut-outside-compose) |
| Non-default TCK parameters | None |
| Result | **8 of 28** passed |

The run followed changes that accept pull started notifications without DataAddress and return HTTP 400 for invalid
input (an earlier run the same day passed 6). Failures are documented gaps, not filtered out. Causes marked *inferred*
come from reading the code, because SDK 1.2.1 returns failed actions as an HTML error response without logging the
cause. Classifications follow [AGENTS.md](../../AGENTS.md#recording-conformance-results).

| Scenarios | Result | Classification | Cause |
| --- | --- | --- | --- |
| `DP_P_PULL` 01-01, 01-02; `DP_C_PULL` 01-01, 01-02; `DP_C_PUSH` 01-01, 01-02, 03-01; `DP_C_HTTP_PULL` 01-01 | Passed | | |
| `DP_P_PULL`, `DP_P_PUSH`, `DP_C_PULL`, `DP_C_PUSH` 04-01 | Failed | Unsupported optional feature | Asynchronous prepare/start (202 + PREPARING/STARTING, DPS-STM-010 MAY) is not implemented; the example is synchronous-only. |
| `DP_P_PULL`, `DP_C_PULL`, `DP_C_PUSH` 02-01, 02-02 | Failed | Implementation defect | HTTP 500 on `/suspend`: no `onSuspend` handler (suspension/resumption is not implemented). |
| `DP_C_PULL` 03-01 | Failed | TCK/specification conflict | Timeout waiting for the `completed` callback. The TCK sends no `dataAddress` and expects the consumer to complete the pull transfer anyway; the example deliberately treats a pull without source address as failed and sends `errored` instead (the TCK answers it with 404, so the flow stays STARTED). The specification does not define what a consumer transfers without a source address; this is an open conflict between the TCK and the example's design. |
| `DP_P_PUSH` 01-01, 01-02, 02-01, 02-02, 03-01 | Failed | TCK/specification conflict | HTTP 400 on `/start`: the TCK's push start address does not conform to the HTTP profile, so the example rejects it by design. See [Provider push and the TCK](#provider-push-and-the-tck). |
| `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 | Failed | Implementation defect | `authType must be bearer`: token-protected HTTPS pull addresses and token renewal are not implemented. |
| `DP_C_HTTP_PULL` 02-01 | Failed | Implementation defect | The consumer does not reject an http-pull DataAddress without token-renewal properties. |

Missing handlers (suspension) still produce HTTP 500.

#### Provider push and the TCK

The base push scenarios (`DP_P_PUSH`) cannot pass against an HTTP-profile data plane with TCK `1.3.3`.
This is a known gap in TCK coverage, not a defect in the example:

- In the `/start` DataAddress, the TCK hardcodes endpointType `https://w3id.org/idsa/v4.1/HTTP` and uses its
  plain-HTTP callback root as the `endpoint`. Only the `profile` value is configurable (for example
  `DP_P_PUSH_01_01_PROFILE`); the DataAddress is not.
- The [HTTP profile](https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/profiles/http.md#endpoint-type-and-dataaddress)
  requires endpointType `https://w3id.org/dspace-sig/profile/http-push` for push transfers. The example therefore
  rejects the TCK's address with HTTP 400. Accepting the IDSA type only to pass the TCK would be a workaround that
  agents building on this example should not copy, so it is deliberately not supported.
- The TCK's HTTP-profile scenarios (`DP_P_HTTP_PULL`, `DP_C_HTTP_PULL`) cover pull only. HTTP push scenarios do not
  exist in `1.3.3` or on the TCK's `main` branch as of 2026-11-30; see the open issue
  [dps-tck#51](https://github.com/eclipse-dataspacetck/dps-tck/issues/51).

Until then, provider push has **no TCK evidence**. Local evidence is `OnStartActionTest` (address validation and
push jobs), `SignalingStatusIntegrationTest` (HTTP 400 for foreign endpoint types) and `TransferIntegrationTest`
(end-to-end push between two data planes); it does not replace TCK results. `DP_P_PUSH` 04-01 additionally
requires asynchronous startup, which is not implemented. Consumer push (`DP_C_PUSH`) is unaffected, because there
the data plane under test supplies the address. Re-evaluate when a TCK release with HTTP push scenarios is adopted
as an approved baseline upgrade.
Even a future passing suite would not by itself establish production readiness or full RC4/profile conformance.

## 7. Failure reporting and exit behavior

Build/test tasks fail with a nonzero exit status on failure. `./tck/run-tck.sh` exits nonzero
when Docker, setup or any scenario result prevents success.
Application configuration/startup failures are surfaced; background transfer/callback failures
are logged and do not retroactively change an already successful startup command.

| Failure category | Examples | Interpretation |
| --- | --- | --- |
| Environment/dependency | Docker unavailable; image download fails; OAuth service unreachable | No conformance conclusion |
| Harness/configuration | `setup` fails; wrong advertised address; SUT not ready | Correct setup before interpreting scenario outcomes |
| Implementation/scenario | TCK reaches the SUT and a protocol assertion fails | Investigate and retain the failing scenario evidence |

[TODO]: Standardize diagnostic category labels and any script exit codes. Ensure launch scripts
propagate child-process failures. Document current registration-failure behavior and distinguish
HTTP readiness from successful registration; do not promise every operational error exits the JVM.

## 8. Shutdown and cleanup

Quiesce callers, then interrupt the foreground application with Ctrl+C. Its shutdown hook drains
accepted backend jobs before stopping Jetty. External OAuth/control-plane services must be stopped
separately. `./tck/run-tck.sh` removes its whole Compose environment.

The SDK stores and job queue are in memory: stopping the application loses their contents.
`./gradlew clean` removes generated module artifacts, not external services or Docker images.

[TODO]: Add exact external-service shutdown commands once those services are standardized.
Document recovery from a stalled shutdown: backend body reads and SDK callbacks can block,
so graceful shutdown currently has no guaranteed overall duration.

## 9. Platform and implementation limitations

Linux/macOS are the declared supported platforms; Windows development and Docker conformance
are not supported.

Static backend endpoints are unprotected, SDK JWT enforcement is incomplete, and the short
backend delay does not guarantee STARTED/completion ordering. No durable queue, concurrent lifecycle
safety, suspension handling or production security is provided. Read the accepted limitations
below before interpreting any result.

### Accepted SDK authorization limitations

SDK 1.2.1 verifies signatures against its constructor JWKS and requires `sub`;
Nimbus's default temporal checks reject expired tokens with its default clock skew.
It does **not** enforce all pinned-profile claims: no explicit expected issuer,
audience or required `iat`/`exp` checks, replay protection, or strict Bearer-prefix
validation. This incomplete enforcement is user-accepted for now, not conformance.
No application claim validator or authorization framework has been added.

The unmodified SDK controller authenticates **prepare/start only**. Status,
started/completed, suspend/resume/terminate and control-plane registration/deletion
are not authenticated by this integration. Protect them externally; do not expose
this demo to untrusted callers. SDK token acquisition does not validate HTTP status
or `token_type`; a failed token lookup can lead the SDK callback path to send a request
without Authorization. Peers must reject unauthenticated callbacks. This SDK behavior
is not patched here, and callback/claim failure coverage is not full conformance evidence.

### Other limitations

Jobs and callbacks share one worker, with no durable queue, restart recovery, callback
retry, or cancellation on termination. Quiesce callers before shutdown; closing drains
accepted jobs before stopping the HTTP server. HTTP connection/request timeouts do not
bound stalled response-body consumption, and SDK callback HTTP has no normal-operation
timeout. A stalled backend or control plane can block later jobs and shutdown.

Suspension/resumption backend behavior and production security are **unsupported**.
OAuth integration does not provide production security. Static backend endpoints are shared,
unprotected, and have no per-flow lifecycle or credentials. HTTP DataAddresses use the
HTTP profile's `http-push`/`http-pull` endpoint types; endpoint authorization properties are not applied.
Do not expose the server to untrusted callers. The default plain HTTP signaling URL
is development-only; RC4 requires HTTPS.

The SDK's asynchronous prepare/start responses omit RC4's relative `Location` header;
this demo does not select those modes and does not patch the SDK gap. Status remains
available at `/v1/dataflows/<id>/status`.

The TCK passes 8 of 28 scenarios (see [Recorded TCK result](#recorded-tck-result)); no EDC/DSP integration was run. See [docs/requirements-ledger.md](docs/requirements-ledger.md)
for demo evidence and coverage gaps, and
[the requirements map](../../docs/requirements-map.md) for unresolved protocol questions.
