# Siglet example: requirements ledger

This ledger records how the [Siglet file sharing example](../README.md) addresses the generic [requirements
map](../../../references/requirements-map.md). Requirement IDs, obligations, and sources are defined there; this file
only tracks component support, the data path's share, and evidence.

Baseline: signaling `v1.0-RC4`, TCK `v1.3.3`, profiles commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb` (see the
[shared baseline](../../../SKILL.md#shared-baseline)). Selected profiles: the HTTP transfer profile for `http-pull`
with Token Renewal, both mapped in section 8 of the requirements map; Access Token Claims is not selected. Signaling
authorization uses Siglet's own scheme, not an authorization profile, so no profile obligations are derived (see
[Authorization profiles](#authorization-profiles)). Siglet supports the pull transfer type in both roles; requirements
whose applicability in the map is limited to push are not applicable. It supports non-finite data only, so
requirements on detecting and reporting normal completion are not applicable (DPS-CON-002). Of the transfer profiles, it
uses HTTP with Token Renewal, not Access Token Claims. Registration is handled outside Siglet, depending on the control
plane used, so the requirements on registration messages and endpoints are not applicable. Pinned sources: Siglet
`v0.1.7` (Rust SDK `dataplane-sdk` `0.1.3`) and file-sharing-app tag `0.0.1` (see
the [examples index](../../README.md#siglet)). Entries are based on reading these sources and on the [TCK run](#tck-run)
of the unmodified Siglet image, mapped to requirement IDs through the shared [scenario
map](../../../tck/scenario-map.md). The [Conformance](#conformance) chapter at the end states whether the example
conforms to this baseline and what is missing.

## Ledger

Every requirement in the map has an entry, here or in the profile sections below: a summary row and a detail
section. Add both for each requirement added to the map, and update them when the implementation, the evidence or
the baseline changes.

Abbreviations for pinned references:
[handler](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/siglet/src/handler/signaling/mod.rs) is
Siglet's signaling handler, [SDK handler](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust/blob/dataplane-sdk-v0.1.3/crates/sdk/src/core/handler.rs)
is the Rust SDK's handler trait, [router](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust/blob/dataplane-sdk-v0.1.3/crates/sdk-axum/src/router.rs)
is the Rust SDK's HTTP routes, [SDK core](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust/blob/dataplane-sdk-v0.1.3/crates/sdk/src/sdk/internal.rs)
is the Rust SDK's flow operations and callback functions (`notify_*`),
[SDK model](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust/blob/dataplane-sdk-v0.1.3/crates/sdk/src/core/model/data_flow.rs)
is its states and transitions, [SDK messages](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust/blob/dataplane-sdk-v0.1.3/crates/sdk/src/core/model/messages.rs)
and [SDK DataAddress](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust/blob/dataplane-sdk-v0.1.3/crates/sdk/src/core/model/data_address.rs)
are its message types, [auth](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/siglet/src/server/auth/mod.rs)
is Siglet's signaling authentication, and [Siglet docs](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md)
is Siglet's runtime reference. Status code 422 for a missing or wrong-typed message field comes from the JSON
extractor of the Rust SDK's web framework, axum.

<a id="sdk-api"></a>Status codes come from the Rust SDK's HTTP layer
([API](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust/blob/dataplane-sdk-v0.1.3/crates/sdk-axum/src/api.rs),
[errors](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust/blob/dataplane-sdk-v0.1.3/crates/sdk-axum/src/error.rs)):
HTTP 200 on success, 404 for an unknown flow, 409 for an existing flow, and 500 for any other error, including handler
errors for invalid input or an unsupported transfer type. Generic HTTP 4xx client errors are therefore reported as 500.

Use component support values `Handled`, `Partial`, `Application-owned`, `Not handled`, `Conflict`, or `Unresolved`. Use
status values `Unresolved`, `Not applicable`, `Not implemented`, `Implemented but unverified`, `Partially verified`, or
`Verified against the pinned baseline`. `Unresolved` marks a requirement whose assessment depends on an open question of
the requirements map; the status values are defined in
[implementation-ledger.md](../../../references/implementation-ledger.md). A partially verified entry names the parts
that are not implemented or not covered by passing evidence. A not applicable entry states why the requirement's
applicability condition does not hold.

The Basis column repeats the requirement's basis from the map. A status records implementation and evidence, not
conformance: an unused MAY option is not applicable, an unmet SHOULD is not implemented with its reason stated, and
only unmet MUST, MUST NOT, Contract or Schema requirements are conformance gaps (see
[implementation-ledger.md](../../../references/implementation-ledger.md)).

| Requirement | Basis | Status | Open gaps |
| --- | --- | --- | --- |
| [DPS-CON-001](#dps-con-001) | Contract | Implemented but unverified | Data access not exercised |
| [DPS-CON-002](#dps-con-002) | Contract | Not applicable | – |
| [DPS-CON-003](#dps-con-003) | Contract | Not applicable | – |
| [DPS-CON-004](#dps-con-004) | Contract | Implemented but unverified | Data access not exercised |
| [DPS-STM-001](#dps-stm-001) | MUST | Verified against the pinned baseline | PREPARING, STARTING not applicable |
| [DPS-STM-002](#dps-stm-002) | MUST | Verified against the pinned baseline | – |
| [DPS-STM-003](#dps-stm-003) | MUST | Verified against the pinned baseline | – |
| [DPS-STM-004](#dps-stm-004) | MUST | Verified against the pinned baseline | – |
| [DPS-STM-005](#dps-stm-005) | MUST | Partially verified | Consumer transitions with a stored token not covered |
| [DPS-STM-006](#dps-stm-006) | MUST | Verified against the pinned baseline | – |
| [DPS-STM-007](#dps-stm-007) | Contract / MAY | Partially verified | Terminate of a suspended flow fails with HTTP 500 |
| [DPS-STM-008](#dps-stm-008) | MUST NOT | Implemented but unverified | No scenario; rejections are HTTP 500 |
| [DPS-STM-009](#dps-stm-009) | Contract | Verified against the pinned baseline | PREPARING not applicable (synchronous preparation) |
| [DPS-STM-010](#dps-stm-010) | Contract | Implemented but unverified | Data access at STARTED not exercised; STARTING not applicable |
| [DPS-STM-011](#dps-stm-011) | MAY | Not applicable | Optional; synchronous only |
| [DPS-STM-012](#dps-stm-012) | MUST | Implemented but unverified | No scenario |
| [DPS-STM-013](#dps-stm-013) | MAY | Verified against the pinned baseline | – |
| [DPS-SEQ-001](#dps-seq-001) | Contract | Not applicable | – |
| [DPS-SEQ-002](#dps-seq-002) | Contract | Not applicable | – |
| [DPS-SEQ-003](#dps-seq-003) | Contract | Partially verified | Pull access at the endpoint not exercised |
| [DPS-SEQ-004](#dps-seq-004) | Contract | Verified against the pinned baseline | – |
| [DPS-SEQ-005](#dps-seq-005) | Contract | Not implemented | File sharing app verifies tokens locally; revoked tokens accepted until expiry |
| [DPS-SEQ-006](#dps-seq-006) | Contract | Not applicable | – |
| [DPS-SEQ-007](#dps-seq-007) | Contract | Not implemented | Resume issues and stores no token |
| [DPS-MSG-001](#dps-msg-001) | MUST | Not implemented | Not implemented in the component, but may be covered by deployment/configuration |
| [DPS-MSG-002](#dps-msg-002) | Contract | Verified against the pinned baseline | – |
| [DPS-MSG-003](#dps-msg-003) | Contract / Schema | Unresolved | Not required on started, suspend, resume, terminate; rejection not specified (Q-05) |
| [DPS-MSG-004](#dps-msg-004) | Contract / Schema | Partially verified | Invalid input not exercised |
| [DPS-MSG-005](#dps-msg-005) | Contract / Schema | Partially verified | Invalid input not exercised |
| [DPS-MSG-006](#dps-msg-006) | Contract / Schema | Partially verified | Invalid input not exercised |
| [DPS-MSG-007](#dps-msg-007) | MUST / Schema | Partially verified | Invalid input not exercised |
| [DPS-MSG-008](#dps-msg-008) | Contract / Schema | Partially verified | Invalid input not exercised |
| [DPS-MSG-009](#dps-msg-009) | Contract / Schema | Partially verified | Invalid input not exercised; app ignores `datasetId` |
| [DPS-MSG-010](#dps-msg-010) | Contract / Schema | Unresolved | Unsupported profile: HTTP 500; response not specified (Q-05) |
| [DPS-MSG-011](#dps-msg-011) | Contract / Schema | Unresolved | Missing `claims` accepted; rejection not specified (Q-05) |
| [DPS-MSG-012](#dps-msg-012) | Contract / Schema | Implemented but unverified | No scenario |
| [DPS-MSG-013](#dps-msg-013) | Contract / Schema | Implemented but unverified | No scenario |
| [DPS-MSG-014](#dps-msg-014) | MUST / Schema | Verified against the pinned baseline | – |
| [DPS-MSG-015](#dps-msg-015) | Contract / Schema | Verified against the pinned baseline | PREPARING, STARTING not applicable; INITIALIZED never reported |
| [DPS-MSG-016](#dps-msg-016) | Contract / Schema | Not implemented | No address on resume (DPS-SEQ-007) |
| [DPS-MSG-017](#dps-msg-017) | Contract / Schema | Verified against the pinned baseline | – |
| [DPS-MSG-018](#dps-msg-018) | Contract / Schema | Verified against the pinned baseline | – |
| [DPS-API-001](#dps-api-001) | Contract | Verified against the pinned baseline | – |
| [DPS-API-002](#dps-api-002) | MUST | Not applicable | – |
| [DPS-API-003](#dps-api-003) | MUST | Verified against the pinned baseline | – |
| [DPS-API-004](#dps-api-004) | Contract | Verified against the pinned baseline | – |
| [DPS-API-005](#dps-api-005) | MUST | Not applicable | – |
| [DPS-API-006](#dps-api-006) | MUST | Verified against the pinned baseline | – |
| [DPS-API-007](#dps-api-007) | MUST | Implemented but unverified | No scenario |
| [DPS-API-008](#dps-api-008) | Contract / Schema | Not applicable | – |
| [DPS-API-009](#dps-api-009) | MUST | Not implemented | Address on pull start accepted |
| [DPS-API-010](#dps-api-010) | Contract / MUST | Verified against the pinned baseline | – |
| [DPS-API-011](#dps-api-011) | Contract / Schema | Verified against the pinned baseline | – |
| [DPS-API-012](#dps-api-012) | SHOULD / MAY | Not applicable | – |
| [DPS-API-013](#dps-api-013) | Contract | Partially verified | Consumer suspend with a stored token not covered |
| [DPS-API-014](#dps-api-014) | Contract / Schema | Unresolved | `messageId` not required (Q-05); `reason` not exercised |
| [DPS-API-015](#dps-api-015) | Contract | Verified against the pinned baseline | – |
| [DPS-API-016](#dps-api-016) | Contract / Schema | Not implemented | Resumed address not used; `messageId` not required (Q-05) |
| [DPS-API-017](#dps-api-017) | Contract | Partially verified | Terminate of a suspended flow fails with HTTP 500 |
| [DPS-API-018](#dps-api-018) | Contract / Schema | Unresolved | `messageId` not required (Q-05); `reason` not exercised |
| [DPS-API-019](#dps-api-019) | Contract | Verified against the pinned baseline | – |
| [DPS-API-020](#dps-api-020) | Contract | Verified against the pinned baseline | – |
| [DPS-CB-001](#dps-cb-001) | MUST | Not applicable | – |
| [DPS-CB-002](#dps-cb-002) | Contract | Not applicable | – |
| [DPS-CB-003](#dps-cb-003) | Contract | Not applicable | – |
| [DPS-CB-004](#dps-cb-004) | Contract | Not applicable | – |
| [DPS-CB-005](#dps-cb-005) | Contract | Not implemented | No errored callback; no error criteria (Q-07) |
| [DPS-CB-006](#dps-cb-006) | Contract | Not applicable | – |
| [DPS-CB-007](#dps-cb-007) | Note | Not implemented | No error classification |
| [DPS-CB-008](#dps-cb-008) | MAY / Contract | Not applicable | – |
| [DPS-REG-001](#dps-reg-001) | Contract | Not applicable | – |
| [DPS-REG-002](#dps-reg-002) | Unresolved conflict | Not applicable | – |
| [DPS-REG-003](#dps-reg-003) | Contract / MAY / Schema | Not applicable | – |
| [DPS-REG-004](#dps-reg-004) | MAY / Contract | Not applicable | – |
| [DPS-REG-005](#dps-reg-005) | Contract / Schema | Not applicable | – |
| [DPS-REG-006](#dps-reg-006) | Contract / Schema | Not applicable | – |
| [DPS-REG-007](#dps-reg-007) | Contract / Schema | Not applicable | – |
| [DPS-REG-008](#dps-reg-008) | Contract / Schema | Not applicable | – |
| [DPS-REG-009](#dps-reg-009) | Contract | Not applicable | – |
| [DPS-REG-010](#dps-reg-010) | Contract / Schema | Not applicable | – |
| [DPS-REG-011](#dps-reg-011) | Contract / Schema | Not applicable | – |
| [DPS-REG-012](#dps-reg-012) | MAY | Not applicable | – |
| [DPS-REG-013](#dps-reg-013) | MAY / Contract | Not applicable | – |
| [DPS-REG-014](#dps-reg-014) | Contract | Not applicable | – |
| [DPS-REG-015](#dps-reg-015) | MUST / Contract | Not applicable | – |
| [DPS-EXT-001](#dps-ext-001) | MUST | Implemented but unverified | `@type` values not checked by any scenario |
| [DPS-EXT-002](#dps-ext-002) | Schema | Implemented but unverified | No scenario; `@type` not checked on receipt |
| [DPS-EXT-003](#dps-ext-003) | Schema | Verified against the pinned baseline | – |
| [DPS-EXT-004](#dps-ext-004) | Schema | Implemented but unverified | No scenario |
| [DPS-EXT-005](#dps-ext-005) | Schema | Not applicable | – |
| [DPS-EXT-006](#dps-ext-006) | Schema | Not applicable | – |
| [DPS-EXT-007](#dps-ext-007) | Schema | Not applicable | – |

### DPS-CON-001

- **Component support:** Partial: pull only. Handler `handle_flow` returns the configured provider endpoint with token properties on `/start` (`tokenSource = provider`). With `tokenSource = client`, `on_prepare` issues the token on the consumer side for a consumer-supplied endpoint instead, but Siglet moves no data, so push needs another component.
- **Data path (file sharing app):** Provides the pull endpoint `GET /api/dataplane/files`.
- **Evidence:** TCK run: `DP_P_PULL` 01-01 and all `DP_P_HTTP_PULL`/`DP_C_HTTP_PULL` scenarios passed; all push scenarios fail (HTTP 500). The scenario map maps no scenario to this requirement, and the TCK fetches no data. Not covered: data access at the endpoint. Push is not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-CON-002

- **Component support:** Not handled: Siglet supports non-finite data only. A flow grants access to the data endpoint until it is suspended or terminated; Siglet never ends a flow itself or treats an ongoing flow as completed.
- **Data path (file sharing app):** Serves the selected file on every request with a valid token, as ongoing API access rather than a finite transfer.
- **Evidence:** None. Not applicable: the example supports non-finite data only, so there is no defined end to distinguish. A consumer that no longer needs access ends the flow through its control plane, which terminates it at Siglet.

### DPS-CON-003

- **Component support:** Not handled: Siglet offers no back channel. Not applicable: the HTTP profile, the only one configured, defines none.
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-CON-004

- **Component support:** Handled: the SDK keeps one flow per `dataFlowId`, and Siglet ties the transitions to data access: start issues the token, and suspend and terminate revoke it, so access is granted only while the flow is STARTED. COMPLETED is reached only through an incoming `/completed`; with non-finite data, Siglet never completes a flow itself (DPS-CON-002). That resume issues no new token is recorded under DPS-SEQ-007.
- **Data path (file sharing app):** Partial: verifies tokens locally, so a revoked token is accepted until it expires; recorded under DPS-SEQ-005.
- **Evidence:** None: the TCK accesses no data.

### DPS-STM-001

- **Component support:** Partial: SDK model has all eight states, but serializes INITIALIZED as `INITIATING`. Siglet never reports it, because the SDK stores a flow only after prepare or start. PREPARING and STARTING occur only with asynchronous handlers (DPS-STM-011).
- **Data path (file sharing app):** None.
- **Evidence:** PREPARED, STARTED, SUSPENDED, COMPLETED and TERMINATED are reached in passed scenarios, see DPS-STM-002 to DPS-STM-007. PREPARING and STARTING are not applicable: prepare and start are synchronous (DPS-STM-011). Failures of individual transitions are recorded under DPS-STM-005 and DPS-STM-007.

### DPS-STM-002

- **Component support:** Handled for synchronous preparation: SDK core `prepare` stores the flow in PREPARED when handler `on_prepare` returns it. PREPARING is used only by asynchronous handlers (DPS-STM-011).
- **Data path (file sharing app):** None.
- **Evidence:** Verified by `DP_C_PULL` 01-01. Push is not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-STM-003

- **Component support:** Handled: SDK core `started` calls handler `on_started` and moves the flow to STARTED within the request.
- **Data path (file sharing app):** None.
- **Evidence:** Verified by `DP_C_PULL` 01-01. Push is not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-STM-004

- **Component support:** Handled for synchronous startup: SDK core `start` stores the flow in STARTED when handler `on_start` returns it. STARTING is used only by asynchronous handlers (DPS-STM-011).
- **Data path (file sharing app):** None.
- **Evidence:** Verified by `DP_P_PULL` 01-01. Push is not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-STM-005

- **Component support:** Handled: SDK model allows both transitions, and handler `on_suspend` succeeds whenever a token is stored (DPS-API-013). Resume uses the SDK handler's default and issues no new token (DPS-SEQ-007).
- **Data path (file sharing app):** None.
- **Evidence:** Provider pull verified by `DP_P_PULL` 02-01. `DP_C_PULL` 02-01 and 02-02 fail at suspend because the TCK sends the started notification without DataAddress ([known TCK issue 2](../../../tck/scenario-map.md#known-tck-issues)); no passing scenario covers the consumer transitions with a stored token. `DP_P_PULL` 02-02 fails at the following terminate (DPS-STM-007). Push is not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-STM-006

- **Component support:** Partial: SDK model moves STARTED to COMPLETED on an incoming `/completed` and keeps it terminal. With non-finite data, Siglet never completes a flow itself (DPS-CON-002).
- **Data path (file sharing app):** None; the app does not track the end of a transfer (DPS-CON-002).
- **Evidence:** Verified by `DP_P_PULL` 01-01. `DP_C_PUSH` 03-01 failed; push is not applicable, as Siglet supports pull only (DPS-HTTP-001). Reporting completion itself is not applicable to non-finite data (DPS-CB-004).

### DPS-STM-007

- **Component support:** Partial: SDK model allows TERMINATED from every nonterminal state. Handler `on_terminate` fails with HTTP 500 if no token is stored, which is always the case on a suspended flow, so SUSPENDED to TERMINATED fails (DPS-API-017). The SDK saves the state before calling the handler; the [memory store](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust/blob/dataplane-sdk-v0.1.3/crates/sdk/src/core/db/memory.rs) used in the TCK run ignores transactions, so TERMINATED is kept despite the error, while PostgreSQL rolls it back.
- **Data path (file sharing app):** None.
- **Evidence:** Termination of a started flow verified by `DP_P_PULL` 01-02. Failed: `DP_P_PULL` 02-02 (terminate of a suspended flow). `DP_C_PULL` 01-02 and 02-02 fail because the TCK sends the started notification without DataAddress ([known TCK issue 2](../../../tck/scenario-map.md#known-tck-issues)). Push is not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-STM-008

- **Component support:** Handled: SDK model rejects every transition out of COMPLETED and TERMINATED, except repeating the same terminal transition, which changes nothing. Rejections return HTTP 500 ([SDK API](#sdk-api)); a repeated terminate also returns HTTP 500 from handler `on_terminate`, because the token is already gone.
- **Data path (file sharing app):** None.
- **Evidence:** None: no scenario signals a terminal flow; source reading only.

### DPS-STM-009

- **Component support:** Handled for pull: handler `on_prepare` returns PREPARED synchronously; nothing is provisioned unless `tokenSource = client`, which issues a token first. PREPARING is not reported. Push receivers are not applicable (DPS-SEQ-001).
- **Data path (file sharing app):** None.
- **Evidence:** PREPARED verified by `DP_C_PULL` 01-01 (DPS-STM-002). PREPARING is not applicable: preparation is synchronous (DPS-STM-011). Push is not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-STM-010

- **Component support:** Handled for pull: handler `on_start` returns STARTED once token and DataAddress exist, and the consumer reaches STARTED after storing the received token. STARTED does not confirm that the data endpoint is reachable. STARTING is not reported.
- **Data path (file sharing app):** Serves data for valid tokens; not involved in the transition.
- **Evidence:** STARTED verified by `DP_P_PULL` 01-01 and `DP_C_PULL` 01-01 (DPS-STM-003, DPS-STM-004). Not covered: that the endpoint serves data at STARTED, since the TCK fetches no data. STARTING is not applicable: startup is synchronous (DPS-STM-011).

### DPS-STM-011

- **Component support:** Not handled: Siglet's handler completes prepare and start synchronously and sends no callbacks. The SDK accepts PREPARING and STARTING results, but returns them with HTTP 200 and no `Location` (DPS-API-002, DPS-API-005) and leaves the callbacks (`notify_prepared`, `notify_started`) to the application.
- **Data path (file sharing app):** None.
- **Evidence:** Failed: `DP_P_PULL` 04-01, `DP_C_PULL` 04-01, `DP_P_PUSH` 04-01, `DP_C_PUSH` 04-01; asynchronous transitions are an unsupported optional feature. Not applicable: the transitions are optional (MAY) and Siglet does not use them.

### DPS-STM-012

- **Component support:** Handled: SDK core performs suspend, resume, terminate, started and completed within the request. Resume could return STARTING from a custom handler; Siglet uses the default, which returns STARTED.
- **Data path (file sharing app):** None.
- **Evidence:** None: no scenario checks this; source reading only.

### DPS-STM-013

- **Component support:** Handled: handler `on_prepare` and `on_start` return PREPARED and STARTED, which the SDK returns with HTTP 200 ([SDK API](#sdk-api)); no callback is sent.
- **Data path (file sharing app):** None.
- **Evidence:** Verified for pull by `DP_P_PULL` 01-01 and `DP_C_PULL` 01-01; HTTP 200 rather than 202 is source reading only, since the TCK accepts any 2xx. Push is not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-SEQ-001

- **Component support:** Partial: with `tokenSource = client`, handler `on_prepare` returns a DataAddress with the configured endpoint and a token, but Siglet receives no data (DPS-CON-001). The example configures pull only.
- **Data path (file sharing app):** None; the app has no push receiver.
- **Evidence:** `DP_C_PUSH` 01-01 failed (HTTP 500). Not applicable: Siglet supports pull only (DPS-HTTP-001); the example advertises no push profile.

### DPS-SEQ-002

- **Component support:** Not handled: handler `on_start` ignores the start message's DataAddress, and Siglet sends no data.
- **Data path (file sharing app):** None.
- **Evidence:** `DP_P_PUSH` 01-01 failed (HTTP 500). Not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-SEQ-003

- **Component support:** Handled: provider `on_start` generates the DataAddress at STARTED; consumer `on_started` stores its token for the consumer application. That application, not part of the pinned sources, fetches the token and starts pulling.
- **Data path (file sharing app):** Provides the provider endpoint `GET /api/dataplane/files`.
- **Evidence:** Provider address verified by `DP_P_PULL` 01-01 and `DP_P_HTTP_PULL` 01-01; consumer receipt by `DP_C_HTTP_PULL` 01-01. Not covered: endpoint readiness and actual pulling, since the TCK fetches no data.

### DPS-SEQ-004

- **Component support:** Handled for the provider: it receives completion through `/completed` (DPS-API-019). The consumer never reports completion, which only finite data requires (DPS-CON-002). Push is not applicable: Siglet supports pull only (DPS-HTTP-001).
- **Data path (file sharing app):** None.
- **Evidence:** Provider receiving completion verified by `DP_P_PULL` 01-01. `DP_C_PULL` 03-01 failed: it expects the consumer to report completion of finite data, which is not applicable, as the example supports non-finite data only (DPS-CON-002). `DP_P_PUSH` 03-01 failed as well; push is not applicable.

### DPS-SEQ-005

- **Component support:** Handled: handler `on_suspend` revokes the provider token, so it can no longer be refreshed or pass Siglet's verification endpoint `/tokens/verify`; a consumer Siglet removes its cached token.
- **Data path (file sharing app):** Not handled: `SigletJwtDecoder` verifies tokens locally against Siglet's JWKS instead of through `/tokens/verify`, so a suspended flow's token stays usable until it expires (one hour by default, Siglet docs). The gap lies in the file sharing app's token verification, not in Siglet: a data path that verifies tokens through `/tokens/verify` rejects revoked tokens.
- **Evidence:** None: no scenario accesses data while suspended.

### DPS-SEQ-006

- **Component support:** Not handled: Siglet supports no push, and resume ignores a supplied DataAddress (DPS-API-016).
- **Data path (file sharing app):** None.
- **Evidence:** None: no scenario checks resumption order. Not applicable: Siglet supports pull only (DPS-HTTP-001); pull resumption is DPS-SEQ-007.

### DPS-SEQ-007

- **Component support:** Not handled: after suspend revoked the tokens, the provider's default `on_resume` returns STARTED without DataAddress or new token, and the consumer's ignores a resumed DataAddress (DPS-API-015, DPS-API-016).
- **Data path (file sharing app):** None.
- **Evidence:** None: no scenario checks resumption order or addresses.

### DPS-MSG-001

- **Component support:** Not handled: Siglet serves the signaling API over plain HTTP ([server](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/siglet/src/server/mod.rs)); HTTPS needs a TLS-terminating proxy. Siglet sends no signaling requests.
- **Data path (file sharing app):** None.
- **Evidence:** None: the TCK run uses `http://` ([known TCK issue 5](../../../tck/scenario-map.md#known-tck-issues)). Not implemented in Siglet, but may be covered by deployment: TLS termination, for example at an ingress, with the public `https://` signaling URL registered ([README](../README.md#limitations-and-observations)).

