# Java SDK example

The instructional example in `examples/java-sdk` uses Java 21+ and the pinned Eclipse
Dataplane SDK **1.3.0**. It transfers only the fixed JSON body of its
[stand-in backend](#stand-in-backend); dataset IDs do not select real data. It is a synthetic development fixture,
not a production data plane or control plane, and does **not** claim DPS conformance; its ledger lists the
[missing requirements](docs/requirements-ledger.md#conformance).

The application registers the **unmodified SDK `DataPlaneSignalingApiController`**
and uses **only the SDK default in-memory stores**. There are no store wrappers,
persistence gates, custom signaling controllers, or lifecycle coordination framework.
Signaling authorization uses SDK **`Oauth2ClientCredentialsAuthorization`**, not a mock.
The example uses the `oauth2_client_credentials` profile of
[profiles commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb`](https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/authorization-profiles.md#oauth-2-client-credentials-grant),
chosen because it is commonly used; authorization profiles are optional, and other implementations may choose
another. Signaling remains pinned to `v1.0-RC4`.

This guide is the module's execution contract: architecture, commands, prerequisites,
configuration, readiness, evidence, failure reporting and cleanup.

## 1. Scope and architecture

- Unmodified SDK signaling and registration controllers; SDK default in-memory stores.
- SDK actions delegate HTTP transfer jobs to `BackendService`.
- `TransferController` serves the [stand-in backend](#stand-in-backend) endpoints
  `GET /transfer/pull` and `POST /transfer/push`; both push and pull are implemented in both roles.
- Preparation/startup are synchronous; transfer execution and completion callbacks run in the background.
- OAuth client credentials protect the SDK's authenticated signaling routes, with accepted SDK limitations.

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
(section 8.1 of the [requirements map](../../docs/requirements-map.md#81-http-profile)) with the `profile` and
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
status or I/O failure as a transfer error. The paths are static and do not distinguish data flows. The endpoints
issue and check no tokens (DPS-HTTP-005), so they are unprotected; this is a development-only limitation.

HTTPS is supported but not enabled by default, which is a development-only deviation from the HTTP profile:

| HTTP profile | Default configuration | HTTPS configuration |
| --- | --- | --- |
| HTTPS `endpoint`; non-HTTPS addresses rejected (DPS-HTTP-003, DPS-HTTP-004) | Plain HTTP; received addresses are not checked for HTTPS | `DATAPLANE_TLS_KEYSTORE_*` serves signaling and transfer endpoints over HTTPS; `DATAPLANE_TRANSFER_REQUIRE_HTTPS=true` rejects non-HTTPS DataAddresses with HTTP 400 |

Plain HTTP is the default because it keeps local development and the TCK free of certificates: the pinned TCK
sends plain-HTTP DataAddresses and would have to trust the server certificate. The default does not conform to the
HTTP Transfer Profile or to RC4's HTTPS requirement for signaling (DPS-MSG-001). The application logs a warning
when `dataplane.url` or `dataplane.transfer.url` is not HTTPS, and when non-HTTPS addresses are accepted. Outside
local development, enable both settings (see [TLS and HTTPS addresses](#tls-and-https-addresses)), or terminate TLS
in front of the application and enable only the address check.

### Behavior

The two stand-in endpoints are served by the same server as the signaling API and advertised relative to
`dataplane.transfer.url` (`<transfer-base>`), which defaults to `dataplane.url`.

`OnPrepareAction` returns synchronous **200 / PREPARED**: push advertises the static
sink DataAddress; pull is a no-op. `OnStartAction` accepts a push POST job and returns
synchronous **200 / STARTED**. For pull it sets the static source DataAddress and
returns success without submitting a job. The SDK sets/saves STARTED after the action.
`OnStartedAction` submits a GET/download job for a pull consumer or acknowledges push.
Both acknowledge synchronously without waiting for the transfer. The specification makes the
`dataAddress` of a started notification optional, so a pull consumer also accepts a notification
without one (**200 / STARTED**); having nothing to fetch, it asks the backend to report the transfer
as failed, which leads to an `errored` callback. `OnTerminateAction` cancels the flow's backend job.

Invalid input is rejected with **HTTP 400**: an unsupported or missing profile, a pull `/start`
carrying a DataAddress (DPS-API-009), a missing, foreign-typed or malformed push address on `/start`,
and an invalid pull address on `/started`. SDK 1.3.0 maps every action failure to HTTP 500 except
JAX-RS `WebApplicationException`s, which it returns unchanged, and its exception mapper cannot be
replaced. The actions therefore return `jakarta.ws.rs.BadRequestException` (see `InvalidRequest`);
other failures, such as a closed backend, remain HTTP 500. No prepared/started
callbacks or asynchronous setup modes are used.

Requests that conflict with the stored flow are rejected with **HTTP 409**, using a JAX-RS `ClientErrorException`.
The SDK does not check the stored flow itself: it would replace an existing flow on prepare or start, and change the
state of a COMPLETED or TERMINATED flow on started, completed or terminate. The actions therefore look up the stored
state through `FlowStateLookup` and reject a prepare or start for an existing flow (DPS-API-007), and a started,
completed or terminate message for a flow in a final state (DPS-STM-008). The specification requires a 4xx code for
these cases but does not name one, and leaves a repeated prepare open (Q-05); 409 and the rejection of a repeated
prepare are the example's interpretation.

`BackendService` has one worker. Before each HTTP request it sleeps **100 ms** to
simulate backend work. Tests can configure a shorter delay. It POSTs the fixed payload
for push or GETs and discards the downloaded response for pull. It consumes the full
response before reporting success; non-2xx or I/O failures report only error.
`submitFailure` accepts a transfer that cannot run and reports it as an error after the same delay.

In `DataplaneApplication`, `backend.onCompleted` and `backend.onErrored` are wired to `OutcomeReporter`, which
calls SDK `notifyCompleted` and `notifyErrored`. Only push providers and pull consumers
submit transfer jobs and originate these callbacks. A result for a flow that is already COMPLETED or TERMINATED,
for example after a terminate message, is logged and not reported. Termination cancels the flow's backend job: a job
that has not sent its HTTP request yet is skipped, and the result of a request in progress is not reported. Transfer
and notification failures are logged. Failed completion notification triggers an error-report attempt, except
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

## 2. Versions and prerequisites

The versions below are the ones this example was built and tested with. They are guidance for new data planes, not
requirements: which SDK, language, toolchain and dependency versions a new implementation uses is decided by the
person instructing the agent, for example to match an organization's JDK or a required SDK release. Such
instructions take precedence over this table. Without them, use these versions as a known working starting point,
and record the versions actually used with the test and TCK results.

| Component | Used by this example | Notes |
| --- | --- | --- |
| Signaling specification | `v1.0-RC4` | [Shared baseline](../../AGENTS.md#shared-baseline) |
| Authorization profile | `oauth2_client_credentials`, profiles commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb` | Chosen per implementation; profiles are optional |
| TCK | `v1.3.3`; image `eclipsedataspacetck/dps-tck-runtime:1.3.3` | [Shared baseline](../../AGENTS.md#shared-baseline) |
| Java SDK | `1.3.0` | Must be compatible with the signaling specification version |
| JDK | Compilation targets Java 21; tested with Eclipse Temurin 25.0.4.1 | Any JDK 21 or newer should work |
| Gradle | Wrapper `9.9.2` (included) | Use `./gradlew`; no separate Gradle installation is needed |
| Main dependencies | Jetty `12.1.15`, Jersey `4.0.3`, OkHttp `5.5.1` | See [`build.gradle.kts`](build.gradle.kts) |
| Test dependencies | JUnit BOM `6.1.3`, Mockito `5.25.0` | See [`build.gradle.kts`](build.gradle.kts) |
| Docker | Engine `29.10.1`, Compose `v5.8.1` | Only for the TCK run |
| Development platform | Linux x86_64 (tested); macOS (not tested) | The TCK image is Linux AMD64 only |
| Runtime dependencies | OAuth token and JWKS endpoints; a registered control plane for callbacks | Mock OAuth server and TCK in the [TCK setup](#running-the-tck) |

Ordinary build and test commands need only a JDK and network access to Maven Central and the Gradle distribution.
Conformance execution requires Docker with the Compose plugin; see [Running the TCK](#running-the-tck). On other
architectures, the TCK image needs AMD64 emulation.

The example pins versions in `build.gradle.kts` and the wrapper properties, and image tags in its Compose files. It
does not use dependency locking, wrapper checksums (`distributionSha256Sum`) or image digests. An implementation that
needs reproducible builds should add them; a version tag alone is not an immutable image.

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

### Test suites

The tests cover the integration with the SDK: the actions, configuration, signaling status codes, OAuth, TLS, and
complete transfers in each role. They do not test the [stand-in backend](#stand-in-backend) (`BackendService`,
`TransferController`) on its own, because a real data plane replaces it with its transfer technology. Testing that
backend logic is up to the implementer, following the technology's and the project's own testing practices, and is out
of scope for this example.

`test` and `build` discover all JUnit Jupiter tests, without contacting Docker.
`syntheticTest` remains only a
compatibility alias for `test`; the old main-based harness is removed.

Test methods are named `<action or method>_<test case>_<expected result>`, for example
`action_nullProfile_shouldBeRejectedWithoutWork` or `transfer_backendFailureDuringPush_shouldReportError`.
The action unit tests and `TransferIntegrationTest` group push- and pull-specific tests in `@Nested` `Push` and `Pull`
classes; tests that apply to both, such as profile validation, stay in the outer class. Each test class covers one
concern only: for example, `OAuthIntegrationTest` asserts tokens and credentials, while `TransferIntegrationTest`
asserts the transfer and its lifecycle.

- `OnPrepareActionTest`, `OnStartActionTest`, `OnStartedActionTest`,
  `OnCompletedActionTest`, and `OnTerminateActionTest` are isolated unit tests.
  Mockito mocks the final backend without HTTP or worker threads; no production
  interface redesign is needed. Tests cover returned addresses, exact jobs, rejected input
  without unintended work, conflicts with the stored flow, and the cancellation of backend jobs on terminate.
- `ConfigurationTest` is a unit test of the fail-fast OAuth, TLS and HTTPS-address configuration.
- `OAuthIntegrationTest` exercises real SDK controllers with generated signed JWTs and
  covers the OAuth configuration advertised at registration, inbound token validation, flow ownership and the
  outbound **peer** client credentials for callbacks. Missing, unsigned, invalid-signature, subject-less, expired,
  unknown-CP, issuer-less, wrong-issuer, audience-less and wrong-audience tokens are rejected on prepare. On the
  routes of an existing flow, a missing token is rejected with 401 and another control plane's token with 403. Known SDK limitations are documented in the
  [requirements ledger](docs/requirements-ledger.md), not asserted by tests.
- `SignalingStatusIntegrationTest` checks HTTP status codes through the real SDK controllers:
  400 for invalid input without persisting or changing flows, 409 for prepare or start of an existing flow and for
  completed or terminate on a completed flow, and 500 for an unavailable backend.
- `HttpsIntegrationTest` generates a self-signed certificate with `keytool` for each run, transfers push and pull
  over HTTPS, and checks that plain HTTP is not served. The action unit tests cover the rejection of non-HTTPS
  addresses.
- `TransferIntegrationTest` covers each role through the real SDK controllers: provider push and consumer pull
  transfer to or from the data plane's own stand-in endpoints and end with a `completed` callback and COMPLETED
  state or, on failure, an `errored` callback; consumer push and provider pull return their address without a
  backend job. A pull `/started` without DataAddress returns 200 and then reports `errored`, and a flow terminated
  before its backend result sends no callback. The state after `errored` is not asserted, because the SDK sets
  TERMINATED, which the specification does not prescribe (see DPS-CB-006 in the
  [requirements ledger](docs/requirements-ledger.md#dps-cb-006)). Interaction with a separate counterpart is exercised
  by the TCK, not locally.

Test dependencies are listed in [Versions and prerequisites](#2-versions-and-prerequisites).
Nimbus 10.10 remains the SDK runtime dependency exposed to test compilation.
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
| `DATAPLANE_URL` | Advertised base URL including context; default `http://localhost:<port><path>`, or `https://...` with TLS |
| `DATAPLANE_TRANSFER_URL` | Advertised base URL of the stand-in transfer endpoints (`/transfer/pull`, `/transfer/push`); must route to this server; default `DATAPLANE_URL` |
| `DATAPLANE_TLS_KEYSTORE_PATH` | Optional keystore with the server's key and certificate; enables HTTPS. Default: plain HTTP |
| `DATAPLANE_TLS_KEYSTORE_PASSWORD` | Keystore password; required with a keystore; supply externally |
| `DATAPLANE_TLS_KEYSTORE_TYPE` | Keystore type; default `PKCS12` |
| `DATAPLANE_TRANSFER_REQUIRE_HTTPS` | `true` rejects received non-HTTPS DataAddresses with HTTP 400 and requires an HTTPS transfer URL; default `false` |
| `DATAPLANE_CONTROLPLANE_URL` | Optional outbound registration URL |
| `DATAPLANE_OAUTH2_JWKS_URI` | Required trusted keys for incoming control-plane JWTs |
| `DATAPLANE_OAUTH2_TOKEN_ENDPOINT` | Required token endpoint advertised in the local profile |
| `DATAPLANE_OAUTH2_CLIENT_ID` | Required advertised client ID |
| `DATAPLANE_OAUTH2_CLIENT_SECRET` | Required advertised client secret; supply externally |
| `DATAPLANE_OAUTH2_ADVERTISED_JWKS_URI` | Required advertised keys for tokens issued by the data-plane party |
| `DATAPLANE_OAUTH2_ISSUER` | Required expected `iss` of incoming control-plane JWTs |

There are no default credentials or mock fallback. Incoming token `sub` must match the
registered `controlplaneId`, `iss` must equal `DATAPLANE_OAUTH2_ISSUER` and `aud` must contain `DATAPLANE_ID`;
callback token `sub` must match the data-plane ID.
Local advertised credentials and registered peer callback credentials are distinct.
Read the two subsections below before starting services.

### TLS and HTTPS addresses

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
`DATAPLANE_TRANSFER_REQUIRE_HTTPS=true`.

`DATAPLANE_TRANSFER_REQUIRE_HTTPS=true` makes provider push `/start` and consumer pull `/started` reject
DataAddresses whose endpoint is not `https` with HTTP 400. Startup fails if the transfer URL the example advertises
itself is not HTTPS. The TCK setup keeps both settings at their defaults, because the pinned TCK uses plain HTTP.

### Required OAuth configuration

OAuth is always enabled. **There is no mock fallback or default credential.** Set all
six values before launching; missing/blank values fail before backend/server startup
with a message naming the required property/environment variable.

| Property | Environment variable | Purpose |
| --- | --- | --- |
| `dataplane.oauth2.jwks.uri` | `DATAPLANE_OAUTH2_JWKS_URI` | Trusted JWKS for **incoming control-plane JWT verification**, passed to the SDK constructor. |
| `dataplane.oauth2.token.endpoint` | `DATAPLANE_OAUTH2_TOKEN_ENDPOINT` | Token endpoint advertised in the local data-plane registration. |
| `dataplane.oauth2.client.id` | `DATAPLANE_OAUTH2_CLIENT_ID` | Client ID advertised in that local profile. |
| `dataplane.oauth2.client.secret` | `DATAPLANE_OAUTH2_CLIENT_SECRET` | Client secret advertised in that local profile; supply externally, never commit or log it. |
| `dataplane.oauth2.advertised.jwks.uri` | `DATAPLANE_OAUTH2_ADVERTISED_JWKS_URI` | Public keys for tokens issued by the **data-plane party**, advertised as profile `jwksUri`. |
| `dataplane.oauth2.issuer` | `DATAPLANE_OAUTH2_ISSUER` | Expected `iss` of **incoming control-plane JWTs**, passed to the SDK constructor. The expected `aud` is the data plane's own ID (`DATAPLANE_ID`), because the profile defines `aud` as the identifier of the receiving plane. |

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
header in SDK 1.3.0. Protect bootstrap networking and the credential-bearing payload.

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
and `/start`. SDK responses for a missing/invalid header on any signaling route are
HTTP **401**, not a mocked caller. A valid token of another registered control plane gets HTTP **403** on the
routes of an existing flow it did not create (status, started, completed, suspend, resume, terminate). The token must be a signed JWT, not an opaque
token. Configure its **`sub` to equal the registered `controlplaneId` exactly**;
an OAuth client ID or provider service-account UUID is not automatically that ID.
The fixture uses `controlplane`. For data-plane callbacks, `sub` must instead equal
`dataplaneId` (`DATAPLANE_ID`). The pinned profile requires `iss`, `sub`, `aud`
(target plane ID), `iat`, `exp`, and SHOULD include `jti`. Incoming tokens need `iss` equal to
`DATAPLANE_OAUTH2_ISSUER` and an `aud` containing `DATAPLANE_ID`. Map both calling identities at the provider;
for callback tokens the SDK sends no audience/scope parameter or claim rewrite.

### Development OAuth setup

The [TCK environment](#running-the-tck) is the worked, credential-free example of this configuration, using
[mock-oauth2-server](https://github.com/navikt/mock-oauth2-server) `7.0.2` as development OAuth provider. It issues
signed JWTs for any client, with `sub` equal to the requested `client_id`, and accepts any secret:

- [`tck/compose.yaml`](tck/compose.yaml) is the configuration template: all `DATAPLANE_*` settings with synthetic
  values only.
- [`tck/setup.sh`](tck/setup.sh) is the provisioning sequence: wait for the OAuth server and the data plane, register
  the peer control plane with `PUT <dataplane.url>/v1/controlplanes/`, and obtain a token whose `sub` equals the
  registered `controlplaneId` (`tck-control-plane`) and whose `aud` is the data plane ID. The mock server sets `aud`
  to the requested `scope` and `iss` to the URL the token is requested from, `http://sut:8080/default`, which is
  configured as `DATAPLANE_OAUTH2_ISSUER`.

To use this environment manually, keep it after a run with `KEEP_TCK_ENV=1 ./tck/run-tck.sh`. The data plane and
the OAuth server then stay reachable on `127.0.0.1:8888` and `127.0.0.1:8090`. Callbacks still go to the stopped
TCK container. Request the token as from `http://sut:8080`, so that its `iss` matches the configured issuer.
For example:

```bash
TOKEN=$(curl -sS -X POST --connect-to sut:8080:127.0.0.1:8090 http://sut:8080/default/token \
  --data-urlencode grant_type=client_credentials --data-urlencode client_id=tck-control-plane \
  --data-urlencode client_secret=synthetic --data-urlencode scope=workshop-test-dataplane | jq -r .access_token)
curl -sS -X POST http://127.0.0.1:8888/api/v1/dataflows/prepare \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"messageId":"m-1","participantId":"provider","counterPartyId":"consumer","dataspaceContext":"local",
       "dataFlowId":"manual-1","agreementId":"agreement-1","datasetId":"dataset-1",
       "profile":"https://w3id.org/dspace-sig/profile/http-pull","claims":{}}'
curl -sS http://127.0.0.1:8888/api/v1/dataflows/manual-1/status -H "Authorization: Bearer $TOKEN"
```

Remove the environment afterwards with `docker compose -f tck/compose.yaml down --volumes`. The mock server is a
development fixture only. With a real provider, obtain endpoints, client registrations, keys and the `sub` mapping
from that provider, and keep real credentials and bearer tokens out of source control, logs and published results.

## 5. Ports, networking and readiness

Default application routes are rooted at `http://localhost:8888/api` (`https://` with TLS configured).
The TCK container listens on `8083`; see [Running the TCK](#running-the-tck) for how the SUT and the
TCK reach each other.
Advertised backend addresses must also be reachable from their callers.

Startup logs `Data plane started. Listening on port ...`. A basic HTTP probe is
`GET <dataplane.transfer.url>/transfer/pull`, which should return HTTP 200 and the
[stand-in payload](#stand-in-backend). This proves HTTP/backend reachability, **not** OAuth readiness,
peer registration, callback reachability or conformance.

The example has deliberately no dedicated health or readiness endpoint. For the local
[TCK environment](#running-the-tck), [`tck/setup.sh`](tck/setup.sh) is the executable readiness definition. It runs
each step in order and fails the run if one fails:

1. The OAuth server's JWKS endpoint returns 2xx (polled every second, at most 90 attempts).
2. The probe above returns 2xx (same polling).
3. Peer registration with `PUT <dataplane.url>/v1/controlplanes/` returns 2xx.
4. A token for the registered control plane is issued.

Callback reachability cannot be probed in isolation. Only a data flow against a reachable control plane, such as a
TCK scenario, shows it.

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
   achieves that. The SUT also requires `aud` to contain its ID and `iss` to equal `DATAPLANE_OAUTH2_ISSUER`:
   requesting scope `workshop-test-dataplane` from `http://sut:8080` sets both. The token is valid for one hour; a suite run takes about 30 seconds.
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
tests (`DP_<class>_<NN>_<NN>_AGREEMENTID`, `_DATASETID`, `_PROFILE`) can be added to the file in `setup.sh`. The
example sets `_PROFILE` for the base pull and push scenarios to the HTTP profile URIs, because it accepts only the
profiles it advertises; see [known TCK issue 3](../../tck/scenario-map.md#known-tck-issues).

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
| Every scenario fails with HTTP 401 or 403 | The token's `sub` differs from the registered `controlplaneId`, or its `iss` or `aud` differs from `DATAPLANE_OAUTH2_ISSUER` or `DATAPLANE_ID`. |
| Callback-related scenarios time out | The registered `endpoint` is not `http://tck:8083`, or the SUT cannot obtain callback tokens (see `sut.log`). |

#### Running against a SUT outside Compose

To test a SUT started separately, for example from an IDE, run the TCK image directly and evaluate its output with
the shared script. The connection settings and the token are passed as environment variables, so no credential file
is needed; the per-scenario profile parameters, which the TCK reads only from its properties file, are mounted. The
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

**Step 2: Start the SUT (terminal 1).** The six OAuth variables are mandatory (see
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
export DATAPLANE_OAUTH2_ISSUER=http://localhost:8090/default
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
  --data-urlencode scope=workshop-test-dataplane | jq -r .access_token)
```

**Step 4: Run the TCK and evaluate the result.** The environment variables match those of the shared compose file
and the properties written by `setup`, with the shared address instead of Compose names. The TCK listens on 8083,
published on the host so that the SUT can reach the registered callback `endpoint`.

```bash
mkdir -p build/reports/tck build/tck
for scenario in P_PULL_01_01 P_PULL_01_02 P_PULL_02_01 P_PULL_02_02 P_PULL_04_01 \
    C_PULL_01_01 C_PULL_01_02 C_PULL_02_01 C_PULL_02_02 C_PULL_03_01 C_PULL_04_01; do
    echo "DP_${scenario}_PROFILE=https://w3id.org/dspace-sig/profile/http-pull"
done > build/tck/config.properties
for scenario in P_PUSH_01_01 P_PUSH_01_02 P_PUSH_02_01 P_PUSH_02_02 P_PUSH_03_01 P_PUSH_04_01 \
    C_PUSH_01_01 C_PUSH_01_02 C_PUSH_02_01 C_PUSH_02_02 C_PUSH_03_01 C_PUSH_04_01; do
    echo "DP_${scenario}_PROFILE=https://w3id.org/dspace-sig/profile/http-push"
done >> build/tck/config.properties
docker run --rm -p 8083:8083 -v "$PWD/build/tck:/etc/tck:ro" \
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
| Every scenario fails with HTTP 401 or 403 | Token expired, the SUT was restarted without registering again, or the token was not requested from `localhost:8090` (its `iss` then differs from `DATAPLANE_OAUTH2_ISSUER`). |

#### Recorded TCK result

| Field | Value |
| --- | --- |
| Date | 2026-12-10 |
| Platform | Linux x86_64, Docker with Compose |
| Versions | Java SDK `v1.3.0`, TCK image `eclipsedataspacetck/dps-tck-runtime:1.3.3`, `ghcr.io/navikt/mock-oauth2-server:7.0.2` |
| Execution | `./tck/run-tck.sh`; equally with [a SUT outside Compose](#running-against-a-sut-outside-compose) |
| Non-default TCK parameters | `DP_<scenario>_PROFILE` for the base `DP_P_PULL`, `DP_C_PULL`, `DP_P_PUSH` and `DP_C_PUSH` scenarios, set to the HTTP profile URIs `https://w3id.org/dspace-sig/profile/http-pull` and `…/http-push` in [`setup.sh`](tck/setup.sh). The defaults `http-pull` and `http-push` are not the profile URIs the example advertises, and it rejects unadvertised profiles (DPS-MSG-010). |
| Result | **8 of 28** passed |

The run followed the update from SDK 1.2.1 to 1.3.0, which validates the `iss` and `aud` claims of incoming tokens
and checks that a flow belongs to the requesting control plane; the TCK's token was obtained with the matching
`iss` and `aud`. The result is unchanged from the previous run on 2026-12-09. Failures are documented gaps, not filtered out. Causes marked *inferred*
come from reading the code, because SDK 1.3.0 returns failed actions as an HTML error response without logging the
cause. Classifications follow [AGENTS.md](../../AGENTS.md#recording-conformance-results).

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
(push transfer through the SDK controllers); it does not replace TCK results. `DP_P_PUSH` 04-01 additionally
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

The example defines no specific exit codes, diagnostic labels or log formats. Such conventions depend on the
deployment and may have to follow existing application or organizational policies. Take them from the instructions
of the person directing the implementation; if none are given, apply the principles the example follows:

- **Clear, concise messages:** state what failed and why, with the relevant identifier (configuration key, data flow
  ID, URL), for example `TLS requires dataplane.tls.keystore.password when dataplane.tls.keystore.path is set`.
- **Propagate, do not hide:** invalid configuration fails startup instead of falling back to a guessed default, and
  invalid requests are rejected with the protocol-defined error response instead of a success response. Scripts
  exit nonzero when a step they run fails.
- **Log what cannot be returned:** failures in background work, such as backend transfers or callbacks, have no
  caller to report to. Log them with the data flow ID and the cause. Where the protocol defines a way to report
  them, such as a terminated or errored flow state, use it as well.
- **No sensitive data:** never include credentials, tokens or transfer payloads in messages or logs.

One deliberate exception: if self-registration with a configured control plane fails at startup, the example logs a
warning and keeps running, because the control plane can still register the data plane later. A listening data plane
therefore does not imply a successful registration.

## 8. Shutdown and cleanup

Quiesce callers, then interrupt the foreground application with Ctrl+C. Its shutdown hook drains
accepted backend jobs before stopping Jetty. The SDK stores and job queue are in memory: stopping the application
loses their contents. `./gradlew clean` removes generated module artifacts, not Docker containers or images.

The drain has no time limit: backend body reads and SDK callbacks can block, so a graceful shutdown may stall. A
second Ctrl+C does not interrupt a running shutdown hook; stop the process with `kill -9 <pid>` instead.

The external services (OAuth server, TCK) exist only in the [TCK environment](#running-the-tck), which
`./tck/run-tck.sh` removes after every run, including failed or interrupted ones. Inside it, Docker bounds the
stall above: it stops containers with SIGTERM and kills them after 10 seconds. To remove an environment that was
kept with `KEEP_TCK_ENV=1` or left behind by an aborted script, run from this directory:

```bash
docker compose -f tck/compose.yaml down --volumes --remove-orphans
```

If that fails, for example because the compose file changed in the meantime, use the Compose project name
`dps-tck-java-sdk` instead, and as a last resort remove its resources by label:

```bash
docker compose -p dps-tck-java-sdk down --volumes --remove-orphans
docker ps -aq --filter label=com.docker.compose.project=dps-tck-java-sdk | xargs -r docker rm -f
docker network ls -q --filter label=com.docker.compose.project=dps-tck-java-sdk | xargs -r docker network rm
```

A leftover environment typically shows up as a "port is already allocated" error for `8888` or `8090` on the next
run. Images are kept for faster reruns: the locally built `dps-tck-java-sdk-sut` and the pulled TCK and mock OAuth
images. Remove them with `docker image rm` if they are no longer needed.

## 9. Platform and implementation limitations

Linux/macOS are the declared supported platforms; Windows development and Docker conformance
are not supported.

Static backend endpoints are unprotected, SDK JWT enforcement is incomplete, and the short
backend delay does not guarantee STARTED/completion ordering. No durable queue, concurrent lifecycle
safety, suspension handling or production security is provided. Read the accepted limitations
below before interpreting any result.

### Accepted SDK authorization limitations

SDK 1.3.0 verifies signatures against its constructor JWKS, requires `sub`, requires `iss` to equal the configured
issuer and `aud` to contain the data plane ID; Nimbus's default temporal checks reject expired tokens with its
default clock skew. It does **not** enforce all pinned-profile claims: `iat` and `exp` are not required (MUST), and
there is no strict Bearer-prefix validation. A single expected issuer and JWKS apply to all registered control
planes. This incomplete enforcement is accepted for now, not conformance. Replay detection with `jti`, a SHOULD, is
not implemented; the reason is given under DPS-OAUTH-007 in the [ledger](docs/requirements-ledger.md#dps-oauth-007).
No application claim validator or authorization framework has been added.

The unmodified SDK controller authenticates every signaling route (prepare, start, status, started, completed,
suspend, resume, terminate) and answers requests for a flow created by another control plane with HTTP 403.
Control-plane registration and deletion are not authenticated by this integration. Protect them externally; do not
expose this demo to untrusted callers. SDK token acquisition does not validate HTTP status
or `token_type`; a failed token lookup can lead the SDK callback path to send a request
without Authorization. Peers must reject unauthenticated callbacks. This SDK behavior
is not patched here, and callback/claim failure coverage is not full conformance evidence.

### Other limitations

Jobs and callbacks share one worker, with no durable queue, restart recovery or callback
retry. Termination does not abort an HTTP request in progress; it only suppresses its result. Quiesce callers before shutdown; closing drains
accepted jobs before stopping the HTTP server. HTTP connection/request timeouts do not
bound stalled response-body consumption, and SDK callback HTTP has no normal-operation
timeout. A stalled backend or control plane can block later jobs and shutdown.

Suspension/resumption backend behavior and production security are **unsupported**.
OAuth integration does not provide production security. Static backend endpoints are shared,
unprotected, and have no per-flow lifecycle or credentials. HTTP DataAddresses use the
HTTP profile's `http-push`/`http-pull` endpoint types; endpoint authorization properties are not applied.
Do not expose the server to untrusted callers. The default plain HTTP signaling URL
is development-only; RC4 requires HTTPS (see [TLS and HTTPS addresses](#tls-and-https-addresses)).

The SDK's asynchronous prepare/start responses omit RC4's relative `Location` header;
this demo does not select those modes and does not patch the SDK gap. Status remains
available at `/v1/dataflows/<id>/status`.

The TCK passes 8 of 28 scenarios (see [Recorded TCK result](#recorded-tck-result)); no EDC/DSP integration was run. See [docs/requirements-ledger.md](docs/requirements-ledger.md)
for demo evidence and coverage gaps, and
[the requirements map](../../docs/requirements-map.md) for unresolved protocol questions.
