# Java SDK example: requirements ledger

This ledger records SDK support, implementation references, evidence, and status for the Java SDK example against
the generic [requirements map](../../../docs/requirements-map.md). Requirement IDs, obligations, and sources are
defined there; this file only tracks how this example addresses them.

Baseline: signaling `v1.0-RC4`, Java SDK `v1.2.1`, TCK `v1.3.3`, profiles commit
`cec9098523cdb1e955d848aa299e6b0d26bb57bb` with `oauth2_client_credentials` and the HTTP transfer profile (see the
[shared baseline](../../../AGENTS.md#shared-baseline) and the [examples index](../../README.md#java-sdk)).
Java SDK support has only been inspected for the entries below. TCK evidence is mapped to requirement IDs through
the shared [scenario map](../../../tck/scenario-map.md); see [TCK evidence by requirement](#tck-evidence-by-requirement).
This ledger does not establish full compatibility or conformance against that baseline.

The example implements synthetic finite HTTP push and pull in both roles, with static unprotected endpoints.
Suspension/resumption backend behavior is excluded from this example, not waived as a normative obligation.

## Ledger

Requirements in the map without a row below inherit these defaults:

| Field          | Current value                                                                                            |
|----------------|----------------------------------------------------------------------------------------------------------|
| Source version | `v1.0-RC4`; external dependencies are called out separately.                                             |
| SDK support    | **Unresolved**: inspect the pinned Java SDK and cite classes, methods, or documentation.                 |
| Implementation | **Not mapped**: no implementation reference has been recorded for this example.                          |
| Evidence       | **Unmapped**: no TCK scenario, local test, or result has been linked. Suggested checks are not evidence. |
| Status         | **Unresolved**: neither implementation nor verification has been established.                           |

Add one row per requirement as it is investigated. Shared defaults avoid repeating unknown values; they must not be
read as SDK support or test-coverage findings.

| Requirement ID | SDK support and pinned reference | Implementation reference | TCK/local test and result reference | Status     |
|----------------|----------------------------------|--------------------------|-------------------------------------|------------|
| DPS-CON-001 | Partial: SDK [DataFlow](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.2.1/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/dataflow/DataFlow.java) provides push/pull classification and DataAddress storage; HTTP work is application-owned. | `examples/java-sdk`: `OnPrepareAction`, `OnStartAction`, `OnStartedAction`, SDK-independent `BackendService`, `TransferController` (stand-in backend). | `OnPrepareActionTest`, `OnStartActionTest`, `OnStartedActionTest` isolate role-specific work and addresses; `TransferIntegrationTest` checks each role's address and backend work through the SDK controllers. TCK: see [TCK evidence](#tck-evidence-by-requirement). | Implemented but unverified |
| DPS-CON-002 | Application-owned: the SDK does not determine when synthetic bytes have finished transferring. | `BackendService` uses one worker, sends fixed finite bytes and consumes the entire HTTP response before reporting success. Job acceptance is not finite completion. | `TransferIntegrationTest` verifies that push and pull transfers report completion only after the backend's HTTP exchange finished, and termination on HTTP failure. The transferred body itself is backend behavior and not tested (see the README's test suites). No non-finite backend, stalled-body timeout, or TCK evidence. | Implemented but unverified |
| DPS-STM-006 | Partial: SDK [Dataplane](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.2.1/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/Dataplane.java) saves STARTED after synchronous actions and notification states after callback HTTP success; application owns event ordering. | SDK default in-memory stores only. A short sleep before backend HTTP simulates work, NOT persistence/response ordering. Completion can race STARTED saving and whole lifecycle commands; no coordination is implemented. | Tests check synchronous responses and callback payloads, not lifecycle timing or concurrent state safety. Serialized demo jobs do not serialize whole SDK commands. TCK: see [TCK evidence](#tck-evidence-by-requirement). | Unresolved |
| DPS-SEQ-004 | Partial: SDK `Dataplane.notifyCompleted` reports to the registered control plane; DSP sequencing remains control-plane-owned. No remote-DSP-processing acknowledgment API exists. | Main wires backend completion directly to SDK notification for push provider / pull consumer. Sleep does not guarantee STARTED arrives before completion. No production control-plane sequencing solution is implemented. | `TransferIntegrationTest` uses a test-only acceptance latch so that completion is reported after the SDK saved STARTED. This is not DSP sequencing, EDC integration, or production ordering evidence. TCK: see [TCK evidence](#tck-evidence-by-requirement). | Unresolved |
| DPS-API-002 | Partial: SDK [Jakarta controller](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.2.1/dataplane-sdk-jakarta-ee/src/main/java/org/eclipse/dataplane/port/DataPlaneSignalingApiController.java) supports 202/PREPARING but omits required Location. | No asynchronous preparation mode in this example; optional async demo machinery removed. Directly registered SDK controller remains unmodified; SDK Location gap is not fixed. | No current asynchronous preparation/Location evidence. Synchronous alternative is covered under DPS-API-003. TCK: see [TCK evidence](#tck-evidence-by-requirement). | Not implemented |
| DPS-API-003 | Partial: SDK `Dataplane.prepare` saves PREPARED and constructs status; SDK Jakarta controller returns HTTP 200. Application supplies sink address for push and no backend work for pull. | `OnPrepareAction(backend)`, directly registered SDK prepare endpoint; no outgoing transfer jobs. | `OnPrepareActionTest` verifies no submission and addresses; `TransferIntegrationTest` checks HTTP 200/PREPARED, the push sink and the absent pull address. TCK: see [TCK evidence](#tck-evidence-by-requirement). | Verified against the pinned baseline |
| DPS-API-005 | Partial: SDK [OnStart](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.2.1/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/logic/OnStart.java) supports STARTING and later `notifyStarted`; SDK Jakarta controller returns 202 but omits required Location. | No asynchronous startup mode in this example. Backend queue is execution of an established running transfer, not unfinished setup. SDK/controller unmodified. | No current STARTING/Location evidence; both profiles use synchronous DPS-API-006 instead. TCK: see [TCK evidence](#tck-evidence-by-requirement). | Not implemented |
| DPS-API-006 | Partial: SDK `Dataplane.start` transitions an unchanged initial state to STARTED after successful action, saves it and returns status; controller returns HTTP 200. | `OnStartAction` accepts push execution synchronously or returns the static pull source without an outgoing job. Neither needs a started callback. | `OnStartActionTest` verifies exact push jobs and no pull job; `TransferIntegrationTest` checks HTTP 200/STARTED, the returned pull source and push jobs. Test-only gates do not verify production timing guarantees. TCK: see [TCK evidence](#tck-evidence-by-requirement). | Implemented but unverified |
| DPS-API-009 | Application-owned: SDK `Dataplane.start` copies any supplied `dataAddress` into the flow and does not reject it; SDK 1.2.1's `ExceptionMapper` returns JAX-RS `WebApplicationException`s unchanged. | `OnStartAction` returns `BadRequestException` (HTTP 400) for a pull start carrying a DataAddress; see `InvalidRequest`. | `OnStartActionTest` (supplied addresses rejected, no work); `SignalingStatusIntegrationTest` (HTTP 400, flow not persisted). Not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)). | Implemented but unverified |
| DPS-API-010 | Partial: SDK `Dataplane.started` sets the notification's address, runs `OnStarted`, transitions to STARTED and saves; controller returns HTTP 200. | `OnStartedAction` acknowledges push, submits a pull job for a valid address, and accepts a pull notification without address while the backend reports the transfer as failed (`BackendService.submitFailure`). An invalid supplied address returns HTTP 400. | `OnStartedActionTest`; `TransferIntegrationTest.Pull.transfer_startedWithoutAddress_shouldTerminateDataFlow` (200 then TERMINATED via `errored`); `SignalingStatusIntegrationTest` (400 keeps PREPARED). `DP_C_PULL` 03-01 expects completion without address (see the README). TCK: see [TCK evidence](#tck-evidence-by-requirement). | Implemented but unverified |
| DPS-API-011 | Application-owned: the SDK does not validate notification addresses. | Pull: `dataAddress` optional, as above. Push: a supplied address is ignored rather than rejected, because the specification names no rejection code. | `OnStartedActionTest` (push does not validate or submit). Not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)). | Implemented but unverified |
| DPS-CB-002 | Partial: SDK `Dataplane.notifyPrepared(id, OnPrepare)` supports asynchronous preparation callbacks. | Not used: preparation is synchronous; optional asynchronous demo removed. | No current prepared-callback evidence; tests assert no prepared callbacks for synchronous preparation. TCK: see [TCK evidence](#tck-evidence-by-requirement). | Not implemented |
| DPS-CB-003 | Partial: SDK `Dataplane.notifyStarted(id, OnStart)` supports asynchronous startup callbacks; callback success is not a remote DSP-processing acknowledgment. | Not used: both provider profiles finish startup synchronously, with separate queued transfer execution for push. | No current started-callback evidence; tests assert no started callbacks for synchronous startup. TCK: see [TCK evidence](#tck-evidence-by-requirement). | Not implemented |
| DPS-CB-004 | Partial: SDK `Dataplane.notifyCompleted` serializes and sends completion; application owns finite-transfer timing; The example sends completion as a callback also after synchronous start, following the working reading in Q-01. | `DataplaneApplication` wires backend success after HTTP to `notifyCompleted`, errors to `notifyErrored`. Transfer/callback failures are logged; a failed completion report attempts an error report unless interrupted. No persistence or response-order guarantee. | `TransferIntegrationTest` verifies correlated `completed` and `errored` callbacks for push and pull and the persisted terminal state; `OAuthIntegrationTest.callback_transferFinished_shouldAuthenticateWithPeerClientCredentials` verifies their authentication. Main's callback-failure handling and shutdown behavior are not tested. Production sequencing remains unverified; TCK: see [TCK evidence](#tck-evidence-by-requirement). | Implemented but unverified |
| DPS-MSG-001 | Application/deployment-owned: SDK does not enforce HTTPS. | Optional: `TlsConfiguration` and `JettyManager.configureServer` serve signaling over HTTPS when a keystore is configured; plain HTTP remains the default for local development and the TCK, with a startup warning. `OAuthConfiguration` requires HTTPS for OAuth URLs except warned explicit loopback HTTP. | `HttpsIntegrationTest` (HTTPS listener with a generated certificate, no plain HTTP); `ConfigurationTest.Tls`; it uses the transfer endpoints, which share the listener with signaling. Not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)). | Implemented but unverified |
| DPS-REG-003 | Partial: SDK [AuthorizationProfile](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.2.1/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/registration/AuthorizationProfile.java) stores profile fields; `Dataplane.Builder.authorizationProfile` sets the OAuth configuration the data plane advertises at registration. Peer registration: SDK `registerControlPlane` accepts the supported type, but does not require/validate all peer fields; callbacks read peer profile credentials. | Main supplies explicit `oauth2_client_credentials` profile via `OAuthConfiguration`, no production mock or missing-config fallback. Direct SDK registration controller unchanged. Operator must register peer token endpoint/credentials separately; inbound trust is constructor configuration, not dynamically derived from peer `jwksUri`. | `ConfigurationTest.OAuth` checks missing/blank/invalid fields; `registration_oauthConfigured_shouldAdvertiseOwnOAuthConfiguration` asserts `registerOn` PUT contains local profile. Q-03 is not generally resolved. `OAuthIntegrationTest.callback_transferFinished_shouldAuthenticateWithPeerClientCredentials` asserts real token POST, form encoding, peer credentials and the callback Bearer token. `TransferIntegrationTest` verifies callback routing to the registered CP. No complete peer-input validation or callback-failure evidence. Not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)). | Implemented but unverified |

Use SDK support values `Handled`, `Partial`, `Application-owned`, or `Unresolved`. Use status values `Unresolved`,
`Not implemented`, `Implemented but unverified`, or `Verified against the pinned baseline`. A verified entry needs
evidence appropriate to the obligation, not merely a passing build.

## Limitations and validation notes

This is an instructional synthetic fixture, not a conformance implementation. The one-worker backend's short sleep
is illustrative simulation, not a protocol guarantee or conformance solution. SDK default in-memory stores are not
thread-safe and do not serialize whole lifecycle commands. Only serialized demo jobs/sessions are intended; even
the initiating command can race its callback. Static unprotected endpoints do not implement suspension, production
security, or per-flow lifecycle control. The current acceptance gate exists only in the test fixture,
not production coordination.

Local test run (2026-12-09): Gradle 9.5.1 `./gradlew clean build` passed on Eclipse Temurin 25 with Java 21
compilation target. JUnit XML and HTML reports are generated under `examples/java-sdk/build/test-results/test`
and `examples/java-sdk/build/reports/tests/test` (removed by `clean`).
Logged non-2xx transfer failures are deliberate negative tests. Evidence covers only the routes, addresses,
synchronous acceptance, successful HTTP/completion and non-2xx/error callbacks described above, not timing guarantees.
The pinned TCK and an EDC/DSP integration were not exercised; no full DPS conformance is claimed.
OAuth evidence and remaining limitations are recorded separately in the OAuth section below.

TCK setup (2026-11-27, moved to Docker Compose 2026-11-30): `examples/java-sdk/tck/run-tck.sh` runs the example,
a mock OAuth server and `eclipsedataspacetck/dps-tck-runtime:1.3.3` in Docker Compose, using the shared
[`tck`](../../../tck/README.md) setup. All 28 pinned data-plane scenarios run without exclusions (including async and
HTTP-pull variants), and the script fails unless all pass.

TCK run (2026-11-30, local mock OAuth server, synthetic data): **8/28 passed** (`DP_P_PULL` 01-01, 01-02;
`DP_C_PULL` 01-01, 01-02; `DP_C_PUSH` 01-01, 01-02, 03-01; `DP_C_HTTP_PULL` 01-01). An earlier run the same day
passed 6/28, before pull started notifications without DataAddress were accepted. Failure causes are listed in the
[example README](../README.md#recorded-tck-result): asynchronous prepare/start (DPS-API-002/005), suspension
(DPS-API-013/015), `DP_C_PULL` 03-01 expecting a completed pull without any source address (conflicts with the
example's choice to fail such transfers; unresolved), the TCK's push endpointType vs. the HTTP profile
(unresolved), and HTTP-profile token renewal.
The 8/28 result was reproduced with the Compose setup and with a SUT outside Compose. Raw reports are written to
`examples/java-sdk/build/reports/tck/` and are not committed.

## HTTP transfer profile (DPS-HTTP-*, DPS-TR-*, DPS-ATC-*)

Obligations are defined in section 8 of the [requirements map](../../../docs/requirements-map.md). The example
implements the HTTP profile through the [stand-in backend](../../../docs/stand-in-backend.md) in both directions and
roles, without access tokens and without the optional Token Renewal and Access Token Claims profiles. The SDK has no
HTTP-profile support; all entries are application-owned. HTTPS on the data path is opt-in: by default the example
serves plain HTTP and accepts `http://` addresses, logging a warning, so that local development and the TCK work
without certificates.

| Requirement ID | Implementation | Local evidence and remaining limitations | Status |
| --- | --- | --- | --- |
| DPS-HTTP-001 | `DataplaneApplication` registers both profile values; `InvalidRequest.hasSupportedProfile` accepts any profile the SDK classifies as push or pull. | No test of the advertised values. Both directions are implemented, so no unsupported value is advertised. | Implemented but unverified |
| DPS-HTTP-002 | `EndpointTypes`; `OnPrepareAction` (push) and `OnStartAction` (pull) generate addresses with the matching type; `OnStartAction` and `OnStartedAction` reject received addresses with another type. | `OnPrepareActionTest.Push.action_pushFlow_shouldAdvertiseSinkAddressWithoutSubmittingJob`, `OnStartActionTest.Pull.action_pullFlowWithoutAddress_shouldAdvertiseSourceAddress`, `OnStartActionTest.Push.action_pushFlowWithMissingOrInvalidAddress_shouldBeRejectedWithoutWork`, `OnStartedActionTest.Pull.action_pullFlowWithInvalidAddress_shouldBeRejectedWithoutWork`. `DP_P_HTTP_PULL` 01-01 failed at a later assertion. | Implemented but unverified |
| DPS-HTTP-003 | Optional: `TlsConfiguration` and `JettyManager` serve the transfer endpoints over HTTPS when a keystore is configured; `dataplane.transfer.url` then uses `https`. Default is plain HTTP with a warning. | `HttpsIntegrationTest.transfer_overHttps_shouldComplete`, `server_plainHttpRequestWithTlsEnabled_shouldNotBeServed`. Not the default; non-conformant unless TLS is configured. | Implemented but unverified |
| DPS-HTTP-004 | Optional: with `dataplane.transfer.require-https=true` (`HttpsRequirement`), `OnStartAction` and `OnStartedAction` reject non-HTTPS addresses with HTTP 400. Default accepts `http://`. | `OnStartActionTest` and `OnStartedActionTest`: `action_nonHttpsEndpointWithHttpsRequired_shouldBeRejectedWithoutWork`, `action_httpsEndpointWithHttpsRequired_shouldSubmitJob`, `action_httpEndpointByDefault_shouldSubmitJob`; `ConfigurationTest.Https.from_enabled_shouldRequireHttpsTransferUrl`. Not the default. | Implemented but unverified |
| DPS-HTTP-005 | Not implemented: generated addresses carry no `authorization`; `BackendService` presents no token from received addresses; the stand-in endpoints are unprotected. | Tests only show that received addresses with `authorization` are preserved (`OnStartedActionTest.Pull.action_pullFlowWithValidAddress_shouldSubmitOneJobAndPreserveAddress`). `DP_P_HTTP_PULL` 01-01 failed (`authType must be bearer`). | Not implemented |
| DPS-HTTP-006 | Received `endpointProperties` are not interpreted, so unknown properties are ignored. | No test with an unknown property; `DP_C_HTTP_PULL` 01-01 passed with Token Renewal properties. | Implemented but unverified |
| DPS-HTTP-007 | `OnStartAction` returns the pull source address at STARTED; `OnStartedAction` submits a GET job to the received endpoint. HTTPS and tokens as in DPS-HTTP-003 to 005. | `TransferIntegrationTest.Pull.transfer_pull_shouldCompleteDataFlow`, `TransferIntegrationTest.Pull.start_pullProvider_shouldAdvertiseSourceWithoutBackendJob`. | Implemented but unverified |
| DPS-HTTP-008 | `OnPrepareAction` returns the push sink address at PREPARED; `OnStartAction` submits a POST job to the received endpoint. HTTPS and tokens as in DPS-HTTP-003 to 005. | `TransferIntegrationTest.Push.transfer_push_shouldCompleteDataFlow`, `TransferIntegrationTest.Push.prepareAndStarted_pushConsumer_shouldAdvertiseSinkWithoutBackendJob`. | Implemented but unverified |
| DPS-HTTP-009 | The actions do not read `metadata`. | Action tests and TCK scenarios run without `metadata`; no dedicated test. | Implemented but unverified |
| DPS-HTTP-010 | Generated addresses are not validated against the profile schema. | None. With the default plain-HTTP transfer URL, generated addresses fail the schema's `https://` pattern. | Unresolved |
| DPS-TR-* | Token Renewal is not implemented. As requesting party, the consumer accepts and ignores renewal properties (DPS-TR-001) and does not renew tokens (DPS-TR-005, SHOULD). | `DP_C_HTTP_PULL` 01-01 passed; `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 failed because the TCK requires the optional profile ([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)). | Not implemented |
| DPS-ATC-* | Access Token Claims is not used: the example issues no access tokens. As requesting party it does not interpret received tokens (DPS-ATC-001), but it does not present them either (DPS-HTTP-005). | None. | Not implemented |

## TCK evidence by requirement

Derived from the 2026-11-30 run through the [scenario map](../../../tck/scenario-map.md). A failed scenario is listed
under every requirement it maps to, although it usually fails at one step; the
[recorded result](../README.md#recorded-tck-result) gives the cause. Every scenario additionally depends on
DPS-API-020 and DPS-MSG-018 (status polling) and on accepting the TCK's message fields. Requirements not listed have
no TCK evidence. A row with passed scenarios only is still not verified unless the scenarios and local tests together
cover the whole obligation: DPS-API-003 is the only status promoted on that basis.

| Requirement ID | Passed | Failed |
| --- | --- | --- |
| DPS-STM-002 | `DP_C_PULL` 01-01 | – |
| DPS-STM-003 | `DP_C_PULL` 01-01 | – |
| DPS-STM-004 | `DP_P_PULL` 01-01 | – |
| DPS-STM-005 | – | `DP_P_PULL` 02-01, 02-02; `DP_C_PULL` 02-01, 02-02; `DP_P_PUSH` 02-01, 02-02; `DP_C_PUSH` 02-01, 02-02 |
| DPS-STM-006 | `DP_P_PULL` 01-01; `DP_C_PUSH` 03-01 | – |
| DPS-STM-007 | `DP_P_PULL` 01-02; `DP_C_PULL` 01-02; `DP_C_PUSH` 01-02 | `DP_P_PULL` 02-02; `DP_C_PULL` 02-02; `DP_P_PUSH` 01-02, 02-02; `DP_C_PUSH` 02-02 |
| DPS-STM-011 | – | `DP_P_PULL` 04-01; `DP_C_PULL` 04-01; `DP_P_PUSH` 04-01; `DP_C_PUSH` 04-01 |
| DPS-STM-013 | `DP_P_PULL` 01-01; `DP_C_PULL` 01-01 | – |
| DPS-SEQ-001 | `DP_C_PUSH` 01-01 | – |
| DPS-SEQ-002 | – | `DP_P_PUSH` 01-01 |
| DPS-SEQ-003 | `DP_P_PULL` 01-01; `DP_C_HTTP_PULL` 01-01 | `DP_P_HTTP_PULL` 01-01 |
| DPS-SEQ-004 | – | `DP_C_PULL` 03-01; `DP_P_PUSH` 03-01 |
| DPS-API-001 | `DP_C_PULL` 01-01, 01-02; `DP_C_PUSH` 01-01; `DP_C_HTTP_PULL` 01-01 | – |
| DPS-API-002 | – | `DP_C_PULL` 04-01; `DP_C_PUSH` 04-01 |
| DPS-API-003 | `DP_C_PULL` 01-01; `DP_C_PUSH` 01-01; `DP_C_HTTP_PULL` 01-01 | – |
| DPS-API-004 | `DP_P_PULL` 01-01, 01-02 | `DP_P_PUSH` 01-01; `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 |
| DPS-API-005 | – | `DP_P_PULL` 04-01; `DP_P_PUSH` 04-01 |
| DPS-API-006 | `DP_P_PULL` 01-01, 01-02 | `DP_P_PUSH` 01-01; `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 |
| DPS-API-008 | – | `DP_P_PUSH` 01-01 |
| DPS-API-010 | `DP_C_PULL` 01-01, 01-02; `DP_C_PUSH` 01-01; `DP_C_HTTP_PULL` 01-01 | `DP_C_PULL` 02-01, 02-02; `DP_C_HTTP_PULL` 02-01 |
| DPS-API-013 | – | `DP_P_PULL` 02-01, 02-02; `DP_C_PULL` 02-01, 02-02; `DP_P_PUSH` 02-01, 02-02; `DP_C_PUSH` 02-01, 02-02 |
| DPS-API-015 | – | `DP_P_PULL` 02-01; `DP_C_PULL` 02-01; `DP_P_PUSH` 02-01; `DP_C_PUSH` 02-01 |
| DPS-API-017 | `DP_P_PULL` 01-02; `DP_C_PULL` 01-02; `DP_C_PUSH` 01-02 | `DP_P_PULL` 02-02; `DP_C_PULL` 02-02; `DP_P_PUSH` 01-02, 02-02; `DP_C_PUSH` 02-02 |
| DPS-API-019 | `DP_P_PULL` 01-01; `DP_C_PUSH` 03-01 | – |
| DPS-CB-002 | – | `DP_C_PULL` 04-01; `DP_C_PUSH` 04-01 |
| DPS-CB-003 | – | `DP_P_PULL` 04-01; `DP_P_PUSH` 04-01 |
| DPS-CB-004 | – | `DP_C_PULL` 03-01; `DP_P_PUSH` 03-01 |
| DPS-HTTP-002 | – | `DP_P_HTTP_PULL` 01-01 |
| DPS-HTTP-005 | – | `DP_P_HTTP_PULL` 01-01 |
| DPS-HTTP-007 | – | `DP_P_HTTP_PULL` 01-01 |
| DPS-TR-001 | `DP_C_HTTP_PULL` 01-01 | `DP_P_HTTP_PULL` 01-01 |
| DPS-TR-003 | – | `DP_P_HTTP_PULL` 01-01 |
| DPS-TR-007 | – | `DP_P_HTTP_PULL` 02-02 |
| DPS-TR-009 | – | `DP_P_HTTP_PULL` 02-01, 02-02 |
| DPS-TR-010 | – | `DP_P_HTTP_PULL` 01-01 |
| DPS-TR-011 | – | `DP_P_HTTP_PULL` 01-01 |
| DPS-EXT-003 | – | `DP_P_HTTP_PULL` 01-01 |

## Selected OAuth profile (DPS-OAUTH-*)

Obligations are defined in section 7.4 of the [requirements map](../../../docs/requirements-map.md); the summaries
below restate them only as context for this example's findings. DPS-OAUTH-006 (required claims) and DPS-OAUTH-007
(`jti` replay detection) are covered by the paragraph following the table. DPS-OAUTH-002 records a schema limitation
rather than an obligation of its own; the required fields it refers to are tracked under DPS-OAUTH-001.
Other profile rules remain unmapped; the TCK does not test authorization profiles. Relevant SDK reference:
[`Oauth2ClientCredentialsAuthorization`, v1.2.1](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.2.1/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/registration/Oauth2ClientCredentialsAuthorization.java).
All entries below are **Implemented but unverified** against the full pinned baseline,
with partial local evidence only and no TCK evidence.

| Requirement ID | Obligation and applicability | SDK support / implementation | Local evidence and remaining limitations |
| --- | --- | --- | --- |
| DPS-OAUTH-001 | Selected OAuth authorization object requires `type=oauth2_client_credentials`, `tokenEndpoint`, `clientId`, `clientSecret`; `jwksUri` is optional profile metadata. Applies to both registration directions. | Partial: SDK profile stores fields. `OAuthConfiguration` requires explicit local fields and both inbound/advertised JWKS URIs as a demo policy; Main registers SDK OAuth and advertises local profile. Peer profile is separately operator-supplied. | `ConfigurationTest.OAuth` (`from_missingValue_shouldFailNamingKey`, `from_blankValue_shouldFailNamingKey`, `from_invalidEndpoint_shouldFailNamingKey`, `from_httpsOrLoopbackHttpEndpoint_shouldBeAccepted`) and `OAuthIntegrationTest.registration_oauthConfigured_shouldAdvertiseOwnOAuthConfiguration` verify required local fields, URI validation and that registration advertises the data plane's own OAuth configuration, not the peer's. Profile JWKS optionality is not overridden normatively; no automatic peer JWKS binding or complete peer validation. |
| DPS-OAUTH-003 | If keys are supplied, receiving party MUST verify JWT signature using the matching `kid` key (without `kid`, MAY try keys). Applies to incoming CP tokens. | Partial: SDK/Nimbus verifies against configured inbound JWKS; not the advertised local JWKS. | `OAuthIntegrationTest.prepare_invalidAuthorization_shouldReturn401WithoutPersistingFlow` uses local JWKS and RSA-signed JWTs, rejecting wrong signature with matching `kid` and unsigned tokens. Missing-`kid`, rotation and multi-key coverage absent. |
| DPS-OAUTH-004 | JWT `sub` MUST identify issuing plane: CP token equals `controlplaneId`; DP token equals `dataplaneId`. | Partial: SDK extracts `sub`; prepare/start resolve that registered CP and save its ID. Provider owns correct plane identity mapping; callback token comes from peer token endpoint. | `OAuthIntegrationTest.prepare_validToken_shouldSelectRegisteredControlPlane` succeeds for the registered CP; rejection cases cover missing subject and valid unknown CP with HTTP 401/no flow. `callback_transferFinished_shouldAuthenticateWithPeerClientCredentials` verifies that the callback token is obtained from the registered peer token endpoint with the peer credentials; the token's claims are issued by that endpoint and not checked by the data plane. No service-account ID-to-plane-ID rewrite. |
| DPS-OAUTH-005 | Receiving parties MUST reject expired tokens. Applies to incoming JWTs. | Partial: Nimbus default temporal verification checks present `exp` with default clock skew; SDK does not require `exp` presence. | `OAuthIntegrationTest.prepare_invalidAuthorization_shouldReturn401WithoutPersistingFlow` rejects signed tokens expired beyond skew on prepare. Missing expiration is not enforced; exact skew boundary not tested. |

The profile also requires `iss`, `aud`, `iat` and `exp`, and SHOULD include `jti` with replay
detection. SDK 1.2.1 has no explicit expected issuer/audience/required issued-at/expiration
or replay policy; the user accepts these gaps for now. Main adds no claim validator.
Only SDK prepare/start authenticate; status/completed without a header still succeed.
SDK 1.2.1 strips seven characters without validating the Bearer scheme.
Other lifecycle and registration/deletion routes are unprotected.
SDK `registerOn` sends bootstrap PUT without Authorization; callback token failures can
be ignored when constructing the HTTP request, potentially sending an unauthenticated
callback. Token HTTP status and `token_type` are not validated. These are documented
limitations, not production security or verified protocol behavior.

The 2026-12-09 local test run had 85 cases, zero failures/errors/skips (37 isolated action unit cases, 21 configuration
unit cases, 9 OAuth, 3 HTTPS, 8 signaling status, 7 transfer integration cases). XML/HTML result locations are in the validation notes above.
JUnit (BOM 6.1.3) and Mockito 5.24.0 are test-only
dependencies; Mockito isolates the final backend without production interface changes.
Tests use JDK HttpServer/Nimbus, generated in-memory keys/credentials, real SDK OAuth
and direct SDK controllers, without external provider deployment. `OnCompletedActionTest` and `OnTerminateActionTest`
verify only the current no-op actions, not suspension or backend cancellation.
No TCK, provider integration or complete claims/security conformance was exercised.