### DPS-MSG-002

- **Component support:** Handled: Siglet serves the router's participant routes, so the base URL is `<host>:8081/api/v1/{participant_context_id}`. Siglet builds no callback URLs (DPS-CB-001).
- **Data path (file sharing app):** None.
- **Evidence:** Every scenario called the routes below `http://sut:8081/api/v1/tck-participant` ([TCK evidence](#tck-evidence-by-requirement)).

### DPS-MSG-003

- **Component support:** Partial: SDK messages require a string `messageId` in prepare and start (otherwise HTTP 422 from the JSON extractor), but ignore it in the started, suspend, resume and terminate messages. Each DataFlowStatusMessage gets a new UUID `messageId`.
- **Data path (file sharing app):** None.
- **Evidence:** Valid messages accepted ([TCK evidence](#tck-evidence-by-requirement)). Not covered: missing or wrong-typed `messageId`.

### DPS-MSG-004

- **Component support:** Handled: required string in the SDK messages (otherwise HTTP 422). Siglet uses it as the issued token's `aud` and `participantId` claim.
- **Data path (file sharing app):** None.
- **Evidence:** Valid values accepted ([TCK evidence](#tck-evidence-by-requirement)). Not covered: missing or wrong-typed values.

### DPS-MSG-005

- **Component support:** Handled: required string in the SDK messages (otherwise HTTP 422). Siglet uses it as the token's `sub` and `counterPartyId` claim and binds the refresh token to it (DPS-TR-004).
- **Data path (file sharing app):** None.
- **Evidence:** Valid values accepted ([TCK evidence](#tck-evidence-by-requirement)). Not covered: missing or wrong-typed values.

### DPS-MSG-006

- **Component support:** Handled: required string in the SDK messages (otherwise HTTP 422); kept on the flow and not otherwise used.
- **Data path (file sharing app):** None.
- **Evidence:** Valid values accepted ([TCK evidence](#tck-evidence-by-requirement)). Not covered: missing or wrong-typed values.

### DPS-MSG-007

- **Component support:** Handled: required string in the SDK messages (otherwise HTTP 422); the SDK uses it as the flow ID in responses, status and routes.
- **Data path (file sharing app):** None.
- **Evidence:** Valid values accepted and returned in responses ([TCK evidence](#tck-evidence-by-requirement)). Not covered: missing or wrong-typed values.

### DPS-MSG-008

- **Component support:** Handled: required string in the SDK messages (otherwise HTTP 422); copied into the `agreementId` claim of provider tokens.
- **Data path (file sharing app):** None.
- **Evidence:** Valid values accepted ([TCK evidence](#tck-evidence-by-requirement)). Not covered: missing or wrong-typed values.

### DPS-MSG-009

- **Component support:** Handled: required string in the SDK messages (otherwise HTTP 422); copied into the `datasetId` claim of provider tokens.
- **Data path (file sharing app):** Selects the file by the `participantContextId` and `fileId` claims, not by `datasetId`; that they match is up to the control plane (see [integration guide, step 2](../README.md#2-carry-the-data-selection-in-token-claims)).
- **Evidence:** Valid values accepted ([TCK evidence](#tck-evidence-by-requirement)). Not covered: missing or wrong-typed values, and data selection.

### DPS-MSG-010

- **Component support:** Partial: required string in the SDK messages (otherwise HTTP 422). Handler `can_handle` resolves the transfer type by `profile`; an unknown profile fails with HTTP 500 (Q-05).
- **Data path (file sharing app):** None.
- **Evidence:** The configured profile URI accepted ([TCK evidence](#tck-evidence-by-requirement)). Push and short-name profiles fail with HTTP 500 ([recorded result](../README.md#recorded-tck-result)).

### DPS-MSG-011

- **Component support:** Partial: a non-object `claims` is rejected with HTTP 422, but a missing one defaults to empty. Claims are kept on the flow and reach tokens only through claim mappings (DPS-ATC-006).
- **Data path (file sharing app):** None.
- **Evidence:** Empty `claims` object accepted ([TCK evidence](#tck-evidence-by-requirement)). Not covered: other values and missing `claims`.

### DPS-MSG-012

- **Component support:** Handled: optional array of strings, empty by default; kept on the flow and available to claim mappings.
- **Data path (file sharing app):** None.
- **Evidence:** None: the TCK sends no `labels`.

### DPS-MSG-013

- **Component support:** Handled: optional object; selects endpoint mappings and feeds claim mappings when configured, and is not otherwise copied into tokens.
- **Data path (file sharing app):** The example maps `metadata.fileId` to the `fileId` claim; without it, `/start` succeeds but the app returns HTTP 404.
- **Evidence:** None: the TCK sends no `metadata`.

### DPS-MSG-014

- **Component support:** Handled: handler responses use the flow's ID; Siglet sends no callbacks.
- **Data path (file sharing app):** None.
- **Evidence:** `dataFlowId` checked in the passed prepare, start and resume responses ([TCK evidence](#tck-evidence-by-requirement)).

### DPS-MSG-015

- **Component support:** Partial: SDK model serializes states in uppercase, but names INITIALIZED `INITIATING`; Siglet never reports that state (DPS-STM-001) nor PREPARING or STARTING.
- **Data path (file sharing app):** None.
- **Evidence:** PREPARED, STARTED, SUSPENDED, COMPLETED and TERMINATED checked in the passed scenarios ([TCK evidence](#tck-evidence-by-requirement)). PREPARING and STARTING are not applicable: prepare and start are synchronous (DPS-STM-011).

### DPS-MSG-016

- **Component support:** Partial: the pull start response carries the DataAddress (DPS-SEQ-003); push preparation is not applicable (DPS-SEQ-001), and resume responses carry none (DPS-SEQ-007).
- **Data path (file sharing app):** None.
- **Evidence:** Pull start address, see DPS-SEQ-003. Not implemented: resumption addresses. Push is not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-MSG-017

- **Component support:** Handled by the SDK model (optional `error`), but Siglet never sets it, since it sends no errored callbacks (DPS-CB-005). HTTP error responses carry a generic body such as `{"error": "SDK error"}`; the cause is only logged ([SDK API](#sdk-api)).
- **Data path (file sharing app):** None.
- **Evidence:** The status messages of the passed scenarios conform: `error` is optional and not set ([TCK evidence](#tck-evidence-by-requirement)). Errored callbacks are recorded under DPS-CB-005.

### DPS-MSG-018

- **Component support:** Handled: SDK core `status` returns `dataFlowId` and `state` without `messageId`.
- **Data path (file sharing app):** None.
- **Evidence:** Status polling in every passed scenario ([TCK evidence](#tck-evidence-by-requirement)).

### DPS-API-001

- **Component support:** Handled for pull: router exposes `/prepare`; handler `on_prepare` returns PREPARED without provisioning when the transfer type's `tokenSource` is `provider`. Push is not applicable (DPS-SEQ-001).
- **Data path (file sharing app):** None.
- **Evidence:** Verified for pull by `DP_C_PULL` 01-01 and `DP_C_HTTP_PULL` 01-01. `DP_C_PULL` 01-02 fails at the later terminate, a step that exercises DPS-API-017. `DP_C_PUSH` 01-01 fails; push is not applicable, as Siglet supports pull only (DPS-HTTP-001).

### DPS-API-002

- **Component support:** Not handled: the SDK would return a PREPARING result with HTTP 200 and no `Location` ([SDK API](#sdk-api)). Not applicable: Siglet completes prepare and start synchronously (DPS-STM-011).
- **Data path (file sharing app):** None.
- **Evidence:** `DP_C_PULL` 04-01 and `DP_C_PUSH` 04-01 failed: they require asynchronous preparation, an unsupported optional feature.

### DPS-API-003

- **Component support:** Handled for synchronous preparation: handler `on_prepare` returns PREPARED; the SDK returns it with HTTP 200 ([SDK API](#sdk-api)).
- **Data path (file sharing app):** None.
- **Evidence:** Pull verified by `DP_C_PULL` 01-01 and `DP_C_HTTP_PULL` 01-01; `DP_C_PUSH` 01-01 fails (HTTP 500); push is not applicable, as Siglet supports pull only (DPS-HTTP-001). See [TCK evidence](#tck-evidence-by-requirement).

### DPS-API-004

- **Component support:** Handled for pull: router exposes `/start`; handler `on_start` resolves the transfer type and returns the pull DataAddress. Push is not applicable (DPS-SEQ-002).
- **Data path (file sharing app):** None.
- **Evidence:** Pull verified by `DP_P_PULL` 01-01, 01-02 and `DP_P_HTTP_PULL` 01-01, 02-01, 02-02. `DP_P_PUSH` 01-01 failed; push is not applicable, as Siglet supports pull only (DPS-HTTP-001).

### DPS-API-005

- **Component support:** Not handled: the SDK would return a STARTING result with HTTP 200 and no `Location` ([SDK API](#sdk-api)). Not applicable: Siglet completes prepare and start synchronously (DPS-STM-011).
- **Data path (file sharing app):** None.
- **Evidence:** `DP_P_PULL` 04-01 and `DP_P_PUSH` 04-01 failed: they require asynchronous startup, an unsupported optional feature.

### DPS-API-006

- **Component support:** Handled for synchronous startup: handler `on_start` returns STARTED with the DataAddress; the SDK returns it with HTTP 200 ([SDK API](#sdk-api)).
- **Data path (file sharing app):** None.
- **Evidence:** Pull verified by `DP_P_PULL` 01-01, 01-02 and `DP_P_HTTP_PULL` 01-01, 02-01, 02-02; `DP_P_PUSH` 01-01 fails (HTTP 500); push is not applicable, as Siglet supports pull only (DPS-HTTP-001). See [TCK evidence](#tck-evidence-by-requirement).

### DPS-API-007

- **Component support:** Handled: the SDK's flow repository rejects an existing `dataFlowId`, returned as HTTP 409 ([SDK API](#sdk-api)). Handler `on_start` runs first, so Siglet stores a token pair that is never returned.
- **Data path (file sharing app):** None.
- **Evidence:** None: not exercised by the TCK; source reading only.

### DPS-API-008

- **Component support:** Not handled: the SDK keeps the DataAddress on the flow, but handler `on_start` ignores it (DPS-SEQ-002).
- **Data path (file sharing app):** None.
- **Evidence:** `DP_P_PUSH` 01-01 failed (HTTP 500). Not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-API-009

- **Component support:** Not handled: neither the SDK nor handler `on_start` rejects a DataAddress on a pull start; it is kept on the flow and ignored.
- **Data path (file sharing app):** None.
- **Evidence:** None: not exercised by the TCK.

### DPS-API-010

- **Component support:** Handled: router exposes `/started`; handler `on_started` moves the flow to STARTED and, when a DataAddress is present, stores the provider token for the consumer application. A notification without DataAddress is accepted. That addresses without the optional Token Renewal properties are rejected is recorded under DPS-TR-001.
- **Data path (file sharing app):** None.
- **Evidence:** Started notifications with a renewable pull address verified by `DP_C_PULL` 01-01 and `DP_C_HTTP_PULL` 01-01, 02-01. The failed pull scenarios fail at a later suspend or terminate step (DPS-API-013, DPS-API-017); push is not applicable. See [TCK evidence](#tck-evidence-by-requirement).

### DPS-API-011

- **Component support:** Partial: handler `on_started` uses a supplied pull address (DPS-SEQ-003) and accepts a notification without one. Push is not applicable.
- **Data path (file sharing app):** None.
- **Evidence:** A pull address is used (`DP_C_HTTP_PULL` 01-01, see DPS-SEQ-003), and a notification without one is accepted (`DP_C_PULL` 01-01). `DP_C_PUSH` 01-01 failed at prepare (HTTP 500); push is not applicable, as Siglet supports pull only (DPS-HTTP-001).

### DPS-API-012

- **Component support:** Not handled: Siglet receives no data, and the example configures no push receiver.
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-API-013

- **Component support:** Handled: router exposes `/suspend`; handler `on_suspend` revokes the provider's token or removes the consumer's cached token. It fails with HTTP 500 only if no token is stored: after a resume, which issues no new token (DPS-SEQ-007), or on a consumer flow whose started notification carried no DataAddress.
- **Data path (file sharing app):** None; locally verified tokens stay valid until expiry (DPS-SEQ-005).
- **Evidence:** Provider suspension verified by `DP_P_PULL` 02-01. `DP_C_PULL` 02-01 and 02-02 fail because the TCK sends the started notification without DataAddress ([known TCK issue 2](../../../tck/scenario-map.md#known-tck-issues)), so no token is stored; no passing scenario covers consumer suspension with a stored token. `DP_P_PULL` 02-02 fails at the following terminate (DPS-API-017). Push is not applicable.

### DPS-API-014

- **Component support:** Handled: the SDK reads an optional string `reason` (otherwise HTTP 422) and keeps it on the flow; `messageId` is ignored (DPS-MSG-003).
- **Data path (file sharing app):** None.
- **Evidence:** None mapped; the suspend scenarios send no `reason`.

### DPS-API-015

- **Component support:** Partial: router exposes `/resume`; Siglet uses the SDK handler's default `on_resume`, which returns STARTED without issuing a new token.
- **Data path (file sharing app):** None.
- **Evidence:** Resumption to STARTED verified by `DP_P_PULL` 02-01; `DP_C_PULL` 02-01 fails at the preceding suspend, a step that exercises DPS-API-013. That resume does not restore data access is recorded under DPS-SEQ-007.

### DPS-API-016

- **Component support:** Partial: the SDK reads an optional DataAddress and sets it on the flow, but Siglet's default `on_resume` ignores it, so no token is stored from it (DPS-SEQ-006, DPS-SEQ-007). `messageId` is ignored.
- **Data path (file sharing app):** None.
- **Evidence:** None: no scenario checks a resumed address.

### DPS-API-017

- **Component support:** Partial: router exposes `/terminate`; handler `on_terminate` revokes the token or removes the cached one, and fails with HTTP 500 if none is stored. This always happens on a suspended flow, because suspend already removed the token, independently of resumption. It also happens after a resume, which issues no new token (DPS-SEQ-007), and on a consumer flow whose started notification carried no DataAddress.
- **Data path (file sharing app):** None; locally verified tokens stay valid until expiry (DPS-SEQ-005).
- **Evidence:** Termination of a started flow verified by `DP_P_PULL` 01-02. Termination of a suspended flow fails with HTTP 500 (`DP_P_PULL` 02-02: start, suspend, terminate). `DP_C_PULL` 01-02 and 02-02 fail because the TCK sends the started notification without DataAddress ([known TCK issue 2](../../../tck/scenario-map.md#known-tck-issues)). Push is not applicable.

### DPS-API-018

- **Component support:** Handled: the SDK reads an optional string `reason` (otherwise HTTP 422) and keeps it on the flow; `messageId` is ignored (DPS-MSG-003).
- **Data path (file sharing app):** None.
- **Evidence:** None mapped; the terminate scenarios send no `reason`.

### DPS-API-019

- **Component support:** Partial: router exposes `/completed`; Siglet uses the SDK handler's default `on_completed` (no action).
- **Data path (file sharing app):** None.
- **Evidence:** Verified for pull by `DP_P_PULL` 01-01; `DP_C_PUSH` 03-01 fails; push is not applicable, as Siglet supports pull only (DPS-HTTP-001). See [TCK evidence](#tck-evidence-by-requirement).

### DPS-API-020

- **Component support:** Handled: router exposes `GET /status`; SDK core `status` returns a DataFlowStatusResponseMessage with HTTP 200, or HTTP 404 for an unknown flow.
- **Data path (file sharing app):** None.
- **Evidence:** Status polling in every passed scenario ([TCK evidence](#tck-evidence-by-requirement)); HTTP 404 is source reading only.

### DPS-CB-001

- **Component support:** Partial: the SDK's callback functions (`notify_*`) build the path from the flow ID, but Siglet calls none of them, and its control-plane URL is a placeholder (DPS-REG-010). Siglet retrieves no agreements.
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: Siglet sends no callbacks and retrieves no agreements; the missing callbacks are recorded under DPS-CB-004 and DPS-CB-005.

### DPS-CB-002

- **Component support:** Not handled: Siglet does not call `notify_prepared`. Not applicable: Siglet completes prepare and start synchronously (DPS-STM-011).
- **Data path (file sharing app):** None.
- **Evidence:** `DP_C_PULL` 04-01 and `DP_C_PUSH` 04-01 failed: they require asynchronous preparation, an unsupported optional feature.

### DPS-CB-003

- **Component support:** Not handled: Siglet does not call `notify_started`. Not applicable: Siglet completes prepare and start synchronously (DPS-STM-011).
- **Data path (file sharing app):** None.
- **Evidence:** `DP_P_PULL` 04-01 and `DP_P_PUSH` 04-01 failed: they require asynchronous startup, an unsupported optional feature.

### DPS-CB-004

- **Component support:** Not handled: Siglet does not call the SDK's callback functions (`notify_*`), so it never signals COMPLETED.
- **Data path (file sharing app):** None.
- **Evidence:** TCK run: `DP_C_PULL` 03-01 failed (no COMPLETED callback). Not applicable: the example supports non-finite data only (DPS-CON-002), which has no normal completion to signal.

### DPS-CB-005

- **Component support:** Not handled: Siglet does not call `notify_errored` and defines no non-recoverable errors (Q-07).
- **Data path (file sharing app):** None; errors are only returned to the requesting client.
- **Evidence:** None.

### DPS-CB-006

- **Component support:** Conflict in the SDK: `notify_errored` moves the flow to TERMINATED. Not applicable: Siglet sends no errored callbacks (DPS-CB-005).
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-CB-007

- **Component support:** Not handled: Siglet classifies and reports no transfer errors (DPS-CB-005).
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-CB-008

- **Component support:** Not handled: Siglet retrieves no agreements, and the SDK has no client for it. Not applicable: the example does not use agreement retrieval.
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-REG-001

- **Component support:** Not handled: Siglet sends no registrations; registration is handled outside Siglet, depending on the control plane used. An update must replace the complete registration. Siglet accepts no control-plane registrations (DPS-REG-010).
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: Siglet neither registers itself nor offers a registration endpoint; registration is handled outside Siglet, depending on the control plane used, for example through its configuration or by an operator through its API. The specification permits this (DPS-REG-009 and DPS-REG-013 are optional).

### DPS-REG-002

- **Component support:** Not handled: Siglet sends no registrations; registration is handled outside Siglet, depending on the control plane used. Whether it includes `authorization` depends on the control plane; the prose/schema conflict is unresolved (Q-03).
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: Siglet neither registers itself nor offers a registration endpoint; registration is handled outside Siglet, depending on the control plane used, for example through its configuration or by an operator through its API. The specification permits this (DPS-REG-009 and DPS-REG-013 are optional).

### DPS-REG-003

- **Component support:** Not handled: Siglet sends no registrations; registration is handled outside Siglet, depending on the control plane used. Siglet's signaling scheme is no defined authorization profile, so no `type` names it (see [Authorization profiles](#authorization-profiles)).
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: Siglet neither registers itself nor offers a registration endpoint; registration is handled outside Siglet, depending on the control plane used, for example through its configuration or by an operator through its API. The specification permits this (DPS-REG-009 and DPS-REG-013 are optional).

### DPS-REG-004

- **Component support:** Not handled: Siglet is no registration client and offers no registration endpoint. Not applicable: registration is handled outside Siglet, depending on the control plane used.
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-REG-005

- **Component support:** Not handled: Siglet sends no registrations; registration is handled outside Siglet, depending on the control plane used. Whoever registers Siglet chooses the `dataplaneId`; the handler's constant `dataplane-1` is unused ([assembly](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/siglet/src/assembly/mod.rs)).
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: Siglet neither registers itself nor offers a registration endpoint; registration is handled outside Siglet, depending on the control plane used, for example through its configuration or by an operator through its API. The specification permits this (DPS-REG-009 and DPS-REG-013 are optional).

### DPS-REG-006

- **Component support:** Not handled: Siglet sends no registrations; registration is handled outside Siglet, depending on the control plane used. The signaling endpoint is `<host>:8081/api/v1/{participant_context_id}`, one per participant context; HTTPS needs a TLS proxy (DPS-MSG-001).
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: Siglet neither registers itself nor offers a registration endpoint; registration is handled outside Siglet, depending on the control plane used, for example through its configuration or by an operator through its API. The specification permits this (DPS-REG-009 and DPS-REG-013 are optional).

### DPS-REG-007

- **Component support:** Not handled: Siglet sends no registrations; registration is handled outside Siglet, depending on the control plane used. Only `http-pull` should be registered, the only transfer type supported here (DPS-HTTP-001).
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: Siglet neither registers itself nor offers a registration endpoint; registration is handled outside Siglet, depending on the control plane used, for example through its configuration or by an operator through its API. The specification permits this (DPS-REG-009 and DPS-REG-013 are optional).

### DPS-REG-008

- **Component support:** Not handled: Siglet sends no registrations; registration is handled outside Siglet, depending on the control plane used. Siglet defines no registration labels.
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: Siglet neither registers itself nor offers a registration endpoint; registration is handled outside Siglet, depending on the control plane used, for example through its configuration or by an operator through its API. The specification permits this (DPS-REG-009 and DPS-REG-013 are optional).

### DPS-REG-009

- **Component support:** Not handled: Siglet has no registration client. Not applicable: Siglet does not register itself; registration is handled outside Siglet, depending on the control plane used.
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-REG-010

- **Component support:** Not handled: Siglet supports no control-plane registration: auth assigns each participant context a placeholder control plane with the participant context ID as ID and `http://example.org` as URL. Not applicable: no registration mechanism is offered. As a consequence, callbacks could not reach a control plane (DPS-CB-001).
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-REG-011

- **Component support:** Not handled: Siglet supports no control-plane registration (DPS-REG-010). Not applicable: no registration mechanism is offered.
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-REG-012

- **Component support:** Not handled: Siglet's configuration has no control-plane settings, although the SDK has a control-plane repository (DPS-REG-010). Not applicable: this optional mechanism is not offered.
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-REG-013

- **Component support:** Not handled: neither Siglet nor the router exposes `/controlplanes`. Not applicable: endpoint registration is not offered.
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-REG-014

- **Component support:** Not handled: no `/controlplanes` endpoint (DPS-REG-013). Not applicable: endpoint registration is not offered.
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-REG-015

- **Component support:** Not handled: no `/controlplanes` endpoint (DPS-REG-013). Not applicable: endpoint registration is not offered.
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-EXT-001

- **Component support:** Handled: the SDK DataAddress serializes `@type` `DataAddress`, `endpointType`, `endpoint` and `endpointProperties`, each with `@type` `EndpointProperty`, `name` and `value`, and reads received addresses in the same format (DPS-EXT-002, DPS-EXT-004).
- **Data path (file sharing app):** None.
- **Evidence:** None: `DP_P_HTTP_PULL` 01-01 checks the issued address's `endpointType`, `endpoint` and property values, and `DP_C_HTTP_PULL` 01-01 has Siglet accept an address, but no scenario checks the `@type` members; the scenario map lists DataAddress serialization as [not exercised](../../../tck/scenario-map.md#not-exercised).

### DPS-EXT-002

- **Component support:** Handled for issuing: `@type` `DataAddress`, `endpointType` and `endpoint` are always set. On receipt, a missing `@type` defaults to `DataAddress`, other values are accepted, and `endpoint` is required.
- **Data path (file sharing app):** None.
- **Evidence:** None: not exercised by the TCK.

### DPS-EXT-003

- **Component support:** Handled: issued addresses always carry five endpoint properties. The SDK would serialize an empty array for an address without properties; Siglet issues none.
- **Data path (file sharing app):** None.
- **Evidence:** `DP_P_HTTP_PULL` 01-01 passed.

### DPS-EXT-004

- **Component support:** Handled: endpoint properties serialize with `@type` `EndpointProperty`, `name` and `value`.
- **Data path (file sharing app):** None.
- **Evidence:** None: not exercised by the TCK.

### DPS-EXT-005

- **Component support:** Not handled. Not applicable: Siglet retrieves no agreements (DPS-CB-008).
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-EXT-006

- **Component support:** Not handled. Not applicable: Siglet retrieves no agreements (DPS-CB-008).
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-EXT-007

- **Component support:** Not handled. Not applicable: Siglet retrieves no agreements (DPS-CB-008).
- **Data path (file sharing app):** None.
- **Evidence:** None.

## Authorization profiles

The DPS-OAUTH-* entries of the requirements map apply only to implementations that select the
`oauth2_client_credentials` profile. Siglet does not: authorization profiles are optional, and Siglet uses its own
JWT scheme, close to the receiver side of the `oauth2_token_exchange` profile but without claiming it; see
[Signaling authorization](../README.md#signaling-authorization). The DPS-OAUTH-* entries below are therefore not
applicable; they note Siglet's comparable behavior. The `oauth2_token_exchange` profile is not mapped in the
requirements map; as Siglet does not claim it, no obligations are derived for it. Observations for Siglet's scheme:

- Signaling JWTs are verified against a statically configured JWKS; `aud` must equal the configured audience, `scope`
  must contain `dplane-signaling`, `sub` must equal the participant context ID in the path, and `iss` is checked only
  if configured ([Siglet docs](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md#signaling-api-authentication)).
- Siglet rejects expired signaling tokens (Siglet docs). The file sharing app rejects expired Siglet access tokens on
  the data path (`SecurityConfigurationIntegrationTest.expiredSigletToken_shouldBeRejected`); data-path tokens are
  outside the signaling authorization profiles.
- The TCK run enables signaling authorization, but the pinned TCK has no authorization scenarios.

| Requirement | Basis | Status | Open gaps |
| --- | --- | --- | --- |
| [DPS-OAUTH-001](#dps-oauth-001) | Contract | Not applicable | – |
| [DPS-OAUTH-002](#dps-oauth-002) | Schema | Not applicable | – |
| [DPS-OAUTH-003](#dps-oauth-003) | MUST / MAY | Not applicable | – |
| [DPS-OAUTH-004](#dps-oauth-004) | MUST | Not applicable | – |
| [DPS-OAUTH-005](#dps-oauth-005) | MUST | Not applicable | – |
| [DPS-OAUTH-006](#dps-oauth-006) | MUST | Not applicable | – |
| [DPS-OAUTH-007](#dps-oauth-007) | SHOULD | Not applicable | – |

### DPS-OAUTH-001

- **Component support:** Not handled: Siglet reads no authorization object; signaling keys come from a configured JWKS URL. Not applicable: Siglet does not select `oauth2_client_credentials`.
- **Data path (file sharing app):** None.
- **Evidence:** None: the pinned TCK has no authorization-profile scenarios.

### DPS-OAUTH-002

- **Component support:** Not handled: Siglet validates no AuthorizationEntry. Not applicable: Siglet does not select `oauth2_client_credentials`.
- **Data path (file sharing app):** None.
- **Evidence:** None: the pinned TCK has no authorization-profile scenarios.

### DPS-OAUTH-003

- **Component support:** Not handled: Siglet's own scheme verifies the signature with the configured JWKS key whose `kid` matches and rejects JWTs without `kid` (Siglet docs). Not applicable: Siglet does not select `oauth2_client_credentials`.
- **Data path (file sharing app):** None.
- **Evidence:** None: the pinned TCK has no authorization-profile scenarios.

### DPS-OAUTH-004

- **Component support:** Not handled: Siglet's own scheme requires `sub` to equal the participant context ID in the path, not a `controlplaneId`; Siglet issues no signaling tokens. Not applicable: Siglet does not select `oauth2_client_credentials`.
- **Data path (file sharing app):** None.
- **Evidence:** None: the pinned TCK has no authorization-profile scenarios.

### DPS-OAUTH-005

- **Component support:** Not handled under this profile; Siglet's own scheme rejects expired signaling tokens with HTTP 401 (Siglet docs). Not applicable: Siglet does not select `oauth2_client_credentials`.
- **Data path (file sharing app):** None.
- **Evidence:** None: the pinned TCK has no authorization-profile scenarios.

### DPS-OAUTH-006

- **Component support:** Not handled: Siglet's own scheme requires `exp`, `aud` and `scope`, `iss` only if configured, and not `iat` (auth). Not applicable: Siglet does not select `oauth2_client_credentials`.
- **Data path (file sharing app):** None.
- **Evidence:** None: the pinned TCK has no authorization-profile scenarios.

### DPS-OAUTH-007

- **Component support:** Not handled: Siglet does not check `jti` (auth). Not applicable: Siglet does not select `oauth2_client_credentials`.
- **Data path (file sharing app):** None.
- **Evidence:** None: the pinned TCK has no authorization-profile scenarios.

## HTTP transfer profile

Obligations are defined in section 8 of the [requirements map](../../../references/requirements-map.md). Siglet issues
and receives HTTP-profile DataAddresses with Token Renewal; it does not move data. Token generation, renewal and the
refresh client are in Siglet's dependency [facet](https://docs.rs/crate/dsdk-facet-core/0.1.1/source/src/)
(`dsdk-facet-core` `0.1.1`, pinned by Siglet's `Cargo.lock`). The file sharing app is the receiving application for pull
and verifies Siglet's tokens itself (`SigletJwtDecoder`). Entries describe Siglet's default renewal mode; in
`tx_renewal_support` mode, Siglet uses Tractus-X/EDC property names instead, which neither profile schema allows.

Siglet does not select the optional Access Token Claims profile (section 8.3), so DPS-ATC-001 to DPS-ATC-011 and
DPS-TR-002 are not applicable. Its tokens carry its own claim set: `iss`, `sub`, `aud`, `iat`, `exp`, `jti`, for
`tokenSource = provider` also `agreementId` and `datasetId`, and the configured
[claim mappings](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md#claim-mapping). Claim
mappings can add further claims, for example `flow.id` as `dataFlowId`. The entries below record how the tokens
compare with the profile for an implementation that considers selecting it.

| Requirement | Basis | Status | Open gaps |
| --- | --- | --- | --- |
| [DPS-HTTP-001](#dps-http-001) | Contract / MUST NOT | Not applicable | – |
| [DPS-HTTP-002](#dps-http-002) | MUST | Verified against the pinned baseline | – |
| [DPS-HTTP-003](#dps-http-003) | MUST | Not implemented | Not implemented in the component, but may be covered by deployment/configuration |
| [DPS-HTTP-004](#dps-http-004) | MUST | Not implemented | Not implemented in the example: no consumer application checks the scheme |
| [DPS-HTTP-005](#dps-http-005) | Contract / MUST | Partially verified | Presenting and accepting not covered |
| [DPS-HTTP-006](#dps-http-006) | MUST | Implemented but unverified | No scenario mapped |
| [DPS-HTTP-007](#dps-http-007) | MUST | Partially verified | HTTPS (DPS-HTTP-003): not implemented in the component, but may be covered by deployment/configuration |
| [DPS-HTTP-008](#dps-http-008) | MUST | Not applicable | – |
| [DPS-HTTP-009](#dps-http-009) | MUST NOT | Implemented but unverified | No scenario mapped |
| [DPS-HTTP-010](#dps-http-010) | Schema | Not implemented | Property names (Q-08); `https://` not implemented in the component, but may be covered by deployment/configuration |
| [DPS-TR-001](#dps-tr-001) | MAY / MUST | Partially verified | Addresses without the optional renewal properties rejected on receipt |
| [DPS-TR-002](#dps-tr-002) | MUST | Not applicable | – |
| [DPS-TR-003](#dps-tr-003) | MUST | Verified against the pinned baseline | – |
| [DPS-TR-004](#dps-tr-004) | MUST | Unresolved | Bound to `counterPartyId`, a DID only if used (Q-10); no scenario |
| [DPS-TR-005](#dps-tr-005) | SHOULD | Implemented but unverified | No scenario |
| [DPS-TR-006](#dps-tr-006) | MUST | Not implemented | Not implemented in the component, but may be covered by deployment/configuration |
| [DPS-TR-007](#dps-tr-007) | MUST | Implemented but unverified | Siglet's client not tested |
| [DPS-TR-008](#dps-tr-008) | SHOULD | Implemented but unverified | No scenario |
| [DPS-TR-009](#dps-tr-009) | MUST / SHOULD | Partially verified | Invalid signature and DID mismatch (MUST) not covered |
| [DPS-TR-010](#dps-tr-010) | MUST | Verified against the pinned baseline | – |
| [DPS-TR-011](#dps-tr-011) | Schema | Partially verified | Property names (Q-08); `https://` not implemented in the component, but may be covered by deployment/configuration |
| [DPS-ATC-001](#dps-atc-001) | MUST / MUST NOT | Not applicable | – |
| [DPS-ATC-002](#dps-atc-002) | MUST / SHOULD / MAY | Not applicable | – |
| [DPS-ATC-003](#dps-atc-003) | MUST | Not applicable | – |
| [DPS-ATC-004](#dps-atc-004) | MUST | Not applicable | – |
| [DPS-ATC-005](#dps-atc-005) | MUST | Not applicable | – |
| [DPS-ATC-006](#dps-atc-006) | MAY / MUST / MUST NOT / SHOULD | Not applicable | – |
| [DPS-ATC-007](#dps-atc-007) | MAY / MUST NOT | Not applicable | – |
| [DPS-ATC-008](#dps-atc-008) | MUST / MUST NOT / MAY | Not applicable | – |
| [DPS-ATC-009](#dps-atc-009) | MAY / MUST / SHOULD | Not applicable | – |
| [DPS-ATC-010](#dps-atc-010) | SHOULD | Not applicable | – |
| [DPS-ATC-011](#dps-atc-011) | MUST | Not applicable | – |

### DPS-HTTP-001

- **Component support:** Not handled: Siglet does not register with the control plane; registration is handled outside Siglet, depending on the control plane used, which also determines the registered `profiles`. Because Siglet moves no data, only `http-pull` should be registered unless another component provides push (DPS-CON-001). The handler selects the transfer type by `flow.profile`.
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: Siglet neither registers itself nor offers a registration endpoint; registration is handled outside Siglet, depending on the control plane used, for example through its configuration or by an operator through its API. The specification permits this (DPS-REG-009 and DPS-REG-013 are optional).

### DPS-HTTP-002

- **Component support:** Partial: the issued `endpointType` is copied from configuration and only checked to be nonempty; the example configures `http-pull`.
- **Data path (file sharing app):** None.
- **Evidence:** `DP_P_HTTP_PULL` 01-01 passed with the example's configuration; Siglet does not enforce the value, so it depends on configuration. Push is not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-HTTP-003

- **Component support:** Not handled: Siglet issues the configured `endpoint` without checking its scheme, and the app serves plain HTTP; the example's TCK and JAD configurations use `http://`.
- **Data path (file sharing app):** Serves `GET /api/dataplane/files`; TLS depends on the deployment.
- **Evidence:** None. Not implemented in the component, but may be covered by deployment and configuration: TLS termination for the app, for example at an ingress, with its public `https://` URL configured as the transfer type's endpoint ([README](../README.md#limitations-and-observations)).

### DPS-HTTP-004

- **Component support:** Application-owned: Siglet does not claim support for the HTTP profile and does not check the scheme of a received `endpoint`; it passes the DataAddress to the consumer application. Facet only restricts `refreshEndpoint` to HTTPS, unless `allow_http` is set, as in the example.
- **Data path (file sharing app):** Not implemented: the file sharing app is provider-only, and the example contains no consumer application. A consumer application built on Siglet must check the scheme of the `endpoint` it obtains from Siglet and refuse to use a non-HTTPS endpoint.
- **Evidence:** None.
### DPS-HTTP-005

- **Component support:** Handled for issuing: issued addresses carry `authorization` with `authType` `bearer`. Presenting the token on the consumer side is up to the consumer application.
- **Data path (file sharing app):** Accepts the bearer token through Spring's resource server.
- **Evidence:** Issuing verified by `DP_P_HTTP_PULL` 01-01. Presenting the token (requesting party) and accepting it (file sharing app) are not exercised by the TCK.

### DPS-HTTP-006

- **Component support:** Handled: the Rust SDK reads endpoint properties by name and ignores others.
- **Data path (file sharing app):** None.
- **Evidence:** None: the scenario map maps no scenario to this requirement.

### DPS-HTTP-007

- **Component support:** Partial: handler `on_start` returns the configured endpoint and a token at STARTED; HTTPS is not enforced (DPS-HTTP-003).
- **Data path (file sharing app):** Provides the pull endpoint.
- **Evidence:** Address at STARTED verified by `DP_P_HTTP_PULL` 01-01 (address only). HTTPS is not implemented in the component, but may be covered by deployment and configuration (DPS-HTTP-003).

### DPS-HTTP-008

- **Component support:** Partial: with `tokenSource = client`, handler `on_prepare` returns a consumer address with a token, but Siglet moves no data (DPS-CON-001).
- **Data path (file sharing app):** None.
- **Evidence:** Push scenarios failed (HTTP 500). Not applicable: Siglet supports pull only (DPS-HTTP-001).

### DPS-HTTP-009

- **Component support:** Handled: `metadata` is only used for optional endpoint mappings; when mappings are configured and none matches, the flow fails.
- **Data path (file sharing app):** None.
- **Evidence:** None: the scenario map maps no scenario to this requirement. The TCK scenarios send no `metadata` and the TCK configuration has no endpoint mappings.

### DPS-HTTP-010

- **Component support:** Conflict: issued addresses contain Token Renewal properties outside the HTTP schema's property names (Q-08). Their `endpoint` and `refreshEndpoint` are configured URLs, `https://` only if so configured (DPS-HTTP-003, DPS-TR-006).
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-TR-001

- **Component support:** Partial: issued addresses always carry `refreshToken`, `expiresIn` and `refreshEndpoint`. Conflict on receipt: handler `read_renewal_properties` rejects a started notification without `authorization`, `refreshToken`, `refreshEndpoint` or `expiresIn`, instead of treating them as optional.
- **Data path (file sharing app):** None.
- **Evidence:** Issued properties verified by `DP_P_HTTP_PULL` 01-01; accepting them on receipt by `DP_C_HTTP_PULL` 01-01. Not implemented: treating them as optional on receipt. `DP_C_HTTP_PULL` 02-01 passed only because of that rejection ([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)).

### DPS-TR-002

- **Component support:** Handled: `expiresIn` and `exp` both derive from the configured token duration, computed in separate calls.
- **Data path (file sharing app):** None.
- **Evidence:** None: no scenario compares `expiresIn` with `exp`; based on source reading only. Not applicable: the Access Token Claims profile is not selected (see [HTTP transfer profile](#http-transfer-profile)).

### DPS-TR-003

- **Component support:** Handled: Siglet's refresh handler accepts only the `refresh_token` grant.
- **Data path (file sharing app):** None.
- **Evidence:** `DP_P_HTTP_PULL` 01-01 passed: a `refresh_token` grant returns a new access token.

### DPS-TR-004

- **Component support:** Partial: the refresh token is bound to the flow's `counterPartyId`, a DID only if the control plane uses DIDs (Q-10).
- **Data path (file sharing app):** None.
- **Evidence:** None: no scenario presents a refresh token bound to another participant; based on source reading only.

### DPS-TR-005

- **Component support:** Handled: the consumer stores the token; facet's token client refreshes it before expiry.
- **Data path (file sharing app):** Retrieves the current token from Siglet.
- **Evidence:** None: no scenario lets a token expire on the consumer; based on source reading only.

### DPS-TR-006

- **Component support:** Partial: facet's client sends refresh requests over HTTPS only unless `allow_http` is set; Siglet serves its own refresh endpoint over plain HTTP and advertises the configured URL without checking its scheme. The example uses `http://` with `allow_http`.
- **Data path (file sharing app):** None.
- **Evidence:** None. Not implemented in the component, but may be covered by deployment and configuration: TLS termination for the refresh endpoint with its public `https://` URL configured, and `allow_http` unset ([README](../README.md#limitations-and-observations)).

### DPS-TR-007

- **Component support:** Handled: facet's client signs a JWT with `kid`, `iss` and `sub` set to the participant ID, `aud` set to the counterparty ID, and a `token` claim; these are DIDs only if the participant IDs are (Q-10).
- **Data path (file sharing app):** None.
- **Evidence:** None for Siglet's client: the mapped `DP_P_HTTP_PULL` 02-02 passed, but it tests how Siglet as provider validates the TCK's client token.

### DPS-TR-008

- **Component support:** Handled: facet's client uses a rotated refresh token and coordinates concurrent refreshes with a lock; the provider always rotates.
- **Data path (file sharing app):** None.
- **Evidence:** None: no scenario rotates refresh tokens or refreshes concurrently; based on source reading only.

### DPS-TR-009

- **Component support:** Handled: facet's verifier requires `kid`, resolves the key from `iss` through did:web, checks `aud`, and compares `iss`, `sub` and `token` with the bound refresh token.
- **Data path (file sharing app):** None.
- **Evidence:** A valid request, with the key resolved from `iss`, is accepted (`DP_P_HTTP_PULL` 01-01); an unknown refresh token and a wrong `aud` are rejected (02-01, 02-02). Not covered: rejection for an invalid signature or `kid`, and for a client DID that differs from the bound one.

### DPS-TR-010

- **Component support:** Handled: the refresh response carries `access_token`, `refresh_token`, `token_type` and `expires_in`.
- **Data path (file sharing app):** None.
- **Evidence:** Token response with `access_token` and `token_type` verified by `DP_P_HTTP_PULL` 01-01. The claims of the renewed token are not assessed, as the Access Token Claims profile is not selected.

### DPS-TR-011

- **Component support:** Partial: `refreshToken` is nonempty and `expiresIn` is a digit string, but `endpoint` and `refreshEndpoint` may use `http://` (DPS-TR-006, DPS-HTTP-003) and the property names conflict with the HTTP schema (Q-08).
- **Data path (file sharing app):** None.
- **Evidence:** Property values verified by `DP_P_HTTP_PULL` 01-01. Not implemented: the property-name conflict (Q-08); `https://` endpoints may be covered by deployment and configuration (DPS-HTTP-003, DPS-TR-006).

### DPS-ATC-001

- **Component support:** Handled: the consumer stores the received token as an opaque string.
- **Data path (file sharing app):** None.
- **Evidence:** None: no scenario exercises the consumer's use of the token; based on source reading only. Not applicable: the Access Token Claims profile is not selected (see [HTTP transfer profile](#http-transfer-profile)).

### DPS-ATC-002

- **Component support:** Conflict: tokens carry `iss`, `sub`, `aud`, `iat`, `exp`, `jti`, and, for `tokenSource = provider`, `agreementId` and `datasetId`, but no `dataFlowId`.
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: the Access Token Claims profile is not selected (see [HTTP transfer profile](#http-transfer-profile)).

### DPS-ATC-003

- **Component support:** Partial: `sub`, `agreementId` and `datasetId` match the flow; `aud` is the provider participant ID rather than the receiving application.
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: the Access Token Claims profile is not selected (see [HTTP transfer profile](#http-transfer-profile)).

### DPS-ATC-004

- **Component support:** Application-owned.
- **Data path (file sharing app):** Conflict: `SigletJwtDecoder` checks the signature, issuer and expiry, but not `aud`.
- **Evidence:** None. Not applicable: the Access Token Claims profile is not selected (see [HTTP transfer profile](#http-transfer-profile)).

### DPS-ATC-005

- **Component support:** Application-owned.
- **Data path (file sharing app):** Handled: `SigletJwtDecoder` ignores unknown claims and rejects tokens it cannot verify.
- **Evidence:** None: the TCK does not exercise the file sharing app, and its tests are not mapped to this requirement. Not applicable: the Access Token Claims profile is not selected (see [HTTP transfer profile](#http-transfer-profile)).

### DPS-ATC-006

- **Component support:** Partial: claim mappings can copy entries of the `claims` object into the token (`flow.claims.<name>`, [projection](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/siglet/src/claim_mapper/projection.rs)) under an operator-chosen name. JSON-encoded string values are unwrapped, which can change the value, and only the reserved claims `iss`, `sub`, `aud`, `exp`, `iat`, `nbf` and `jti` are refused ([token manager](https://docs.rs/crate/dsdk-facet-core/0.1.1/source/src/token/manager/mod.rs)); a mapping may override `agreementId` or `datasetId`. The example's configuration propagates no `claims` entries.
- **Data path (file sharing app):** None; uses no propagated claims.
- **Evidence:** None: source reading only. Not applicable: the example propagates no `claims` entries (MAY not used), and the file sharing app uses no propagated claims.

### DPS-ATC-007

- **Component support:** Handled: issued addresses carry no binding indicator.
- **Data path (file sharing app):** None.
- **Evidence:** None: no scenario checks for a binding indicator; based on source reading only. Not applicable: the Access Token Claims profile is not selected (see [HTTP transfer profile](#http-transfer-profile)).

### DPS-ATC-008

- **Component support:** Partial: tokens are JWS-signed with EdDSA and a `kid`, and keys are published at `/keys`, but they do not follow RFC 9068 (`typ` is not `at+jwt`, no `client_id`).
- **Data path (file sharing app):** Partial: validates signature, issuer and expiry, not `aud`.
- **Evidence:** None. Not applicable: the Access Token Claims profile is not selected (see [HTTP transfer profile](#http-transfer-profile)).

### DPS-ATC-009

- **Component support:** Not applicable: Siglet issues JWTs; its `/tokens/verify` endpoint is not RFC 7662 introspection.
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-ATC-010

- **Component support:** Not applicable: Siglet issues no CWTs.
- **Data path (file sharing app):** None.
- **Evidence:** None.

### DPS-ATC-011

- **Component support:** Partial: renewed tokens keep the claim set and issue new `iat`, `exp` and `jti`, but lack `dataFlowId` (DPS-ATC-002).
- **Data path (file sharing app):** None.
- **Evidence:** None. Not applicable: the Access Token Claims profile is not selected (see [HTTP transfer profile](#http-transfer-profile)).

## TCK run

The [TCK environment](../README.md#conformance-execution-and-evidence) runs the pinned TCK `v1.3.3` against
`ghcr.io/eclipse-dataplane-core/siglet:0.1.7` with signaling authorization, a dev-mode Vault and a mock OAuth server.
All 28 scenarios run; the generic pull scenarios get the HTTP-pull profile URI through their `_PROFILE` parameters.

TCK run (2026-12-07, synthetic data): **9/28 passed** (`DP_P_PULL` 01-01, 01-02, 02-01; `DP_C_PULL` 01-01;
`DP_P_HTTP_PULL` 01-01, 02-01, 02-02; `DP_C_HTTP_PULL` 01-01, 02-01). Failure causes are listed in the [example
README](../README.md#recorded-tck-result): HTTP 500 on terminating a suspended flow (DPS-API-017), the TCK's started
notification without DataAddress ([known TCK issue 2](../../../tck/scenario-map.md#known-tck-issues)), no COMPLETED
callback (finite data, not supported; DPS-CB-004), no asynchronous prepare/start (DPS-API-002/005), and no push. The run
exercises Siglet only, not the file sharing app's data path. Raw reports are written to
`examples/siglet-file-sharing/build/reports/tck/` and are not committed.

## TCK evidence by requirement

Derived from the 2026-12-07 run through the [scenario map](../../../tck/scenario-map.md). A failed scenario is listed
under every requirement it maps to, although it usually fails at one step; the [recorded
result](../README.md#recorded-tck-result) gives the cause. Every scenario additionally depends on routes below the base
URL (DPS-MSG-002), status polling (DPS-API-020, DPS-MSG-018) and accepting the TCK's valid message fields (DPS-MSG-003
to DPS-MSG-011); the passed scenarios are evidence for these, and their prepare, start and resume responses for the
checked `dataFlowId` and `state` (DPS-MSG-014, DPS-MSG-015). Requirements not listed have no TCK evidence. A row with
passed scenarios only is still not verified unless the scenarios cover the whole obligation. A failed scenario prevents
verification unless its recorded cause lies outside the requirement, such as push, which Siglet does not support, or a
step that exercises another requirement (see [implementation-ledger.md](../../../references/implementation-ledger.md)).
The ledger entries give each status and name the parts not covered. `DP_C_HTTP_PULL` 02-01 maps to no requirement
([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)).

| Requirement ID | Passed | Failed |
| --- | --- | --- |
| DPS-STM-002 | `DP_C_PULL` 01-01 | – |
| DPS-STM-003 | `DP_C_PULL` 01-01 | – |
| DPS-STM-004 | `DP_P_PULL` 01-01 | – |
| DPS-STM-005 | `DP_P_PULL` 02-01 | `DP_P_PULL` 02-02; `DP_C_PULL` 02-01, 02-02; `DP_P_PUSH` 02-01, 02-02; `DP_C_PUSH` 02-01, 02-02 |
| DPS-STM-006 | `DP_P_PULL` 01-01 | `DP_C_PUSH` 03-01 |
| DPS-STM-007 | `DP_P_PULL` 01-02 | `DP_P_PULL` 02-02; `DP_C_PULL` 01-02, 02-02; `DP_P_PUSH` 01-02, 02-02; `DP_C_PUSH` 01-02, 02-02 |
| DPS-STM-011 | – | `DP_P_PULL` 04-01; `DP_C_PULL` 04-01; `DP_P_PUSH` 04-01; `DP_C_PUSH` 04-01 |
| DPS-STM-013 | `DP_P_PULL` 01-01; `DP_C_PULL` 01-01 | – |
| DPS-SEQ-001 | – | `DP_C_PUSH` 01-01 |
| DPS-SEQ-002 | – | `DP_P_PUSH` 01-01 |
| DPS-SEQ-003 | `DP_P_PULL` 01-01; `DP_P_HTTP_PULL` 01-01; `DP_C_HTTP_PULL` 01-01 | – |
| DPS-SEQ-004 | – | `DP_C_PULL` 03-01; `DP_P_PUSH` 03-01 |
| DPS-API-001 | `DP_C_PULL` 01-01; `DP_C_HTTP_PULL` 01-01 | `DP_C_PULL` 01-02; `DP_C_PUSH` 01-01 |
| DPS-API-002 | – | `DP_C_PULL` 04-01; `DP_C_PUSH` 04-01 |
| DPS-API-003 | `DP_C_PULL` 01-01; `DP_C_HTTP_PULL` 01-01 | `DP_C_PUSH` 01-01 |
| DPS-API-004 | `DP_P_PULL` 01-01, 01-02; `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 | `DP_P_PUSH` 01-01 |
| DPS-API-005 | – | `DP_P_PULL` 04-01; `DP_P_PUSH` 04-01 |
| DPS-API-006 | `DP_P_PULL` 01-01, 01-02; `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 | `DP_P_PUSH` 01-01 |
| DPS-API-008 | – | `DP_P_PUSH` 01-01 |
| DPS-API-010 | `DP_C_PULL` 01-01; `DP_C_HTTP_PULL` 01-01, 02-01 | `DP_C_PULL` 01-02, 02-01, 02-02; `DP_C_PUSH` 01-01 |
| DPS-API-011 | – | `DP_C_PUSH` 01-01 |
| DPS-API-013 | `DP_P_PULL` 02-01 | `DP_P_PULL` 02-02; `DP_C_PULL` 02-01, 02-02; `DP_P_PUSH` 02-01, 02-02; `DP_C_PUSH` 02-01, 02-02 |
| DPS-API-015 | `DP_P_PULL` 02-01 | `DP_C_PULL` 02-01; `DP_P_PUSH` 02-01; `DP_C_PUSH` 02-01 |
| DPS-API-017 | `DP_P_PULL` 01-02 | `DP_P_PULL` 02-02; `DP_C_PULL` 01-02, 02-02; `DP_P_PUSH` 01-02, 02-02; `DP_C_PUSH` 01-02, 02-02 |
| DPS-API-019 | `DP_P_PULL` 01-01 | `DP_C_PUSH` 03-01 |
| DPS-CB-002 | – | `DP_C_PULL` 04-01; `DP_C_PUSH` 04-01 |
| DPS-CB-003 | – | `DP_P_PULL` 04-01; `DP_P_PUSH` 04-01 |
| DPS-CB-004 | – | `DP_C_PULL` 03-01; `DP_P_PUSH` 03-01 |
| DPS-HTTP-002 | `DP_P_HTTP_PULL` 01-01 | – |
| DPS-HTTP-005 | `DP_P_HTTP_PULL` 01-01 | – |
| DPS-HTTP-007 | `DP_P_HTTP_PULL` 01-01 | – |
| DPS-TR-001 | `DP_P_HTTP_PULL` 01-01; `DP_C_HTTP_PULL` 01-01 | – |
| DPS-TR-003 | `DP_P_HTTP_PULL` 01-01 | – |
| DPS-TR-007 | `DP_P_HTTP_PULL` 02-02 | – |
| DPS-TR-009 | `DP_P_HTTP_PULL` 02-01, 02-02 | – |
| DPS-TR-010 | `DP_P_HTTP_PULL` 01-01 | – |
| DPS-TR-011 | `DP_P_HTTP_PULL` 01-01 | – |
| DPS-EXT-003 | `DP_P_HTTP_PULL` 01-01 | – |

## Open questions

- Whether Siglet `v0.1.7` with Rust SDK `0.1.3` targets signaling `v1.0-RC4`; check before relying on it.

## Conformance

**Verdict: not conformant** against signaling `v1.0-RC4` and profiles commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb`
with the HTTP transfer profile and Token Renewal; Access Token Claims is not selected, and signaling authorization uses
Siglet's own scheme, so no profile obligations are derived. Siglet supports the pull transfer type in both roles;
requirements whose applicability in the map is limited to push are not applicable. It supports non-finite data only,
so requirements on detecting and reporting normal completion are not applicable (DPS-CON-002). Registration is
handled outside Siglet, depending on the control plane used, so the requirements on registration messages and
endpoints are not applicable. The chapter summarizes the ledger above following the rule in
[implementation-ledger.md](../../../references/implementation-ledger.md). MAY requirements, SHOULD requirements that
are followed or not followed for a stated reason, and requirements that are not applicable or verified are not listed.

Main gaps:

- Siglet sends no callbacks, so no non-recoverable error can be reported.
- Resume issues no new token, and terminating a suspended flow fails with HTTP 500. The file sharing app verifies
  tokens locally, so revoked tokens stay usable until they expire.
- A started notification whose address lacks the optional Token Renewal properties is rejected.
- The example has no consumer application, so received `http://` endpoints are not rejected. HTTPS for signaling and for
  issued endpoints is not implemented in Siglet, but may be covered by deployment and configuration.

### Missing

16 requirements are not implemented, or implemented only in part; the gap names the missing part.

| Requirement | Basis | Gap |
| --- | --- | --- |
| [DPS-STM-007](#dps-stm-007) | Contract / MAY | Terminate of a suspended flow fails with HTTP 500 |
| [DPS-SEQ-005](#dps-seq-005) | Contract | File sharing app verifies tokens locally; revoked tokens accepted until expiry |
| [DPS-SEQ-007](#dps-seq-007) | Contract | Resume issues and stores no token |
| [DPS-MSG-001](#dps-msg-001) | MUST | Not implemented in the component, but may be covered by deployment/configuration |
| [DPS-MSG-016](#dps-msg-016) | Contract / Schema | No address on resume (DPS-SEQ-007) |
| [DPS-API-009](#dps-api-009) | MUST | Address on pull start accepted |
| [DPS-API-016](#dps-api-016) | Contract / Schema | Resumed address not used; `messageId` not required (Q-05) |
| [DPS-API-017](#dps-api-017) | Contract | Terminate of a suspended flow fails with HTTP 500 |
| [DPS-CB-005](#dps-cb-005) | Contract | No errored callback; no error criteria (Q-07) |
| [DPS-HTTP-003](#dps-http-003) | MUST | Not implemented in the component, but may be covered by deployment/configuration |
| [DPS-HTTP-004](#dps-http-004) | MUST | Not implemented in the example: no consumer application checks the scheme |
| [DPS-HTTP-007](#dps-http-007) | MUST | HTTPS (DPS-HTTP-003): not implemented in the component, but may be covered by deployment/configuration |
| [DPS-HTTP-010](#dps-http-010) | Schema | Property names (Q-08); `https://` not implemented in the component, but may be covered by deployment/configuration |
| [DPS-TR-001](#dps-tr-001) | MAY / MUST | Addresses without the optional renewal properties rejected on receipt |
| [DPS-TR-006](#dps-tr-006) | MUST | Not implemented in the component, but may be covered by deployment/configuration |
| [DPS-TR-011](#dps-tr-011) | Schema | Property names (Q-08); `https://` not implemented in the component, but may be covered by deployment/configuration |

### Open specification questions

6 requirements cannot be assessed until an open question of the
[requirements map](../../../references/requirements-map.md#10-ambiguities-inconsistencies-and-unresolved-decisions) is
resolved.

| Requirement | Basis | Gap |
| --- | --- | --- |
| [DPS-MSG-003](#dps-msg-003) | Contract / Schema | Not required on started, suspend, resume, terminate; rejection not specified (Q-05) |
| [DPS-MSG-010](#dps-msg-010) | Contract / Schema | Unsupported profile: HTTP 500; response not specified (Q-05) |
| [DPS-MSG-011](#dps-msg-011) | Contract / Schema | Missing `claims` accepted; rejection not specified (Q-05) |
| [DPS-API-014](#dps-api-014) | Contract / Schema | `messageId` not required (Q-05); `reason` not exercised |
| [DPS-API-018](#dps-api-018) | Contract / Schema | `messageId` not required (Q-05); `reason` not exercised |
| [DPS-TR-004](#dps-tr-004) | MUST | Bound to `counterPartyId`, a DID only if used (Q-10); no scenario |

### Not verified

25 requirements are implemented, but no passing TCK scenario or local test covers the part named.

| Requirement | Basis | Gap |
| --- | --- | --- |
| [DPS-CON-001](#dps-con-001) | Contract | Data access not exercised |
| [DPS-CON-004](#dps-con-004) | Contract | Data access not exercised |
| [DPS-STM-008](#dps-stm-008) | MUST NOT | No scenario; rejections are HTTP 500 |
| [DPS-STM-005](#dps-stm-005) | MUST | Consumer transitions with a stored token not covered |
| [DPS-STM-010](#dps-stm-010) | Contract | Data access at STARTED not exercised; STARTING not applicable |
| [DPS-STM-012](#dps-stm-012) | MUST | No scenario |
| [DPS-SEQ-003](#dps-seq-003) | Contract | Pull access at the endpoint not exercised |
| [DPS-MSG-004](#dps-msg-004) | Contract / Schema | Invalid input not exercised |
| [DPS-MSG-005](#dps-msg-005) | Contract / Schema | Invalid input not exercised |
| [DPS-MSG-006](#dps-msg-006) | Contract / Schema | Invalid input not exercised |
| [DPS-MSG-007](#dps-msg-007) | MUST / Schema | Invalid input not exercised |
| [DPS-MSG-008](#dps-msg-008) | Contract / Schema | Invalid input not exercised |
| [DPS-MSG-009](#dps-msg-009) | Contract / Schema | Invalid input not exercised; app ignores `datasetId` |
| [DPS-MSG-012](#dps-msg-012) | Contract / Schema | No scenario |
| [DPS-MSG-013](#dps-msg-013) | Contract / Schema | No scenario |
| [DPS-API-007](#dps-api-007) | MUST | No scenario |
| [DPS-API-013](#dps-api-013) | Contract | Consumer suspend with a stored token not covered |
| [DPS-EXT-001](#dps-ext-001) | MUST | `@type` values not checked by any scenario |
| [DPS-EXT-002](#dps-ext-002) | Schema | No scenario; `@type` not checked on receipt |
| [DPS-EXT-004](#dps-ext-004) | Schema | No scenario |
| [DPS-HTTP-005](#dps-http-005) | Contract / MUST | Presenting and accepting not covered |
| [DPS-HTTP-006](#dps-http-006) | MUST | No scenario mapped |
| [DPS-HTTP-009](#dps-http-009) | MUST NOT | No scenario mapped |
| [DPS-TR-007](#dps-tr-007) | MUST | Siglet's client not tested |
| [DPS-TR-009](#dps-tr-009) | MUST / SHOULD | Invalid signature and DID mismatch (MUST) not covered |
