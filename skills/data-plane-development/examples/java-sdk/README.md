# Java SDK example

The instructional example in `examples/java-sdk` uses Java 21+ and the pinned Eclipse
Dataplane SDK **1.3.0**. It transfers only the fixed JSON body of its [stand-in backend](#stand-in-backend); dataset IDs
do not select real data. It is a synthetic development fixture, not a production data plane or control plane, and does
**not** claim DPS conformance; its ledger lists the [missing requirements](docs/requirements-ledger.md#conformance).

The application registers the **unmodified SDK `DataPlaneSignalingApiController`** and uses **only the SDK default
in-memory stores**. There are no store wrappers, persistence gates, custom signaling controllers, or lifecycle
coordination framework. Signaling authorization uses SDK **`Oauth2ClientCredentialsAuthorization`**, not a mock.
The example uses the `oauth2_client_credentials` profile of
[profiles commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb`](https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/authorization-profiles.md#oauth-2-client-credentials-grant),
chosen because it is commonly used; authorization profiles are optional, and other implementations may choose
another. Signaling remains pinned to `v1.0-RC4`.

This guide is the module's execution contract: architecture, commands, prerequisites, configuration, readiness,
conformance evidence and failure handling.

## 1. Scope and architecture

- Unmodified SDK signaling and registration controllers; SDK default in-memory stores.
- SDK actions delegate HTTP transfer jobs to `BackendService`.
- `TransferController` serves the [stand-in backend](#stand-in-backend) endpoints
  `GET /transfer/pull` and `POST /transfer/push`; both push and pull are implemented in both roles.
- Preparation/startup are synchronous; transfer execution and completion callbacks run in the background.
- OAuth client credentials protect the SDK's signaling routes.

```mermaid
flowchart LR
    subgraph external["Outside the data plane"]
        CP["Control plane<br/>(TCK, test CP fixture)"]
        OAuth["OAuth server<br/>(token endpoint, JWKS)"]
        Peer["Peer data plane<br/>(TransferController)"]
    end
    subgraph signaling["Signaling: unmodified SDK"]
        Controllers["DataPlaneSignalingApiController<br/>DataPlaneRegistrationApiController"]
        Dataplane["Dataplane<br/>(in-memory stores)"]
    end
    subgraph application["Application"]
        Actions["On*Action"]
        App["DataplaneApplication<br/>(wiring, callbacks)"]
    end
    subgraph backend["Backend execution"]
        Backend["BackendService"]
        Transfer["TransferController"]
    end
    CP -- "signaling requests" --> Controllers
    Controllers --> Dataplane
    Dataplane --> Actions
    Actions -- "transfer jobs" --> Backend
    Backend -- "push POST / pull GET" --> Peer
    Backend -- "completed / errored" --> App
    App --> Dataplane
    Dataplane -- "callbacks, registration" --> CP
    Dataplane -. "JWKS, client token" .-> OAuth
```

Source paths are relative to `src/main/java/org/eclipse/dataspacehub/example/dataplane` and
`src/test/java/org/eclipse/dataspacehub/example/dataplane`:

| Area | Classes | Responsibility |
| --- | --- | --- |
| Wiring | `DataplaneApplication` | Configures the SDK `Dataplane` (OAuth, profiles, actions), registers controllers, forwards backend completion and errors to `OutcomeReporter`, and optionally registers at a control plane. |
| Signaling actions | `logic/OnPrepareAction`, `OnStartAction`, `OnStartedAction`, `OnCompletedAction`, `OnTerminateAction`; `InvalidRequest`, `EndpointTypes`, `FlowStateLookup`, `OutcomeReporter` | Application-owned part of each signaling message: validate DataAddresses, return the sink or source address, submit and cancel transfer jobs, and report backend results. Invalid input becomes HTTP 400; requests that conflict with the stored flow become HTTP 409. |
| Backend execution | `backend/BackendService`, `api/TransferController` | Runs push and pull HTTP transfers against the [stand-in backend](#stand-in-backend) and serves its endpoints. Independent of the SDK. |
| Configuration | `config/ConfigProvider`, `PropertiesReader`, `OAuthConfiguration`, `TlsConfiguration`, `HttpsRequirement` | Reads properties and environment variables; validates the OAuth, TLS and HTTPS-address configuration. |
| HTTP server | `server/JettyManager`, `ObjectMapperProvider` | Hosts the SDK controllers and `TransferController` in Jetty/Jersey, over HTTP or, if configured, HTTPS. |
| Unit tests | `logic/*ActionTest`, `ActionTestSupport`; `config/ConfigurationTest` | Actions and configuration validation in isolation. |
| Integration tests | `SignalingStatusIntegrationTest`, `OAuthIntegrationTest`, `TransferIntegrationTest`, `HttpsIntegrationTest` | Real SDK and HTTP server; see [Test suites](#test-suites). |
| Development fixtures | `fixtures/SinglePlaneFixture` | Test-only control plane with a synthetic OAuth authority, shared by the signaling, OAuth and transfer tests. Not a production component. |
| TCK | [`tck`](tck) | Compose environment for the pinned TCK; see [Conformance execution and evidence](#6-conformance-execution-and-evidence). |

Per-requirement SDK support, implementation references, and evidence for this example are tracked in
[docs/requirements-ledger.md](docs/requirements-ledger.md).

### Stand-in backend

The data transfer is a synthetic HTTP backend that stands in for a real transfer technology. It exists only to
exercise the SDK integration, which is what the example demonstrates; replace it with the actual technology. It adds
no protocol requirements.

It follows the [HTTP Transfer Profile](https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/profiles/http.md)
(section 8.1 of the [requirements map](../../references/requirements-map.md#81-http-profile)) with the `profile` and
`endpointType` values `https://w3id.org/dspace-sig/profile/http-push` and `…/http-pull`, in both roles. The optional
Token Renewal and Access Token Claims profiles are not used.

| Endpoint | Exposed by | Method and path | Success response |
| --- | --- | --- | --- |
| Pull source | Provider, pull | `GET <transfer-base>/transfer/pull` | HTTP 200, `application/json`, the payload below |
| Push sink | Consumer, push | `POST <transfer-base>/transfer/push`, any body | HTTP 200 with an empty body |

The pull source returns, and a push provider sends, this fixed payload, the same for every data flow and dataset:

```json
{"source":"dps-stand-in-backend","version":1,"payload":"Synthetic stand-in payload"}
```

One successful response is the entire, finite transfer. Clients treat any 2xx response as success and any other
status or I/O failure as a transfer error. The paths are static and do not distinguish data flows. With TLS
configured, the endpoints are served over HTTPS (see [TLS and HTTPS addresses](#tls-and-https-addresses)).

### Behavior

The two stand-in endpoints are served by the same server as the signaling API and advertised relative to
`dataplane.transfer.url` (`<transfer-base>`), which defaults to `dataplane.url`.

`OnPrepareAction` returns synchronous **200 / PREPARED**: push advertises the static sink DataAddress; pull is a no-op.
`OnStartAction` accepts a push POST job and returns synchronous **200 / STARTED**. For pull it sets the static source
DataAddress and returns success without submitting a job. The SDK sets/saves STARTED after the action. `OnStartedAction`
submits a GET/download job for a pull consumer or acknowledges push. Both acknowledge synchronously without waiting for
the transfer. The specification makes the `dataAddress` of a started notification optional, so a pull consumer also
accepts a notification without one (**200 / STARTED**); having nothing to fetch, it asks the backend to report the
transfer as failed, which leads to an `errored` callback. `OnTerminateAction` cancels the flow's backend job.

Invalid input is rejected with **HTTP 400**: an unsupported or missing profile, a pull `/start` carrying a DataAddress
(DPS-API-009), a missing, foreign-typed or malformed push address on `/start`, and an invalid pull address on
`/started`. SDK 1.3.0 maps every action failure to HTTP 500 except JAX-RS `WebApplicationException`s, which it returns
unchanged, and its exception mapper cannot be replaced. The actions therefore return `jakarta.ws.rs.BadRequestException`
(see `InvalidRequest`); other failures, such as a closed backend, remain HTTP 500. No prepared/started callbacks or
asynchronous setup modes are used.

Requests that conflict with the stored flow are rejected with **HTTP 409**, using a JAX-RS `ClientErrorException`.
The SDK does not check the stored flow itself: it would replace an existing flow on prepare or start, and change the
state of a COMPLETED or TERMINATED flow on started, completed or terminate. The actions therefore look up the stored
state through `FlowStateLookup` and reject a prepare or start for an existing flow (DPS-API-007), and a started,
completed or terminate message for a flow in a final state (DPS-STM-008). The specification requires a 4xx code for
these cases but does not name one, and leaves a repeated prepare open (Q-05); 409 and the rejection of a repeated
prepare are the example's interpretation.

`BackendService` has one worker. Before each HTTP request it sleeps **100 ms** to simulate backend work. Tests can
configure a shorter delay. It POSTs the fixed payload for push or GETs and discards the downloaded response for pull.
It consumes the full response before reporting success; non-2xx or I/O failures report only error. `submitFailure`
accepts a transfer that cannot run and reports it as an error after the same delay.

In `DataplaneApplication`, `backend.onCompleted` and `backend.onErrored` are wired to `OutcomeReporter`, which calls SDK
`notifyCompleted` and `notifyErrored`. Only push providers and pull consumers submit transfer jobs and originate these
callbacks. A result for a flow that is already COMPLETED or TERMINATED, for example after a terminate message, is logged
and not reported. Termination cancels the flow's backend job: a job that has not sent its HTTP request yet is skipped,
and the result of a request in progress is not reported. Failures are handled as described in
[Failure handling](#7-failure-handling); an asynchronous failure cannot change an already returned HTTP 200 into an
error.

## 2. Versions and prerequisites

The example targets the [shared baseline](../../SKILL.md#shared-baseline) with the `oauth2_client_credentials`
authorization profile. In addition, it was built and tested with these versions; how to treat them in a new data
plane is described there:

| Component | Version |
| --- | --- |
| Java SDK | `1.3.0` |
| JDK | Compilation targets Java 21; tested with Eclipse Temurin 25.0.4.1 |
| Gradle | Wrapper `9.9.2` (included; use `./gradlew`) |
| Main dependencies | Jetty `12.1.15`, Jersey `4.0.3`, OkHttp `5.5.1` ([`build.gradle.kts`](build.gradle.kts)) |
| Test dependencies | JUnit BOM `6.1.3`, Mockito `5.25.0`, Nimbus JOSE + JWT `10.11` ([`build.gradle.kts`](build.gradle.kts)) |
| TCK environment | Docker Engine `29.10.1`, Compose `v5.8.1`, image `ghcr.io/navikt/mock-oauth2-server:7.0.2` |
| Tested platform | Linux x86_64 |

Build and test need only a JDK and network access to Maven Central and the Gradle distribution; the TCK run needs
Docker with Compose. At runtime, the data plane needs OAuth token and JWKS endpoints and a registered control plane
for callbacks. Versions are pinned without dependency locking, wrapper checksums or image digests; add them if
reproducible builds are required.

## 3. Execution entry points

Run all commands in **`examples/java-sdk`**, not the package root.

| Interface | Available command | Inputs and outputs |
| --- | --- | --- |
| Bootstrap | No dedicated task. Gradle resolves dependencies when running `build`. | Requires a supported JDK and access to the wrapper distribution, plugins and Maven dependencies. |
| Build | `./gradlew build` | Compiles, packages and runs non-Docker tests; outputs under `build`. |
| Test | `./gradlew test` | Runs unit and ordinary integration tests. |
| Run locally | Java launch command below, after building | Requires OAuth configuration; starts the application in the foreground. There is deliberately no Gradle `run` task: the jar is also how the application runs in a container. |
| Conformance | `./tck/run-tck.sh` | Requires Docker with Compose; runs the full pinned TCK against the example in Docker Compose and removes the environment. See [Running the TCK](#running-the-tck). |
| Clean | `./gradlew clean` | Deletes module build artifacts and reports; does not stop services. |

Unit tests only:

```text
./gradlew test --tests "*ActionTest" --tests "*ConfigurationTest"
```

Ordinary integration tests only:

```text
./gradlew test --tests "*IntegrationTest"
```

Start the application in the foreground after building:

```bash
java -jar build/libs/Example-Java-SDK-Dataplane-all.jar
```

Stop it with Ctrl+C. The shutdown hook drains accepted backend jobs before stopping Jetty; the drain has no time
limit, so a stalled transfer or callback can block it, and a second Ctrl+C does not interrupt it. Stop such a process
with `kill -9 <pid>`. The SDK stores and the job queue are in memory and are lost on shutdown.

### Test suites

`./gradlew test` runs all tests without Docker; reports are written to `build/reports/tests/test` and
`build/test-results/test`. The tests cover the integration with the SDK, not the [stand-in backend](#stand-in-backend)
on its own:

- `logic/*ActionTest`: each signaling action in isolation with a mocked backend: returned addresses, submitted and
  cancelled jobs, rejected input and conflicts with the stored flow.
- `config/ConfigurationTest`: validation of the OAuth, TLS and HTTPS-address configuration.
- `OAuthIntegrationTest`: integration with an OAuth2 server and token handling: the advertised OAuth configuration,
  validation of incoming tokens, flow ownership, and the client credentials used for callbacks.
- `SignalingStatusIntegrationTest`: HTTP status codes for invalid input, conflicting requests and an unavailable
  backend.
- `HttpsIntegrationTest`: transfers over HTTPS with a generated certificate.
- `TransferIntegrationTest`: push and pull transfers in each role, with `completed` and `errored` callbacks.

Test methods are named `<action or method>_<test case>_<expected result>`; push- and pull-specific tests are grouped
in nested `Push` and `Pull` classes.

## 4. Configuration and credentials

Configuration comes from the file selected by `WORKSHOP_DATAPLANE_CONFIG` or the `workshop.dataplane.config` JVM
property, then environment-variable fallback. File values take precedence; property names map to uppercase
environment names with dots and hyphens replaced by underscores. Arbitrary `-Ddataplane.*` JVM properties are not read.

| Property | Environment variable | Meaning / default |
| --- | --- | --- |
| `dataplane.id` | `DATAPLANE_ID` | Data plane ID; default `workshop-test-dataplane` |
| `dataplane.api.port` | `DATAPLANE_API_PORT` | Listener port; default `8888` |
| `dataplane.api.path` | `DATAPLANE_API_PATH` | Context path; default `/api` |
| `dataplane.url` | `DATAPLANE_URL` | Advertised base URL including context; default `http://localhost:<port><path>`, or `https://...` with TLS |
| `dataplane.transfer.url` | `DATAPLANE_TRANSFER_URL` | Advertised base URL of the stand-in transfer endpoints; must route to this server; default `DATAPLANE_URL` |
| `dataplane.tls.keystore.path` | `DATAPLANE_TLS_KEYSTORE_PATH` | Optional keystore with the server's key and certificate; enables HTTPS. Default: plain HTTP |
| `dataplane.tls.keystore.password` | `DATAPLANE_TLS_KEYSTORE_PASSWORD` | Keystore password; required with a keystore; supply externally |
| `dataplane.tls.keystore.type` | `DATAPLANE_TLS_KEYSTORE_TYPE` | Keystore type; default `PKCS12` |
| `dataplane.transfer.require-https` | `DATAPLANE_TRANSFER_REQUIRE_HTTPS` | `true` rejects received non-HTTPS DataAddresses with HTTP 400 and requires an HTTPS transfer URL; default `false` |
| `dataplane.controlplane.url` | `DATAPLANE_CONTROLPLANE_URL` | Optional control plane to register with at startup |
| `dataplane.oauth2.jwks.uri` | `DATAPLANE_OAUTH2_JWKS_URI` | Required; trusted keys for incoming control-plane tokens |
| `dataplane.oauth2.issuer` | `DATAPLANE_OAUTH2_ISSUER` | Required; expected `iss` of incoming control-plane tokens |
| `dataplane.oauth2.token.endpoint` | `DATAPLANE_OAUTH2_TOKEN_ENDPOINT` | Required; token endpoint advertised in the data plane's registration |
| `dataplane.oauth2.client.id` | `DATAPLANE_OAUTH2_CLIENT_ID` | Required; client ID advertised in the registration |
| `dataplane.oauth2.client.secret` | `DATAPLANE_OAUTH2_CLIENT_SECRET` | Required; client secret advertised in the registration; supply externally, never commit or log it |
| `dataplane.oauth2.advertised.jwks.uri` | `DATAPLANE_OAUTH2_ADVERTISED_JWKS_URI` | Required; keys for tokens issued by the data-plane party, advertised as `jwksUri` |

### TLS and HTTPS addresses

HTTPS is a deployment prerequisite: the defaults use plain HTTP for local development and the TCK. Outside them,
either configure a keystore or terminate TLS in the deployment as described below, and set
`DATAPLANE_TRANSFER_REQUIRE_HTTPS=true` in both cases.

With `DATAPLANE_TLS_KEYSTORE_PATH` set, the single listener serves HTTPS only, for the signaling, registration and
transfer endpoints. No certificate is included in the repository. For local experiments, create a throwaway
self-signed keystore, for example:

```bash
keytool -genkeypair -alias dataplane -keyalg EC -groupname secp256r1 -validity 30 \
  -dname CN=localhost -ext SAN=dns:localhost,ip:127.0.0.1 \
  -storetype PKCS12 -keystore build/dataplane.p12
```

`keytool` prompts for the password, which is then passed as `DATAPLANE_TLS_KEYSTORE_PASSWORD`.
Every client must trust the certificate: the control plane, peer data planes and the OAuth server's callers. The data
plane itself uses the JVM's default truststore for outgoing HTTPS (transfers, callbacks, OAuth token requests); trust
a self-signed peer with the standard `-Djavax.net.ssl.trustStore=...` and `-Djavax.net.ssl.trustStorePassword=...`
JVM options. In deployments behind an ingress or service mesh that terminates TLS, leave the keystore unset,
advertise the public `https://` URLs through `DATAPLANE_URL` and `DATAPLANE_TRANSFER_URL`, and still set
`DATAPLANE_TRANSFER_REQUIRE_HTTPS=true`. The application logs a warning while plain HTTP is used or non-HTTPS
addresses are accepted. The TCK setup keeps the defaults, because the pinned TCK uses plain HTTP.

### OAuth configuration

OAuth is always enabled, with no mock fallback or default credentials: missing or blank `DATAPLANE_OAUTH2_*` values
fail startup with a message naming the setting. Incoming tokens must be signed JWTs verified against
`DATAPLANE_OAUTH2_JWKS_URI`, with `sub` equal to the registered `controlplaneId`, `iss` equal to
`DATAPLANE_OAUTH2_ISSUER` and an `aud` containing `DATAPLANE_ID`. The profile makes `jwksUri` optional, but the
example requires both JWKS URIs explicitly and never reuses one for the other. OAuth URLs must be absolute HTTPS
URLs; loopback HTTP (`localhost`, `127.0.0.1`, `[::1]`) is accepted with a warning for local development. No
authorization server is part of the example; obtain endpoints, clients and keys from your provider.

### Registration

Registration works in both directions. The SDK keeps registrations in memory, so they are lost on restart.

- **Data plane with a control plane:** with `DATAPLANE_CONTROLPLANE_URL` set, the data plane registers at startup with
  `PUT <DATAPLANE_CONTROLPLANE_URL>/dataplanes`. The registration carries `DATAPLANE_ID`, the signaling endpoint
  `<DATAPLANE_URL>/v1/dataflows`, the HTTP profile URIs and the local `oauth2_client_credentials` profile from the
  `DATAPLANE_OAUTH2_*` settings. A failed registration is logged as a warning, and the data plane keeps running.
- **Control plane with the data plane:** a control plane registers with `PUT <DATAPLANE_URL>/v1/controlplanes/`, an
  SDK endpoint not defined by the specification. The body contains `controlplaneId`, the callback base URL
  `endpoint`, and an `authorization` object of type `oauth2_client_credentials` with the control plane's
  `tokenEndpoint`, `clientId`, `clientSecret` and `jwksUri`. The data plane obtains its callback tokens with these
  credentials, not with the locally advertised ones. The registered `jwksUri` does not change which keys verify
  incoming tokens; that is `DATAPLANE_OAUTH2_JWKS_URI`. [`tck/setup.sh`](tck/setup.sh) shows a complete registration.

The data plane accepts signaling only from registered control planes, with tokens as described under
[OAuth configuration](#oauth-configuration).

### Development OAuth setup

The [TCK environment](#6-conformance-execution-and-evidence) is a worked, credential-free example of this
configuration, with [mock-oauth2-server](https://github.com/navikt/mock-oauth2-server) `7.0.2` as development OAuth
provider: [`tck/compose.yaml`](tck/compose.yaml) holds the `DATAPLANE_*` settings, and [`tck/setup.sh`](tck/setup.sh)
the registration and the token request. The mock server is a development fixture only. With a real provider, obtain
endpoints, client registrations, keys and the `sub` mapping from that provider, and keep real credentials and tokens
out of source control, logs and published results.

## 5. Ports, networking and readiness

Default application routes are rooted at `http://localhost:8888/api` (`https://` with TLS configured). The TCK container
listens on `8083`; see [Running the TCK](#running-the-tck) for how the SUT and the TCK reach each other. Advertised backend addresses
must also be reachable from their callers.

Startup logs `Data plane started. Listening on port ...`. A basic HTTP probe is
`GET <dataplane.transfer.url>/transfer/pull`, which should return HTTP 200 and the [stand-in payload](#stand-in-backend). This proves
HTTP/backend reachability, **not** OAuth readiness, peer registration, callback reachability or conformance.

The example has deliberately no dedicated health or readiness endpoint; [`tck/setup.sh`](tck/setup.sh) shows how
the TCK environment waits for the data plane and the OAuth server.
Callback reachability cannot be probed in isolation. Only a data flow against a reachable control plane, such as a
TCK scenario, shows it.

## 6. Conformance execution and evidence

Conformance runs use the pinned TCK image `eclipsedataspacetck/dps-tck-runtime:1.3.3` with the
[shared TCK setup](../../tck/README.md), which provides the TCK service, the runner and the result evaluation. This
example adds, in [`tck`](tck):

- [`compose.yaml`](tck/compose.yaml): the SUT, a mock OAuth server and a one-shot `setup` service. All are local,
  synthetic development fixtures.
- [`setup.sh`](tck/setup.sh): waits for readiness, registers the TCK as control plane, obtains its token and writes
  the TCK configuration.
- [`run-tck.sh`](tck/run-tck.sh): builds the example and calls the shared runner.

Comments in these files explain each step. All 28 pinned data-plane scenarios run without exclusions, so scenarios
for behavior the example does not support fail as
[expected](../../tck/README.md#full-suite-and-expected-failures).
[`../../tck/scenario-map.md`](../../tck/scenario-map.md) relates the scenarios to requirement IDs.

### Running the TCK

Requires Docker with the Compose plugin and access to the pinned images. The TCK image is Linux AMD64 only; ARM
machines need AMD64 emulation. From `examples/java-sdk`:

```bash
./tck/run-tck.sh
```

The script exits 0 only if all 28 scenarios pass. It writes to `build/reports/tck`: `summary.txt` with the result of
each scenario, `tck-output.log` with the full TCK output, and `sut.log`, `oauth.log` and `setup.log`. JWTs and
`Bearer` values are redacted; the reports are regenerated by every run and not committed. The runner's options are
described in the [shared TCK setup](../../tck/README.md#runner-behavior). In addition, `SUT_HOST_PORT` and
`OAUTH_HOST_PORT` (defaults `8888` and `8090`) set the ports on `127.0.0.1` at which an environment kept with
`KEEP_TCK_ENV=1` can be inspected. The Compose project name and these ports are fixed, so run only one TCK run per
Docker host at a time.

To test a data plane started outside Compose, for example from an IDE, follow
[Running against a SUT outside Compose](../../tck/README.md#running-against-a-sut-outside-compose) and perform the
steps of `tck/setup.sh` with host addresses. Set `DATAPLANE_OAUTH2_ISSUER` to the URL the token is requested from,
because the mock server derives `iss` from it.

### Cleanup

`./tck/run-tck.sh` removes the environment after every run, including failed or interrupted ones. An environment
kept with `KEEP_TCK_ENV=1` or left behind by an aborted script, which shows up as "port is already allocated" on the
next run, is removed from this directory with:

```bash
docker compose -f tck/compose.yaml down --volumes --remove-orphans
```

If the compose file changed in the meantime, use the project name instead:
`docker compose -p dps-tck-java-sdk down --volumes --remove-orphans`. Images are kept for faster reruns: the locally
built `dps-tck-java-sdk-sut` and the pulled TCK and mock OAuth images; remove them with `docker image rm` if no longer
needed. `./gradlew clean` removes the reports.

### Recorded TCK result

| Field | Value |
| --- | --- |
| Date | 2026-12-10 |
| Platform | Linux x86_64, Docker with Compose |
| Versions | Java SDK `v1.3.0`, TCK image `eclipsedataspacetck/dps-tck-runtime:1.3.3`, `ghcr.io/navikt/mock-oauth2-server:7.0.2` |
| Execution | `./tck/run-tck.sh`; equally with [a SUT outside Compose](../../tck/README.md#running-against-a-sut-outside-compose) |
| Non-default TCK parameters | `DP_<scenario>_PROFILE` for the base `DP_P_PULL`, `DP_C_PULL`, `DP_P_PUSH` and `DP_C_PUSH` scenarios, set to the HTTP profile URIs `https://w3id.org/dspace-sig/profile/http-pull` and `…/http-push` in [`setup.sh`](tck/setup.sh). The defaults `http-pull` and `http-push` are not the profile URIs the example advertises, and it rejects unadvertised profiles (DPS-MSG-010). |
| Result | **8 of 28** passed |

The run followed the update from SDK 1.2.1 to 1.3.0, which validates the `iss` and `aud` claims of incoming tokens
and checks that a flow belongs to the requesting control plane; the TCK's token was obtained with the matching
`iss` and `aud`. The result is unchanged from the previous run on 2026-12-09. Failures are documented gaps,
not filtered out. Causes marked *inferred* come from reading the code, because SDK 1.3.0 returns failed actions as an
HTML error response without logging the cause. Classifications follow
[conformance-and-evidence.md](../../references/conformance-and-evidence.md#recording-conformance-results).

| Scenarios | Result | Classification | Cause |
| --- | --- | --- | --- |
| `DP_P_PULL` 01-01, 01-02; `DP_C_PULL` 01-01, 01-02; `DP_C_PUSH` 01-01, 01-02, 03-01; `DP_C_HTTP_PULL` 01-01 | Passed | | |
| `DP_P_PULL`, `DP_P_PUSH`, `DP_C_PULL`, `DP_C_PUSH` 04-01 | Failed | Unsupported optional feature | Asynchronous prepare/start (202 + PREPARING/STARTING, DPS-STM-011 MAY) is not implemented; the example is synchronous-only. |
| `DP_P_PULL`, `DP_C_PULL`, `DP_C_PUSH` 02-01, 02-02 | Failed | Implementation defect | HTTP 500 on `/suspend`: no `onSuspend` handler (suspension/resumption is not implemented). |
| `DP_C_PULL` 03-01 | Failed | TCK/specification conflict | Timeout waiting for the `completed` callback. The TCK sends no `dataAddress` and expects the consumer to complete the pull transfer anyway; the example deliberately treats a pull without source address as failed and sends `errored` instead (the TCK answers it with 404, so the flow stays STARTED). The specification does not define what a consumer transfers without a source address; this is an open conflict between the TCK and the example's design. |
| `DP_P_PUSH` 01-01, 01-02, 02-01, 02-02, 03-01 | Failed | TCK/specification conflict | HTTP 400 on `/start`: the TCK's push start address does not conform to the HTTP profile, so the example rejects it by design. See [Provider push and the TCK](#provider-push-and-the-tck). |
| `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 | Failed | Unsupported optional feature | `[endpointProperties] Expecting actual not to be null`: the pull address carries no access token (optional, DPS-HTTP-005) and therefore no `endpointProperties`, and the optional Token Renewal profile is not implemented. The TCK requires both; see [known TCK issue 6](../../tck/scenario-map.md#known-tck-issues). |
| `DP_C_HTTP_PULL` 02-01 | Failed | TCK/specification conflict | The consumer accepts an http-pull DataAddress without Token Renewal properties, which the HTTP profile allows; the TCK expects a rejection ([known TCK issue 6](../../tck/scenario-map.md#known-tck-issues)). |

Missing handlers (suspension) still produce HTTP 500.

### Provider push and the TCK

The base push scenarios (`DP_P_PUSH`) cannot pass against an HTTP-profile data plane with TCK `1.3.3`: the TCK's
start DataAddress uses a hardcoded IDSA endpoint type instead of the HTTP profile's `http-push`
([known TCK issue 1](../../tck/scenario-map.md#known-tck-issues)), so the example rejects it with HTTP 400 by
design. Accepting the IDSA type only to pass the TCK would be a workaround that agents building on this example
should not copy. Until a TCK release with HTTP push scenarios
([dps-tck#51](https://github.com/eclipse-dataspacetck/dps-tck/issues/51)) is adopted as an approved baseline upgrade,
provider push has only local evidence: `OnStartActionTest`, `SignalingStatusIntegrationTest` and
`TransferIntegrationTest`. Consumer push (`DP_C_PUSH`) is unaffected, because there the data plane under test
supplies the address. Even a passing suite would not by itself establish production readiness or full conformance.

## 7. Failure handling

The example follows the [failure reporting defaults](../../references/failure-reporting.md):

- Invalid configuration fails startup with a message naming the property or environment variable.
- Invalid signaling requests are rejected with HTTP 400, and requests that conflict with the stored flow with HTTP
  409; other action failures, such as a closed backend, become HTTP 500 in the SDK.
- Failed backend transfers are logged with the data flow ID and reported to the control plane with an `errored`
  callback. A failed `completed` callback triggers an `errored` attempt; a failed `errored` callback is logged, not
  retried.
- A failed self-registration at startup is logged as a warning, and the data plane keeps running, because the
  control plane can still register it later. A listening data plane therefore does not imply a registration.
- Build, test and TCK commands exit nonzero on failure.

## 8. Limitations

The example is a development fixture, not a production data plane; do not expose it to untrusted callers.

- **Conformance:** not conformant. The [Conformance](docs/requirements-ledger.md#conformance) chapter of the ledger
  lists the missing requirements, among them suspension and resumption, access tokens in DataAddresses, ordering
  completion after STARTED, and the SDK's handling of `errored` and of tokens without `iat` or `exp`. The TCK passes 8 of 28 scenarios ([Recorded TCK result](#recorded-tck-result)); no EDC or DSP
  integration was run.
- **Platforms:** tested on Linux only; macOS is untested, Windows is not supported.
- **Stand-in backend:** static, shared and unprotected endpoints without per-flow credentials; the same payload for
  every dataset.
- **Plain HTTP by default:** HTTPS for signaling and transfers is a deployment prerequisite (see
  [TLS and HTTPS addresses](#tls-and-https-addresses)).
- **Timing:** the backend delay simulates work and does not order completion after the SDK saves STARTED.
- **Concurrency:** the SDK's in-memory stores are not thread-safe, and the single backend worker does not serialize
  whole SDK commands. Use serialized demo sessions without concurrent lifecycle commands.
- **No persistence:** flows, registrations and jobs are kept in memory, with no restart recovery or callback retry.
- **Termination and timeouts:** termination does not abort a request in progress. Stalled response bodies and SDK
  callbacks are not bounded by a timeout and can block later jobs and shutdown.
- **Authorization:** one issuer and one JWKS apply to all control planes; no `jti` replay detection (reason under
  [DPS-OAUTH-007](docs/requirements-ledger.md#dps-oauth-007)). The registration endpoints are not authenticated;
  protect them externally. The SDK does not check the token response, so a failed token request can lead to a
  callback without `Authorization`.
- **Asynchronous modes:** asynchronous prepare and start are not used; the SDK omits the `Location` header in them.
- **Tests:** they do not prove ordering, concurrency safety or integration with an external OAuth provider.
