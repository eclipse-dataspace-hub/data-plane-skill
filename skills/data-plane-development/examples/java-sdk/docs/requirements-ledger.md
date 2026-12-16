# Java SDK example: requirements ledger

This ledger records SDK support, implementation references, evidence, and status for the Java SDK example against
the generic [requirements map](../../../references/requirements-map.md). Requirement IDs, obligations, and sources are
defined there; this file only tracks how this example addresses them.

Baseline: signaling `v1.0-RC4`, Java SDK `v1.3.0`, TCK `v1.3.3`, profiles commit
`cec9098523cdb1e955d848aa299e6b0d26bb57bb` with `oauth2_client_credentials` and the HTTP transfer profile (see the
[shared baseline](../../../SKILL.md#shared-baseline) and the [examples index](../../README.md#java-sdk)).
Selected profiles: the HTTP transfer profile for `http-push` and `http-pull`, without the optional Token Renewal and
Access Token Claims profiles, and the `oauth2_client_credentials` authorization profile. All are mapped in the
requirements map (sections 8 and 7.4), so no obligations are derived (see
[Selected profiles](../../../references/implementation-ledger.md#selected-profiles)).
Every requirement of the map has an entry below, with SDK support checked against the pinned SDK source. TCK
evidence is mapped to requirement IDs through the shared [scenario map](../../../tck/scenario-map.md); see
[TCK evidence by requirement](#tck-evidence-by-requirement). The [Conformance](#conformance) chapter at the end
states whether the example conforms to that baseline and what is missing.

The example implements synthetic finite HTTP push and pull in both roles, with static unprotected endpoints.
Suspension/resumption backend behavior is excluded from this example, not waived as a normative obligation.

## Ledger

Every requirement in the map has an entry, here or in the profile sections below: a summary row and a detail
section. Add both for each requirement added to the map, and update them when the implementation, the evidence or
the baseline changes.

Use SDK support values `Handled`, `Partial`, `Application-owned`, or `Unresolved`. Use status values `Unresolved`, `Not
applicable`, `Not implemented`, `Implemented but unverified`, `Partially verified`, or `Verified against the pinned
baseline`. `Unresolved` marks a requirement whose assessment depends on an open question of the requirements map; the
status values are defined in [implementation-ledger.md](../../../references/implementation-ledger.md). A verified entry
needs evidence appropriate to the obligation, not merely a passing build. A partially verified entry names the parts
that are not implemented or not covered by passing evidence. A not applicable entry states why the requirement's
applicability condition does not hold.

The Basis column repeats the requirement's basis from the map. A status records implementation and evidence, not
conformance: an unused MAY option is not applicable, an unmet SHOULD is not implemented with its reason stated, and
only unmet MUST, MUST NOT, Contract or Schema requirements are conformance gaps (see
[implementation-ledger.md](../../../references/implementation-ledger.md)).

| Requirement | Basis | Status | Open gaps |
| --- | --- | --- | --- |
| [DPS-CON-001](#dps-con-001) | Contract | Verified against the pinned baseline | – |
| [DPS-CON-002](#dps-con-002) | Contract | Verified against the pinned baseline | – |
| [DPS-CON-003](#dps-con-003) | Contract | Not applicable | – |
| [DPS-CON-004](#dps-con-004) | Contract | Partially verified | Running request not aborted; pull source stays reachable |
| [DPS-STM-001](#dps-stm-001) | MUST | Partially verified | SUSPENDED not supported |
| [DPS-STM-002](#dps-stm-002) | MUST | Verified against the pinned baseline | – |
| [DPS-STM-003](#dps-stm-003) | MUST | Verified against the pinned baseline | – |
| [DPS-STM-004](#dps-stm-004) | MUST | Verified against the pinned baseline | – |
| [DPS-STM-005](#dps-stm-005) | MUST | Not implemented | Suspension not implemented |
| [DPS-STM-006](#dps-stm-006) | MUST | Verified against the pinned baseline | – |
| [DPS-STM-007](#dps-stm-007) | Contract / MAY | Partially verified | PREPARED and SUSPENDED not covered |
| [DPS-STM-008](#dps-stm-008) | MUST NOT | Partially verified | Check and save not atomic; completion not ordered after saving STARTED |
| [DPS-STM-009](#dps-stm-009) | Contract | Verified against the pinned baseline | PREPARING not applicable (synchronous preparation) |
| [DPS-STM-010](#dps-stm-010) | Contract | Implemented but unverified | When sending begins not tested; STARTING not applicable |
| [DPS-STM-011](#dps-stm-011) | MAY | Not applicable | Optional; not selected |
| [DPS-STM-012](#dps-stm-012) | MUST | Partially verified | Terminate and completed not tested |
| [DPS-STM-013](#dps-stm-013) | MAY | Verified against the pinned baseline | – |
| [DPS-SEQ-001](#dps-seq-001) | Contract | Verified against the pinned baseline | – |
| [DPS-SEQ-002](#dps-seq-002) | Contract | Verified against the pinned baseline | – |
| [DPS-SEQ-003](#dps-seq-003) | Contract | Verified against the pinned baseline | – |
| [DPS-SEQ-004](#dps-seq-004) | Contract | Verified against the pinned baseline | – |
| [DPS-SEQ-005](#dps-seq-005) | Contract | Not implemented | Suspension not implemented |
| [DPS-SEQ-006](#dps-seq-006) | Contract | Not implemented | Resumption not implemented |
| [DPS-SEQ-007](#dps-seq-007) | Contract | Not implemented | Resumption not implemented |
| [DPS-MSG-001](#dps-msg-001) | MUST | Partially verified | Outgoing callbacks over HTTPS not tested |
| [DPS-MSG-002](#dps-msg-002) | Contract | Unresolved | Registered endpoint form open (Q-11); callback subpath not tested |
| [DPS-MSG-003](#dps-msg-003) | Contract / Schema | Unresolved | Rejecting a missing input `messageId` not specified (Q-05) |
| [DPS-MSG-004](#dps-msg-004) | Contract / Schema | Unresolved | Rejecting missing values not specified (Q-05) |
| [DPS-MSG-005](#dps-msg-005) | Contract / Schema | Unresolved | Rejecting missing values not specified (Q-05) |
| [DPS-MSG-006](#dps-msg-006) | Contract / Schema | Unresolved | Rejecting missing values not specified (Q-05) |
| [DPS-MSG-007](#dps-msg-007) | MUST / Schema | Partially verified | Missing `dataFlowId` yields HTTP 500, not a client error |
| [DPS-MSG-008](#dps-msg-008) | Contract / Schema | Unresolved | Rejecting missing values not specified (Q-05) |
| [DPS-MSG-009](#dps-msg-009) | Contract / Schema | Unresolved | Rejecting missing values not specified (Q-05); dataset not used to select data |
| [DPS-MSG-010](#dps-msg-010) | Contract / Schema | Verified against the pinned baseline | – |
| [DPS-MSG-011](#dps-msg-011) | Contract / Schema | Unresolved | Rejecting a missing value not specified (Q-05); claims not retained by the SDK |
| [DPS-MSG-012](#dps-msg-012) | Contract / Schema | Implemented but unverified | No test |
| [DPS-MSG-013](#dps-msg-013) | Contract / Schema | Implemented but unverified | No test |
| [DPS-MSG-014](#dps-msg-014) | MUST / Schema | Verified against the pinned baseline | – |
| [DPS-MSG-015](#dps-msg-015) | Contract / Schema | Verified against the pinned baseline | PREPARING, STARTING not applicable; SUSPENDED see DPS-STM-005 |
| [DPS-MSG-016](#dps-msg-016) | Contract / Schema | Verified against the pinned baseline | – |
| [DPS-MSG-017](#dps-msg-017) | Contract / Schema | Verified against the pinned baseline | – |
| [DPS-MSG-018](#dps-msg-018) | Contract / Schema | Verified against the pinned baseline | States as in DPS-MSG-015 |
| [DPS-API-001](#dps-api-001) | Contract | Verified against the pinned baseline | – |
| [DPS-API-002](#dps-api-002) | MUST | Not applicable | Optional asynchronous preparation not used |
| [DPS-API-003](#dps-api-003) | MUST | Verified against the pinned baseline | – |
| [DPS-API-004](#dps-api-004) | Contract | Verified against the pinned baseline | – |
| [DPS-API-005](#dps-api-005) | MUST | Not applicable | Optional asynchronous startup not used |
| [DPS-API-006](#dps-api-006) | MUST | Verified against the pinned baseline | – |
| [DPS-API-007](#dps-api-007) | MUST | Verified against the pinned baseline | – |
| [DPS-API-008](#dps-api-008) | Contract / Schema | Verified against the pinned baseline | – |
| [DPS-API-009](#dps-api-009) | MUST | Verified against the pinned baseline | – |
| [DPS-API-010](#dps-api-010) | Contract / MUST | Verified against the pinned baseline | – |
| [DPS-API-011](#dps-api-011) | Contract / Schema | Verified against the pinned baseline | – |
| [DPS-API-012](#dps-api-012) | SHOULD / MAY | Implemented but unverified | Sink not tied to a flow |
| [DPS-API-013](#dps-api-013) | Contract | Not implemented | Endpoint answers HTTP 500: suspension not implemented (DPS-STM-005) |
| [DPS-API-014](#dps-api-014) | Contract / Schema | Unresolved | Rejecting a missing `messageId` not specified (Q-05) |
| [DPS-API-015](#dps-api-015) | Contract | Not implemented | Endpoint answers HTTP 500: resumption not implemented (DPS-STM-005) |
| [DPS-API-016](#dps-api-016) | Contract / Schema | Not implemented | Address not applied: resumption not implemented; `messageId` (Q-05) |
| [DPS-API-017](#dps-api-017) | Contract | Verified against the pinned baseline | – |
| [DPS-API-018](#dps-api-018) | Contract / Schema | Unresolved | Rejecting a missing `messageId` not specified (Q-05); `reason` not tested |
| [DPS-API-019](#dps-api-019) | Contract | Verified against the pinned baseline | – |
| [DPS-API-020](#dps-api-020) | Contract | Partially verified | Client-error response not tested |
| [DPS-CB-001](#dps-cb-001) | MUST | Verified against the pinned baseline | – |
| [DPS-CB-002](#dps-cb-002) | Contract | Not applicable | Optional asynchronous preparation not used |
| [DPS-CB-003](#dps-cb-003) | Contract | Not applicable | Optional asynchronous startup not used |
| [DPS-CB-004](#dps-cb-004) | Contract | Verified against the pinned baseline | – |
| [DPS-CB-005](#dps-cb-005) | Contract | Verified against the pinned baseline | – |
| [DPS-CB-006](#dps-cb-006) | Contract | Not implemented | SDK sets TERMINATED on errored |
| [DPS-CB-007](#dps-cb-007) | Note | Not implemented | No transient-error handling |
| [DPS-CB-008](#dps-cb-008) | MAY / Contract | Not applicable | – |
| [DPS-REG-001](#dps-reg-001) | Contract | Implemented but unverified | No test |
| [DPS-REG-002](#dps-reg-002) | Unresolved conflict | Unresolved | Prose and schema conflict (Q-03) |
| [DPS-REG-003](#dps-reg-003) | Contract / MAY / Schema | Implemented but unverified | Rejection of a missing or unsupported `type` not tested |
| [DPS-REG-004](#dps-reg-004) | MAY / Contract | Implemented but unverified | Optional authorization not used; no test |
| [DPS-REG-005](#dps-reg-005) | Contract / Schema | Implemented but unverified | Value not asserted |
| [DPS-REG-006](#dps-reg-006) | Contract / Schema | Unresolved | Endpoint form open (Q-11) |
| [DPS-REG-007](#dps-reg-007) | Contract / Schema | Implemented but unverified | Value not asserted |
| [DPS-REG-008](#dps-reg-008) | Contract / Schema | Unresolved | Empty `labels` array sent; prose and schema conflict (Q-03) |
| [DPS-REG-009](#dps-reg-009) | Contract | Partially verified | No deregistration; update untested |
| [DPS-REG-010](#dps-reg-010) | Contract / Schema | Partially verified | Missing `controlplaneId` yields HTTP 500; HTTP registration not tested |
| [DPS-REG-011](#dps-reg-011) | Contract / Schema | Partially verified | No HTTPS or presence check |
| [DPS-REG-012](#dps-reg-012) | MAY | Not applicable | – |
| [DPS-REG-013](#dps-reg-013) | MAY / Contract | Implemented but unverified | No HTTP test |
| [DPS-REG-014](#dps-reg-014) | Contract | Implemented but unverified | No test |
| [DPS-REG-015](#dps-reg-015) | MUST / Contract | Implemented but unverified | No test |
| [DPS-EXT-001](#dps-ext-001) | MUST | Implemented but unverified | `@type` not asserted; no schema validation |
| [DPS-EXT-002](#dps-ext-002) | Schema | Implemented but unverified | `@type` not asserted |
| [DPS-EXT-003](#dps-ext-003) | Schema | Verified against the pinned baseline | – |
| [DPS-EXT-004](#dps-ext-004) | Schema | Not applicable | SDK writes `type`, not `@type` |
| [DPS-EXT-005](#dps-ext-005) | Schema | Not applicable | – |
| [DPS-EXT-006](#dps-ext-006) | Schema | Not applicable | – |
| [DPS-EXT-007](#dps-ext-007) | Schema | Not applicable | – |

### DPS-CON-001

- **SDK support:** Partial: SDK [DataFlow](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/dataflow/DataFlow.java) provides push/pull classification and DataAddress storage; HTTP work is application-owned.
- **Implementation:** `examples/java-sdk`: `OnPrepareAction`, `OnStartAction`, `OnStartedAction`, SDK-independent `BackendService`, `TransferController` (stand-in backend).
- **Evidence:** `OnPrepareActionTest`, `OnStartActionTest`, `OnStartedActionTest` isolate role-specific work and addresses; `TransferIntegrationTest` checks each role's address and backend work through the SDK controllers. TCK: see [TCK evidence](#tck-evidence-by-requirement).

### DPS-CON-002

- **SDK support:** Application-owned: the SDK does not determine when synthetic bytes have finished transferring.
- **Implementation:** `BackendService` uses one worker, sends fixed finite bytes and consumes the entire HTTP response before reporting success. Job acceptance is not finite completion.
- **Evidence:** `TransferIntegrationTest` verifies that push and pull transfers report completion only after the backend's HTTP exchange finished, and termination on HTTP failure. The transferred body itself is backend behavior and not tested (see the README's test suites). The example offers finite data only, so no non-finite case applies.

### DPS-CON-003

- **SDK support:** Application-owned: the SDK has no back-channel concept.
- **Implementation:** Not used: the HTTP profile as mapped in section 8 defines no back channel, and the example offers none. Applies only to back-channel-capable profiles.
- **Evidence:** None needed.

### DPS-CON-004

- **SDK support:** Partial: SDK [`Dataplane`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/Dataplane.java) keeps one [`DataFlow`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/dataflow/DataFlow.java) per `dataFlowId` and saves its transitions; whether states reflect the wire protocol is application-owned.
- **Implementation:** STARTED is saved when the push job is queued or the pull source is returned; COMPLETED follows backend success through `OutcomeReporter`, and backend failures are reported with `errored`. Terminate reaches the backend: `OnTerminateAction` cancels the flow's job (`BackendService.cancel`), so a job that has not sent its HTTP request is skipped and no result is reported. A request in progress is not aborted, and the static pull source stays reachable.
- **Evidence:** `TransferIntegrationTest` (`Push.transfer_push_shouldCompleteDataFlow`, `Pull.transfer_pull_shouldCompleteDataFlow`, `Push.transfer_backendFailureDuringPush_shouldReportError`, `Pull.transfer_backendFailureDuringPull_shouldReportError`) checks that results are reported only after the backend's HTTP exchange; `Push.transfer_terminatedBeforeBackendResult_shouldNotReportResult` checks that a terminated flow reports no result; `OnTerminateActionTest.action_startedFlow_shouldCancelBackendTransfer` checks the cancellation. Not covered: aborting a request in progress and revoking pull access, which are not implemented.

### DPS-STM-001

- **SDK support:** Partial: SDK `DataFlow.State` defines eight states but names the initial state `INITIATING`, not `INITIALIZED`. SUSPENDED needs application `OnSuspend` and `OnResume` actions.
- **Implementation:** PREPARED, STARTED, COMPLETED and TERMINATED are reached. PREPARING and STARTING are not used, because preparation and startup are synchronous (DPS-STM-011). SUSPENDED is not supported: no `onSuspend` or `onResume` action is registered. `INITIATING` is never saved or reported, because the SDK replaces it before saving. Role and profile selection: see Q-06.
- **Evidence:** Reached states: see DPS-STM-002, DPS-STM-003, DPS-STM-004, DPS-STM-006 and DPS-STM-007. Not covered: SUSPENDED, whose scenarios fail (DPS-STM-005).

### DPS-STM-002

- **SDK support:** Partial: SDK `Dataplane.prepare` creates the consumer flow, runs `OnPrepare` and saves PREPARED unless the action set another state; PREPARING requires an asynchronous action.
- **Implementation:** `OnPrepareAction` completes synchronously (DPS-STM-013). Interpretation: PREPARING is skipped on the synchronous path, so it is needed only for the optional asynchronous preparation (DPS-STM-011), which is not implemented.
- **Evidence:** `DP_C_PULL` 01-01 passed; `TransferIntegrationTest.Push.prepareAndStarted_pushConsumer_shouldAdvertiseSinkWithoutBackendJob` and `TransferIntegrationTest.Pull.transfer_pull_shouldCompleteDataFlow` check PREPARED for push and pull.

### DPS-STM-003

- **SDK support:** Handled: SDK `Dataplane.started` runs `OnStarted`, sets STARTED and saves it before the controller returns HTTP 200. It does not check that the flow is PREPARED (DPS-STM-008).
- **Implementation:** `OnStartedAction` acknowledges push and submits a pull job, or a reported failure without address (DPS-API-010).
- **Evidence:** `DP_C_PULL` 01-01 passed; `TransferIntegrationTest.Push.prepareAndStarted_pushConsumer_shouldAdvertiseSinkWithoutBackendJob` and `TransferIntegrationTest.Pull.transfer_pull_shouldCompleteDataFlow` assert HTTP 200 and the saved STARTED state right after the response.

### DPS-STM-004

- **SDK support:** Partial: SDK `Dataplane.start` creates the provider flow and saves STARTED after a successful `OnStart`, unless the action set STARTING.
- **Implementation:** `OnStartAction` completes synchronously (DPS-STM-013); STARTING is not used. Interpretation as in DPS-STM-002.
- **Evidence:** `DP_P_PULL` 01-01 passed; `TransferIntegrationTest.Pull.start_pullProvider_shouldAdvertiseSourceWithoutBackendJob` and `TransferIntegrationTest.Push.transfer_push_shouldCompleteDataFlow` check STARTED for pull and push. Push start has no TCK evidence (DPS-API-006).

### DPS-STM-005

- **SDK support:** Partial: SDK `Dataplane.suspend` and `resume` set the state and run `OnSuspend` and `OnResume`, which fail by default; the SDK does not check the current state.
- **Implementation:** Not implemented: no `onSuspend` or `onResume` action is registered, so `/suspend` and `/resume` return HTTP 500.
- **Evidence:** All mapped scenarios fail: `DP_P_PULL`, `DP_C_PULL` and `DP_C_PUSH` 02-01, 02-02 with HTTP 500 on `/suspend` (implementation defect, see the README); `DP_P_PUSH` 02-01, 02-02 already at `/start` ([known TCK issue 1](../../../tck/scenario-map.md#known-tck-issues)).

### DPS-STM-006

- **SDK support:** Partial: SDK [Dataplane](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/Dataplane.java) saves STARTED after synchronous actions and notification states after callback HTTP success; application owns event ordering.
- **Implementation:** SDK default in-memory stores only. `OutcomeReporter` reports normal completion with `notifyCompleted` after the backend's HTTP exchange (DPS-CB-004), and `OnCompletedAction` accepts a received `/completed` (DPS-API-019). The order of a completion and the SDK's saving of STARTED is not coordinated; this is recorded under DPS-STM-008.
- **Evidence:** Passed `DP_P_PULL` 01-01 and `DP_C_PUSH` 03-01. `TransferIntegrationTest` (`Push.transfer_push_shouldCompleteDataFlow`, `Pull.transfer_pull_shouldCompleteDataFlow`) checks the `completed` callback and the persisted COMPLETED state. See [TCK evidence](#tck-evidence-by-requirement).

### DPS-STM-007

- **SDK support:** Partial: SDK `Dataplane.terminate` sets TERMINATED in any state, runs `OnTerminate` and saves; it does not exclude terminal states (DPS-STM-008).
- **Implementation:** `OnTerminateAction` cancels the flow's backend job (DPS-API-017) and rejects a flow already in a final state (DPS-STM-008).
- **Evidence:** Passed `DP_P_PULL` 01-02, `DP_C_PULL` 01-02 and `DP_C_PUSH` 01-02 (termination from STARTED). Failed: the 02-02 scenarios (termination after suspension, which is not supported) and `DP_P_PUSH` 01-02, 02-02, which fail at `/start` ([known TCK issue 1](../../../tck/scenario-map.md#known-tck-issues)). `OnTerminateActionTest.action_startedFlow_shouldCancelBackendTransfer`. Not covered: termination from PREPARED and SUSPENDED.

### DPS-STM-008

- **SDK support:** Application-owned: SDK `Dataplane.terminate`, `completed`, `started`, `notifyCompleted` and `notifyErrored` change the state regardless of the current one, including COMPLETED and TERMINATED.
- **Implementation:** `OnStartedAction`, `OnCompletedAction` and `OnTerminateAction` reject a flow in COMPLETED or TERMINATED with HTTP 409 (`InvalidRequest.finalState`); `OnTerminateAction` reads the state before termination through `FlowStateLookup`, because the SDK sets TERMINATED before calling it. `OnPrepareAction` and `OnStartAction` reject an existing flow, which the SDK would otherwise replace (DPS-API-007). `OutcomeReporter` does not report a backend result for a flow in a final state. Interpretation: rejection codes are unspecified (Q-05); the example uses 409. The state check and the SDK's save are not atomic, so concurrent messages for one flow can still change a final state. Likewise, the order of a backend completion and the SDK's saving of STARTED after a synchronous start is not coordinated, so a fast completion can race it. Suspend and resume are not implemented and change no state (DPS-STM-005).
- **Evidence:** `OnStartedActionTest`, `OnCompletedActionTest` and `OnTerminateActionTest`: `action_flowInFinalState_shouldBeRejectedAsConflict…`; `SignalingStatusIntegrationTest.completedOrTerminate_completedFlow_shouldReturn409AndKeepState`; `TransferIntegrationTest.outcome_flowAlreadyTerminated_shouldNotBeReported`. Not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)). Not covered: concurrent messages for one flow.

### DPS-STM-009

- **SDK support:** Partial: SDK supports PREPARING through `OnPrepare` and `Dataplane.notifyPrepared`; what readiness means is application-owned.
- **Implementation:** PREPARING is not applicable: it is reported only by asynchronous preparation, which the example does not use (DPS-STM-011). At PREPARED, a push consumer's static sink `POST /transfer/push` (`TransferController`) already accepts data; pull preparation is a no-op.
- **Evidence:** `TransferIntegrationTest.Push.prepareAndStarted_pushConsumer_shouldAdvertiseSinkWithoutBackendJob` checks the sink address at PREPARED, and `TransferIntegrationTest.Push.transfer_push_shouldCompleteDataFlow` that this static sink, which does not depend on the flow, accepts a push. Passed `DP_C_PUSH` 01-01 (PREPARED with address).

### DPS-STM-010

- **SDK support:** Partial: SDK supports STARTING through `OnStart` and `Dataplane.notifyStarted`; what STARTED means is application-owned.
- **Implementation:** STARTING is not applicable: only asynchronous startup reports it, which the example does not use (DPS-STM-011). A push provider is STARTED once the job is queued; data is sent after the backend delay. Interpretation: STARTED means the transfer was handed to the backend. A pull provider's source is available at STARTED; a pull consumer queues its download.
- **Evidence:** `TransferIntegrationTest` checks the STARTED responses, not when sending begins.

### DPS-STM-011

- **SDK support:** Partial: actions can set PREPARING or STARTING and report later with `Dataplane.notifyPrepared` or `notifyStarted`; the controller returns HTTP 202 without `Location` (DPS-API-002, DPS-API-005).
- **Implementation:** Not used: the asynchronous mode is optional (MAY), and preparation and startup are synchronous (DPS-STM-013).
- **Evidence:** The 04-01 scenarios of `DP_P_PULL`, `DP_C_PULL`, `DP_P_PUSH` and `DP_C_PUSH` fail; the README classifies them as unsupported optional feature.

### DPS-STM-012

- **SDK support:** Partial: SDK `Dataplane.terminate`, `started`, `completed`, `suspend` and `resume` save the new state before the controller responds; no asynchronous variant exists for them.
- **Implementation:** No asynchronous handling added; suspend and resume are not implemented (DPS-STM-005).
- **Evidence:** `TransferIntegrationTest.Pull.transfer_pull_shouldCompleteDataFlow` and `TransferIntegrationTest.Push.prepareAndStarted_pushConsumer_shouldAdvertiseSinkWithoutBackendJob` assert STARTED right after the started notification's response. Not covered: terminate and completed, synchronous by SDK source only; the TCK polls status and does not distinguish.

### DPS-STM-013

- **SDK support:** Handled: SDK `Dataplane.prepare` and `start` return the final state, and the SDK [`DataPlaneSignalingApiController`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-jakarta-ee/src/main/java/org/eclipse/dataplane/port/DataPlaneSignalingApiController.java) returns HTTP 200, when the action leaves the initial state; no callback is sent.
- **Implementation:** `OnPrepareAction`, `OnStartAction`.
- **Evidence:** `DP_P_PULL` 01-01 and `DP_C_PULL` 01-01 passed. `SinglePlaneFixture.accept` asserts HTTP 200 with PREPARED or STARTED, and `assertNoFurtherActivity` that no callback follows, in `TransferIntegrationTest.Pull.start_pullProvider_shouldAdvertiseSourceWithoutBackendJob` and `TransferIntegrationTest.Push.prepareAndStarted_pushConsumer_shouldAdvertiseSinkWithoutBackendJob`; `TransferIntegrationTest.Push.transfer_push_shouldCompleteDataFlow` covers push start.

### DPS-SEQ-001

- **SDK support:** Partial: SDK `Dataplane.prepare` returns the flow's DataAddress for push at PREPARED; the address is application-owned.
- **Implementation:** `OnPrepareAction` sets the static sink address (`BackendService.pushEndpoint`).
- **Evidence:** `DP_C_PUSH` 01-01 passed (address present); `OnPrepareActionTest.Push.action_pushFlow_shouldAdvertiseSinkAddressWithoutSubmittingJob`; `TransferIntegrationTest.Push.prepareAndStarted_pushConsumer_shouldAdvertiseSinkWithoutBackendJob` checks that the returned endpoint is the sink. Address serialization: DPS-EXT-003.

### DPS-SEQ-002

- **SDK support:** Partial: SDK `Dataplane.start` stores the start message's DataAddress on the flow; sending is application-owned.
- **Implementation:** `OnStartAction` validates the address and submits a POST job to its endpoint (`BackendService`).
- **Evidence:** Local: `OnStartActionTest.Push.action_pushFlowWithValidAddress_shouldSubmitOneJobAndPreserveAddress`, `TransferIntegrationTest.Push.transfer_push_shouldCompleteDataFlow`. Failed for a cause outside the requirement: `DP_P_PUSH` 01-01, HTTP 400 for the TCK's non-HTTP-profile address (TCK/specification conflict, [known TCK issue 1](../../../tck/scenario-map.md#known-tck-issues)).

### DPS-SEQ-003

- **SDK support:** Partial: SDK `Dataplane.start` returns the flow's DataAddress for pull at STARTED, and `started` stores the notification's address; both addresses are application-owned.
- **Implementation:** `OnStartAction` returns the static pull source; `OnStartedAction` submits a GET job to the received address, or reports a failure if there is none (DPS-API-010).
- **Evidence:** Passed `DP_P_PULL` 01-01 (address present) and `DP_C_HTTP_PULL` 01-01. Failed for causes outside the requirement: `DP_P_HTTP_PULL` 01-01, at the missing access token (DPS-HTTP-005) and Token Renewal properties ([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)). Local: `TransferIntegrationTest.Pull.start_pullProvider_shouldAdvertiseSourceWithoutBackendJob`, `TransferIntegrationTest.Pull.transfer_pull_shouldCompleteDataFlow`, `OnStartedActionTest.Pull.action_pullFlowWithValidAddress_shouldSubmitOneJobAndPreserveAddress`.

### DPS-SEQ-004

- **SDK support:** Partial: SDK `Dataplane.notifyCompleted` reports to the registered control plane; DSP sequencing remains control-plane-owned. No remote-DSP-processing acknowledgment API exists.
- **Implementation:** `DataplaneApplication` wires backend completion to `OutcomeReporter`, which calls `notifyCompleted` for a push provider and a pull consumer (DPS-CB-004); a pull provider and a push consumer receive `/completed` (DPS-API-019). The order of a completion and the saving of STARTED is not coordinated (DPS-STM-008). DSP sequencing is control-plane-owned.
- **Evidence:** `TransferIntegrationTest.Push.transfer_push_shouldCompleteDataFlow` and `Pull.transfer_pull_shouldCompleteDataFlow` check the `completed` callback of the push provider and the pull consumer; passed `DP_P_PULL` 01-01 and `DP_C_PUSH` 03-01 check the received completion. Failed for causes outside the requirement: `DP_P_PUSH` 03-01 ([known TCK issue 1](../../../tck/scenario-map.md#known-tck-issues)) and `DP_C_PULL` 03-01 ([known TCK issue 2](../../../tck/scenario-map.md#known-tck-issues)). See [TCK evidence](#tck-evidence-by-requirement).

### DPS-SEQ-005

- **SDK support:** Application-owned: stopping the wire protocol is backend work.
- **Implementation:** Not implemented: suspension is not supported (DPS-STM-005), and the static endpoints have no per-flow access control.
- **Evidence:** None; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-SEQ-006

- **SDK support:** Partial: SDK `Dataplane.resume` replaces the flow's address when one is supplied and returns a push consumer's address; ordering is control-plane-owned.
- **Implementation:** Not implemented: resumption is not supported (DPS-STM-005).
- **Evidence:** None; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-SEQ-007

- **SDK support:** Partial: SDK `Dataplane.resume` replaces the flow's address when one is supplied and returns a pull provider's address; ordering is control-plane-owned.
- **Implementation:** Not implemented: resumption is not supported (DPS-STM-005).
- **Evidence:** None; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-MSG-001

- **SDK support:** Application/deployment-owned: SDK does not enforce HTTPS.
- **Implementation:** `TlsConfiguration` and `JettyManager.configureServer` serve signaling over HTTPS when a keystore is configured; alternatively, the deployment terminates TLS and `dataplane.url` advertises the public `https://` URL. Both are documented as deployment prerequisites in the [README](../README.md#tls-and-https-addresses). Plain HTTP remains the default for local development and the TCK, with a startup warning. `OAuthConfiguration` requires HTTPS for OAuth URLs except warned explicit loopback HTTP.
- **Evidence:** `HttpsIntegrationTest` (HTTPS listener with a generated certificate, no plain HTTP); `ConfigurationTest.Tls`; it uses the transfer endpoints, which share the listener with signaling. Not covered: outgoing callbacks over HTTPS; they use the registered control-plane URL, whose scheme is not checked (DPS-REG-011). Not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-MSG-002

- **SDK support:** Partial: SDK controllers use the relative paths `/v1/dataflows` and `/v1/controlplanes`; callbacks append `/transfers/<id>/dataflow/<action>` to the registered endpoint (`DataFlow.callbackEndpointFor`), keeping any subpath.
- **Implementation:** `JettyManager` serves the controllers below `dataplane.api.path` (default `/api`); `dataplane.url` sets the advertised base.
- **Evidence:** All integration tests use `SinglePlaneFixture`, which serves the SDK controllers below `/nested/api`. Not covered: callback URLs with a control-plane subpath; the fixture's control plane is registered at its root. Whether the registered `endpoint` is the base URL or the `/dataflows` URL is open (Q-11); see DPS-REG-006.

### DPS-MSG-003

- **SDK support:** Partial: SDK messages accept a missing `messageId`; SDK [`DataFlowStatusMessage`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/dataflow/DataFlowStatusMessage.java) generates a random UUID `messageId` for responses and callbacks.
- **Implementation:** No application check: inputs without `messageId` are accepted. Whether to reject them is not specified (Q-05).
- **Evidence:** `SinglePlaneFixture.accept` asserts a nonblank `messageId` in the prepare and start responses of `TransferIntegrationTest`. Not covered: `messageId` on inputs.

### DPS-MSG-004

- **SDK support:** Partial: SDK `Dataplane.prepare` and `start` copy `participantId` into the `DataFlow`; neither checks that it is present, and JSON numbers are accepted as strings.
- **Implementation:** Not used by the actions. Missing values are accepted; whether a receiver must reject them is not specified (Q-05).
- **Evidence:** None: tests send the field but do not assert how it is handled; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-MSG-005

- **SDK support:** Partial: SDK `Dataplane.prepare` and `start` copy `counterPartyId` into the `DataFlow`; neither checks that it is present, and JSON numbers are accepted as strings.
- **Implementation:** Not used by the actions; no access tokens carry it (DPS-ATC-003). Missing values are accepted; whether a receiver must reject them is not specified (Q-05).
- **Evidence:** None: tests send the field but do not assert how it is handled; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-MSG-006

- **SDK support:** Partial: SDK `Dataplane.prepare` and `start` copy `dataspaceContext` into the `DataFlow`; neither checks that it is present, and JSON numbers are accepted as strings.
- **Implementation:** Not used by the actions. Missing values are accepted; whether a receiver must reject them is not specified (Q-05).
- **Evidence:** None: tests send the field but do not assert how it is handled; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-MSG-007

- **SDK support:** Partial: SDK uses `dataFlowId` as the flow ID for storage, responses and callbacks. A missing value fails in the `DataFlow` builder, which the SDK [`ExceptionMapper`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-jakarta-ee/src/main/java/org/eclipse/dataplane/port/ExceptionMapper.java) maps to HTTP 500.
- **Implementation:** No application code. A missing `dataFlowId` is answered with HTTP 500, which the prepare and start contracts do not allow for a client error (DPS-API-001, DPS-API-004).
- **Evidence:** `SinglePlaneFixture.accept` asserts the response `dataFlowId`; `TransferIntegrationTest` asserts the callback path and body `dataFlowId`. Not covered: a missing `dataFlowId`, which yields HTTP 500 rather than a client error.

### DPS-MSG-008

- **SDK support:** Partial: SDK `Dataplane.prepare` and `start` copy `agreementId` into the `DataFlow`; neither checks that it is present, and JSON numbers are accepted as strings.
- **Implementation:** Not used by the actions; no agreement is retrieved (DPS-CB-008). Missing values are accepted; whether a receiver must reject them is not specified (Q-05).
- **Evidence:** None: tests send the field but do not assert how it is handled; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-MSG-009

- **SDK support:** Partial: SDK `Dataplane.prepare` and `start` copy `datasetId` into the `DataFlow`; neither checks that it is present, and JSON numbers are accepted as strings.
- **Implementation:** Not used: the stand-in backend transfers the same synthetic payload for every dataset. Missing values are accepted; whether a receiver must reject them is not specified (Q-05).
- **Evidence:** None: tests send the field but do not assert how it is handled; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-MSG-010

- **SDK support:** Partial: SDK stores `profile` and classifies push or pull by its last `-` token (`DataFlow.isPush`, `isPull`); it does not compare it with the advertised profiles.
- **Implementation:** `InvalidRequest.hasSupportedProfile` accepts only the profile URIs the example advertises (`EndpointTypes.PROFILES`) and rejects any other or missing profile with HTTP 400, including the TCK's default short names `http-push` and `http-pull` ([known TCK issue 3](../../../tck/scenario-map.md#known-tck-issues)). Interpretation: an unadvertised profile is unsupported. The TCK setup sets the scenarios' profile parameters to the advertised URIs.
- **Evidence:** `OnPrepareActionTest`, `OnStartActionTest` and `OnStartedActionTest`: `action_unsupportedProfile_shouldBeRejectedWithoutWork` (missing, unknown, short names and near-misses); `SignalingStatusIntegrationTest.prepareOrStart_invalidRequest_shouldReturn400WithoutPersistingFlow` (HTTP 400, including a short name). The passed TCK scenarios use the advertised profile URIs.

### DPS-MSG-011

- **SDK support:** Partial: SDK [`DataFlowPrepareMessage`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/dataflow/DataFlowPrepareMessage.java) and the start message read `claims` as an object, but `DataFlow` does not keep them, so actions cannot use them. A missing value is accepted.
- **Implementation:** Not used by the actions.
- **Evidence:** None; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-MSG-012

- **SDK support:** Handled: SDK `Dataplane.prepare` and `start` store `labels` on the flow.
- **Implementation:** Not used by the actions.
- **Evidence:** None; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-MSG-013

- **SDK support:** Handled: SDK `Dataplane.prepare` and `start` store `metadata` on the flow.
- **Implementation:** Not used by the actions; HTTP transfers do not need it (DPS-HTTP-009).
- **Evidence:** None: tests and TCK send no `metadata`.

### DPS-MSG-014

- **SDK support:** Handled: SDK builds every DataFlowStatusMessage from the flow's ID.
- **Implementation:** No application code.
- **Evidence:** `SinglePlaneFixture.accept` (prepare and start responses) and `TransferIntegrationTest` (`completed` and `errored` callbacks) assert `dataFlowId`. Concurrent flows are not tested (DPS-STM-006).

### DPS-MSG-015

- **SDK support:** Partial: SDK serializes `DataFlow.State` names; its initial state `INITIATING` is not in the schema enum, which has `INITIALIZED`.
- **Implementation:** The example never saves or reports `INITIATING` (DPS-STM-001).
- **Evidence:** `SinglePlaneFixture.accept` asserts PREPARED and STARTED, `TransferIntegrationTest` COMPLETED and TERMINATED in callbacks. PREPARING and STARTING are not applicable, because only asynchronous preparation and startup report them (DPS-STM-011); SUSPENDED is never reached because suspension is not implemented, a gap recorded under DPS-STM-005.

### DPS-MSG-016

- **SDK support:** Partial: SDK sets `dataAddress` only in push prepare and pull start responses; callbacks omit null fields.
- **Implementation:** The example's JSON provider for responses (`ObjectMapperProvider`) omits null fields, so pull prepare and push start responses carry no `dataAddress`. Generated addresses omit `endpointProperties` (DPS-EXT-003).
- **Evidence:** Address presence: see DPS-SEQ-001 and DPS-SEQ-003. `SinglePlaneFixture.accept`, used by every integration test that prepares or starts a flow, asserts that responses contain no null fields and no empty `endpointProperties`. No schema validation.

### DPS-MSG-017

- **SDK support:** Partial: SDK `Dataplane.notifyErrored` sets `error` to the exception message; callbacks omit null fields.
- **Implementation:** Backend failures carry a message (`BackendService`, `OnStartedAction.MISSING_PULL_ADDRESS`). Synchronous prepare and start responses omit `error` (see DPS-MSG-016).
- **Evidence:** `TransferIntegrationTest.Push.transfer_backendFailureDuringPush_shouldReportError`, `TransferIntegrationTest.Pull.transfer_backendFailureDuringPull_shouldReportError` and `TransferIntegrationTest.Pull.transfer_startedWithoutAddress_shouldReportError` assert the errored callback's `error`; `SinglePlaneFixture.accept` asserts that responses contain no null `error`.

### DPS-MSG-018

- **SDK support:** Handled: SDK `Dataplane.status` returns [`DataFlowStatusResponseMessage`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/dataflow/DataFlowStatusResponseMessage.java) with `dataFlowId` and `state` only; state names as in DPS-MSG-015.
- **Implementation:** No application code.
- **Evidence:** Every TCK scenario polls the status endpoint (see [TCK evidence](#tck-evidence-by-requirement)), so the passed scenarios exercise it with PREPARED, STARTED, COMPLETED and TERMINATED. No local test. Other states as in DPS-MSG-015.

### DPS-API-001

- **SDK support:** Partial: SDK controller exposes `POST /v1/dataflows/prepare`; `Dataplane.prepare` creates the consumer flow. Endpoints and backend preparation are application-owned.
- **Implementation:** `OnPrepareAction`: push returns the static sink address, pull is a no-op.
- **Evidence:** Passed `DP_C_PULL` 01-01, 01-02, `DP_C_PUSH` 01-01 and `DP_C_HTTP_PULL` 01-01. Local: `OnPrepareActionTest.Push.action_pushFlow_shouldAdvertiseSinkAddressWithoutSubmittingJob`, `OnPrepareActionTest.Pull.action_pullFlow_shouldPreserveAddressWithoutWork`, `TransferIntegrationTest.Push.prepareAndStarted_pushConsumer_shouldAdvertiseSinkWithoutBackendJob`, `TransferIntegrationTest.Pull.transfer_pull_shouldCompleteDataFlow`.

### DPS-API-002

- **SDK support:** Partial: SDK [Jakarta controller](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-jakarta-ee/src/main/java/org/eclipse/dataplane/port/DataPlaneSignalingApiController.java) supports 202/PREPARING but omits required Location.
- **Implementation:** Not applicable: asynchronous preparation is optional (DPS-STM-011) and not used in this example; optional async demo machinery removed. Directly registered SDK controller remains unmodified; SDK Location gap is not fixed.
- **Evidence:** No current asynchronous preparation/Location evidence. Synchronous alternative is covered under DPS-API-003. TCK: see [TCK evidence](#tck-evidence-by-requirement).

### DPS-API-003

- **SDK support:** Partial: SDK `Dataplane.prepare` saves PREPARED and constructs status; SDK Jakarta controller returns HTTP 200. Application supplies sink address for push and no backend work for pull.
- **Implementation:** `OnPrepareAction`, directly registered SDK prepare endpoint; no outgoing transfer jobs. A prepare for an existing flow is rejected with HTTP 409 (DPS-STM-008).
- **Evidence:** `OnPrepareActionTest` verifies no submission and addresses; `TransferIntegrationTest` checks HTTP 200/PREPARED, the push sink and the absent pull address. TCK: see [TCK evidence](#tck-evidence-by-requirement).

### DPS-API-004

- **SDK support:** Partial: SDK controller exposes `POST /v1/dataflows/start`; `Dataplane.start` creates the provider flow. Addresses and backend work are application-owned.
- **Implementation:** `OnStartAction`.
- **Evidence:** Passed `DP_P_PULL` 01-01, 01-02. Failed for causes outside the requirement: `DP_P_PUSH` 01-01 (TCK/specification conflict, [known TCK issue 1](../../../tck/scenario-map.md#known-tck-issues)) and `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 (missing access token, DPS-HTTP-005; Token Renewal, [known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)). Local: `OnStartActionTest`, `TransferIntegrationTest.Push.transfer_push_shouldCompleteDataFlow`, `TransferIntegrationTest.Pull.start_pullProvider_shouldAdvertiseSourceWithoutBackendJob`.

### DPS-API-005

- **SDK support:** Partial: SDK [OnStart](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/logic/OnStart.java) supports STARTING and later `notifyStarted`; SDK Jakarta controller returns 202 but omits required Location.
- **Implementation:** Not applicable: asynchronous startup is optional (DPS-STM-011) and not used in this example. Backend queue is execution of an established running transfer, not unfinished setup. SDK/controller unmodified.
- **Evidence:** No current STARTING/Location evidence; both profiles use synchronous DPS-API-006 instead. TCK: see [TCK evidence](#tck-evidence-by-requirement).

### DPS-API-006

- **SDK support:** Partial: SDK `Dataplane.start` transitions an unchanged initial state to STARTED after successful action, saves it and returns status; controller returns HTTP 200.
- **Implementation:** `OnStartAction` accepts push execution synchronously or returns the static pull source without an outgoing job. Neither needs a started callback.
- **Evidence:** `OnStartActionTest` verifies exact push jobs and no pull job; `TransferIntegrationTest` checks HTTP 200/STARTED, the returned pull source and push jobs. Test-only gates do not verify production timing guarantees. Pull startup verified by `DP_P_PULL` 01-01, 01-02. Failed for causes outside the requirement: `DP_P_PUSH` 01-01 ([known TCK issue 1](../../../tck/scenario-map.md#known-tck-issues)) and `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 (missing access token, DPS-HTTP-005; Token Renewal, [known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)). See [TCK evidence](#tck-evidence-by-requirement).

### DPS-API-007

- **SDK support:** Application-owned: SDK `Dataplane.start` builds a new flow and saves it over an existing one with the same ID.
- **Implementation:** `OnStartAction` looks up the ID through `FlowStateLookup` and rejects an existing flow with HTTP 409 (`InvalidRequest.conflict`). Interpretation: the specification requires a 4xx code without naming one (Q-05).
- **Evidence:** `OnStartActionTest.action_existingFlow_shouldBeRejectedAsConflictWithoutWork`; `SignalingStatusIntegrationTest.prepareOrStart_existingFlow_shouldReturn409AndKeepFlow`. Not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-API-008

- **SDK support:** Partial: SDK passes the start message's `dataAddress` to `OnStart` on the flow.
- **Implementation:** `OnStartAction` requires a push address with the HTTP push endpoint type and a parseable endpoint (HTTP 400 otherwise) and sends to it.
- **Evidence:** Failed for a cause outside the requirement: `DP_P_PUSH` 01-01 (TCK/specification conflict, [known TCK issue 1](../../../tck/scenario-map.md#known-tck-issues)). Local: `OnStartActionTest.Push` (`action_pushFlowWithValidAddress_shouldSubmitOneJobAndPreserveAddress`, `action_pushFlowWithMissingOrInvalidAddress_shouldBeRejectedWithoutWork`, `action_pushFlowWithMalformedEndpoint_shouldBeRejectedWithoutWork`), `SignalingStatusIntegrationTest.prepareOrStart_invalidRequest_shouldReturn400WithoutPersistingFlow`, `TransferIntegrationTest.Push.transfer_push_shouldCompleteDataFlow`.

### DPS-API-009

- **SDK support:** Application-owned: SDK `Dataplane.start` copies any supplied `dataAddress` into the flow and does not reject it; SDK 1.3.0's `ExceptionMapper` returns JAX-RS `WebApplicationException`s unchanged.
- **Implementation:** `OnStartAction` returns `BadRequestException` (HTTP 400) for a pull start carrying a DataAddress; see `InvalidRequest`.
- **Evidence:** `OnStartActionTest` (supplied addresses rejected, no work); `SignalingStatusIntegrationTest` (HTTP 400, flow not persisted). Not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-API-010

- **SDK support:** Partial: SDK `Dataplane.started` sets the notification's address, runs `OnStarted`, transitions to STARTED and saves; controller returns HTTP 200.
- **Implementation:** `OnStartedAction` acknowledges push, submits a pull job for a valid address, and accepts a pull notification without address while the backend reports the transfer as failed (`BackendService.submitFailure`). An invalid supplied address returns HTTP 400.
- **Evidence:** `OnStartedActionTest`; `TransferIntegrationTest.Pull.transfer_startedWithoutAddress_shouldReportError` (200 then `errored`); `SignalingStatusIntegrationTest` (400 keeps PREPARED). `DP_C_PULL` 03-01 expects completion without address (see the README). Started notifications verified by `DP_C_PULL` 01-01, 01-02, `DP_C_PUSH` 01-01 and `DP_C_HTTP_PULL` 01-01. Failed for causes outside the requirement: `DP_C_PULL` 02-01, 02-02 at `/suspend` (DPS-STM-005), `DP_C_PULL` 03-01 ([known TCK issue 2](../../../tck/scenario-map.md#known-tck-issues)) and `DP_C_HTTP_PULL` 02-01 ([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)). See [TCK evidence](#tck-evidence-by-requirement).

### DPS-API-011

- **SDK support:** Application-owned: the SDK does not validate notification addresses.
- **Implementation:** Pull: `dataAddress` optional, as above. Push: a supplied address is ignored rather than rejected, because the specification names no rejection code.
- **Evidence:** `OnStartedActionTest` (push does not validate or submit). Not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-API-012

- **SDK support:** Application-owned: receiving data is backend work.
- **Implementation:** The push sink `POST /transfer/push` (`TransferController`) is static and accepts data at any time, also before `/started` and after termination.
- **Evidence:** `TransferIntegrationTest.Push.transfer_push_shouldCompleteDataFlow` shows that the sink accepts a push without a started notification, but not for a prepared consumer flow.

### DPS-API-013

- **SDK support:** Partial: SDK controller exposes `POST /v1/dataflows/{id}/suspend`; `Dataplane.suspend` sets SUSPENDED and runs `OnSuspend`, which fails by default.
- **Implementation:** Not implemented: the SDK controller accepts the message, but without an `onSuspend` action the SDK's default fails, so the endpoint answers HTTP 500 instead of HTTP 200 or 4xx.
- **Evidence:** All mapped scenarios fail; see DPS-STM-005.

### DPS-API-014

- **SDK support:** Partial: SDK suspend message carries `reason`, saved as the suspension reason; `messageId` is not required.
- **Implementation:** No application code: the SDK parses `reason`, but the request fails with HTTP 500 because suspension is not implemented (DPS-API-013). A missing `messageId` is accepted; whether to reject it is not specified (DPS-MSG-003, Q-05).
- **Evidence:** None; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-API-015

- **SDK support:** Partial: SDK controller exposes `POST /v1/dataflows/{id}/resume`; `Dataplane.resume` runs `OnResume`, which fails by default, then sets STARTED and returns a DataFlowStatusMessage.
- **Implementation:** Not implemented: the SDK controller accepts the message, but without an `onResume` action the SDK's default fails, so the endpoint answers HTTP 500 instead of HTTP 200 or 4xx.
- **Evidence:** `DP_P_PULL`, `DP_C_PULL`, `DP_P_PUSH` and `DP_C_PUSH` 02-01 fail before resume: at `/suspend`, or at `/start` for provider push ([known TCK issue 1](../../../tck/scenario-map.md#known-tck-issues)).

### DPS-API-016

- **SDK support:** Partial: SDK `Dataplane.resume` replaces the flow's address when the message carries one.
- **Implementation:** Not implemented: resumption is not supported (DPS-API-015). A missing `messageId` is accepted; whether to reject it is not specified (DPS-MSG-003, Q-05).
- **Evidence:** None; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-API-017

- **SDK support:** Partial: SDK controller exposes `POST /v1/dataflows/{id}/terminate` and returns HTTP 200; `Dataplane.terminate` sets TERMINATED, runs `OnTerminate` and saves. Unknown flows get HTTP 404 through the SDK `ExceptionMapper`.
- **Implementation:** `OnTerminateAction` cancels the flow's backend job: a job that has not sent its HTTP request is skipped, and no result is reported (`BackendService.cancel`, `OutcomeReporter`). A request in progress is not aborted, and the static pull source stays available. A flow already in a final state is rejected with HTTP 409 (DPS-STM-008).
- **Evidence:** Passed `DP_P_PULL` 01-02, `DP_C_PULL` 01-02, `DP_C_PUSH` 01-02. Failed for causes outside the requirement: `DP_P_PULL`, `DP_C_PULL` and `DP_C_PUSH` 02-02 at `/suspend` (DPS-STM-005) and `DP_P_PUSH` 01-02, 02-02 at `/start` ([known TCK issue 1](../../../tck/scenario-map.md#known-tck-issues)). Local: `OnTerminateActionTest` (cancellation and final states); `TransferIntegrationTest.Push.transfer_terminatedBeforeBackendResult_shouldNotReportResult`. Aborting a running request and revoking pull access are gaps of DPS-CON-004, termination of a suspended flow one of DPS-STM-005.

### DPS-API-018

- **SDK support:** Partial: SDK terminate message carries `reason`, saved as the termination reason; `messageId` is not required (DPS-MSG-003).
- **Implementation:** No application code. A missing `messageId` is accepted; whether to reject it is not specified (DPS-MSG-003, Q-05).
- **Evidence:** None: no test sends a `reason`.

### DPS-API-019

- **SDK support:** Handled: SDK controller exposes `POST /v1/dataflows/{id}/completed` for any body; `Dataplane.completed` runs `OnCompleted`, sets COMPLETED and saves; HTTP 200.
- **Implementation:** `OnCompletedAction` accepts completion unless the flow is already in a final state, which it rejects with HTTP 409 (DPS-STM-008).
- **Evidence:** Passed `DP_P_PULL` 01-01 (provider pull) and `DP_C_PUSH` 03-01 (consumer push); `OnCompletedActionTest`.

### DPS-API-020

- **SDK support:** Handled: SDK controller exposes `GET /v1/dataflows/{id}/status` and returns DataFlowStatusResponseMessage; unknown flows get HTTP 404 through the SDK `ExceptionMapper`.
- **Implementation:** No application code. The SDK authenticates the route and answers HTTP 403 for a flow created by another control plane (see the OAuth section).
- **Evidence:** Every TCK scenario polls the status endpoint (see [TCK evidence](#tck-evidence-by-requirement)), so the passed scenarios exercise it. Not covered: the response for an unknown flow.

### DPS-CB-001

- **SDK support:** Handled: SDK `DataFlow.callbackEndpointFor` builds callback URLs from the flow ID and the endpoint of the control plane that sent prepare or start.
- **Implementation:** No application code; agreement retrieval is not used (DPS-CB-008).
- **Evidence:** `TransferIntegrationTest.Push.transfer_push_shouldCompleteDataFlow`, `TransferIntegrationTest.Pull.transfer_pull_shouldCompleteDataFlow` and the failure tests assert callback path and body ID; `OAuthIntegrationTest.prepare_validToken_shouldSelectRegisteredControlPlane` asserts the flow's control plane. Only one registered control plane is tested.

### DPS-CB-002

- **SDK support:** Partial: SDK `Dataplane.notifyPrepared(id, OnPrepare)` supports asynchronous preparation callbacks.
- **Implementation:** Not applicable: preparation is synchronous, and asynchronous preparation is optional (DPS-STM-011); optional asynchronous demo removed.
- **Evidence:** No current prepared-callback evidence; tests assert no prepared callbacks for synchronous preparation. TCK: see [TCK evidence](#tck-evidence-by-requirement).

### DPS-CB-003

- **SDK support:** Partial: SDK `Dataplane.notifyStarted(id, OnStart)` supports asynchronous startup callbacks; callback success is not a remote DSP-processing acknowledgment.
- **Implementation:** Not applicable: both provider profiles finish startup synchronously, and asynchronous startup is optional (DPS-STM-011), with separate queued transfer execution for push.
- **Evidence:** No current started-callback evidence; tests assert no started callbacks for synchronous startup. TCK: see [TCK evidence](#tck-evidence-by-requirement).

### DPS-CB-004

- **SDK support:** Partial: SDK `Dataplane.notifyCompleted` serializes and sends completion; application owns finite-transfer timing; The example sends completion as a callback also after synchronous start, following the working reading in Q-01.
- **Implementation:** `DataplaneApplication` wires backend results to `OutcomeReporter`, which reports success after HTTP with `notifyCompleted` and errors with `notifyErrored`, and skips flows already in a final state. Transfer/callback failures are logged; a failed completion report attempts an error report unless interrupted. No persistence or response-order guarantee.
- **Evidence:** `TransferIntegrationTest` verifies correlated `completed` and `errored` callbacks for push and pull and the persisted COMPLETED state; `OAuthIntegrationTest.callback_transferFinished_shouldAuthenticateWithPeerClientCredentials` verifies their authentication. Failed for causes outside the requirement: `DP_P_PUSH` 03-01 ([known TCK issue 1](../../../tck/scenario-map.md#known-tck-issues)) and `DP_C_PULL` 03-01 ([known TCK issue 2](../../../tck/scenario-map.md#known-tck-issues)). Not tested, and not part of the obligation: handling of a failed callback and shutdown. See [TCK evidence](#tck-evidence-by-requirement).

### DPS-CB-005

- **SDK support:** Partial: SDK `Dataplane.notifyErrored` sends `errored` with a DataFlowStatusMessage and the exception message as `error`; deciding what is non-recoverable is application-owned (Q-07).
- **Implementation:** `OutcomeReporter` forwards `BackendService` failures (non-2xx, I/O error, missing pull address) to `notifyErrored`; failed reports are logged, not retried.
- **Evidence:** `TransferIntegrationTest.Push.transfer_backendFailureDuringPush_shouldReportError`, `TransferIntegrationTest.Pull.transfer_backendFailureDuringPull_shouldReportError` and `TransferIntegrationTest.Pull.transfer_startedWithoutAddress_shouldReportError` assert path, ID and error. The TCK answers `errored` with HTTP 404 and does not test it.

### DPS-CB-006

- **SDK support:** Application-owned: SDK `Dataplane.notifyErrored` sets the flow to TERMINATED, sends that state, and saves it after a successful callback.
- **Implementation:** Not implemented: the example uses `notifyErrored` unchanged. Restoring the previous state after the callback would race with a terminate message from the control plane, so this is left to the SDK.
- **Evidence:** None. The `TransferIntegrationTest` failure tests deliberately do not assert the state after `errored`.

### DPS-CB-007

- **SDK support:** Application-owned: the SDK does not classify errors.
- **Implementation:** Not implemented: every non-2xx response or I/O error of the backend is reported as non-recoverable, without retry. These criteria are the example's own (Q-07) and documented only as backend behavior in the README.
- **Evidence:** None for transient errors.

### DPS-CB-008

- **SDK support:** Application-owned: SDK 1.3.0 has no agreement-retrieval client.
- **Implementation:** Not used: agreement retrieval is optional (MAY) and the example does not retrieve agreements.
- **Evidence:** None needed.

### DPS-REG-001

- **SDK support:** Partial: SDK `Dataplane.registerControlPlane` stores a new [`ControlPlane`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/controlplane/ControlPlane.java) over the previous one ([`InMemoryControlPlaneStore`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/store/InMemoryControlPlaneStore.java)); `registerOn` always sends the complete registration message.
- **Implementation:** No application code.
- **Evidence:** None; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-REG-002

- **SDK support:** Partial: SDK [`ControlPlaneRegistrationMessage`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/registration/ControlPlaneRegistrationMessage.java) accepts a missing `authorization`; callbacks to such a control plane are sent without an Authorization header. `registerOn` sends the configured profile.
- **Implementation:** The example always advertises an authorization profile; how a missing one is handled is not decided, because the prose/schema conflict (Q-03) is open.
- **Evidence:** None.

### DPS-REG-003

- **SDK support:** Partial: SDK [AuthorizationProfile](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/registration/AuthorizationProfile.java) stores profile fields; `Dataplane.Builder.authorizationProfile` sets the OAuth configuration the data plane advertises at registration. Peer registration: SDK `registerControlPlane` accepts the supported type, rejects a missing or unsupported `type` (`AuthorizationNotSupported`, HTTP 400), but does not validate the profile-specific fields (DPS-OAUTH-001); callbacks read peer profile credentials.
- **Implementation:** Main supplies explicit `oauth2_client_credentials` profile via `OAuthConfiguration`, no production mock or missing-config fallback. Direct SDK registration controller unchanged. Operator must register peer token endpoint/credentials separately; inbound trust is constructor configuration, not dynamically derived from peer `jwksUri`.
- **Evidence:** `ConfigurationTest.OAuth` checks missing/blank/invalid fields; `registration_oauthConfigured_shouldAdvertiseOwnOAuthConfiguration` asserts `registerOn` PUT contains local profile. Q-03 is not generally resolved. `OAuthIntegrationTest.callback_transferFinished_shouldAuthenticateWithPeerClientCredentials` asserts real token POST, form encoding, peer credentials and the callback Bearer token. `TransferIntegrationTest` verifies callback routing to the registered CP. Not covered: rejection of a missing or unsupported `type`. Not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-REG-004

- **SDK support:** Partial: SDK [`DataPlaneRegistrationApiController`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-jakarta-ee/src/main/java/org/eclipse/dataplane/port/DataPlaneRegistrationApiController.java) serves `PUT /v1/controlplanes` and `DELETE /v1/controlplanes/{id}` without authorization; `registerOn` sends no Authorization header.
- **Implementation:** Registration endpoints are served below `dataplane.api.path`; the optional authorization (MAY) is not used. The README says to protect them externally.
- **Evidence:** None; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-REG-005

- **SDK support:** Handled: `Dataplane.Builder.id` sets the `dataplaneId` of SDK [`DataPlaneRegistrationMessage`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/registration/DataPlaneRegistrationMessage.java) (random UUID if unset).
- **Implementation:** `dataplane.id`, default `workshop-test-dataplane`.
- **Evidence:** `OAuthIntegrationTest.registration_oauthConfigured_shouldAdvertiseOwnOAuthConfiguration` sends a registration but asserts only `authorization`.

### DPS-REG-006

- **SDK support:** Partial: `Dataplane.Builder.endpoint` sets the advertised `endpoint`; no HTTPS check.
- **Implementation:** `DataplaneApplication` advertises `<dataplane.url>/v1/dataflows`; HTTPS with TLS or an HTTPS `dataplane.url`, documented as deployment prerequisites, with a warning otherwise (DPS-MSG-001). Interpretation: the advertised URL includes `/dataflows`, while the API paths are relative to a base URL (DPS-MSG-002); RC4 does not say which of the two the control plane expects (Q-11).
- **Evidence:** None; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-REG-007

- **SDK support:** Handled: `Dataplane.Builder.profile` collects the advertised profiles.
- **Implementation:** `DataplaneApplication` advertises the HTTP push and pull profiles (DPS-HTTP-001).
- **Evidence:** None: the test fixture registers no profiles.

### DPS-REG-008

- **SDK support:** Partial: `Dataplane.Builder.label` collects labels; `registerOn` always sends `labels`, also as an empty array.
- **Implementation:** No labels are configured, so a registration carries `"labels": []`, which the prose's "one or more" does not allow; the schema permits it (Q-03).
- **Evidence:** None.

### DPS-REG-009

- **SDK support:** Partial: SDK `Dataplane.registerOn` sends the registration with `PUT <endpoint>/dataplanes` and accepts only HTTP 200; the SDK has no deregistration call.
- **Implementation:** Optional registration at startup when `dataplane.controlplane.url` is set (`DataplaneApplication.doControlPlaneRegistration`); a failure is logged as a warning. Deregistration is not implemented.
- **Evidence:** `OAuthIntegrationTest.registration_oauthConfigured_shouldAdvertiseOwnOAuthConfiguration` (PUT to `/dataplanes`). Not covered: update and deregistration.

### DPS-REG-010

- **SDK support:** Partial: SDK reads `controlplaneId`; a missing value fails in the `ControlPlane` builder with an exception, which becomes HTTP 500, not a client error (inferred from source).
- **Implementation:** SDK registration controller registered unchanged. A missing `controlplaneId` is answered with HTTP 500, which the registration contract does not allow for a client error (DPS-REG-013).
- **Evidence:** `OAuthIntegrationTest.prepare_validToken_shouldSelectRegisteredControlPlane` (flow bound to the registered ID). Not covered: registration through the HTTP endpoint; the fixture registers through the SDK API.

### DPS-REG-011

- **SDK support:** Partial: SDK stores `endpoint` as a URI without presence or HTTPS check; callbacks append to it (DPS-MSG-002).
- **Implementation:** No application check.
- **Evidence:** `TransferIntegrationTest` callbacks reach the registered endpoint. Not covered: HTTPS, a missing endpoint and subpaths.

### DPS-REG-012

- **SDK support:** Application-owned: the SDK offers `Dataplane.registerControlPlane`, which a configuration mechanism could call.
- **Implementation:** Not used: configuration-based registration is optional (MAY); the example accepts control planes only through `PUT /v1/controlplanes`. The test fixture's direct call is test setup.
- **Evidence:** None needed.

### DPS-REG-013

- **SDK support:** Handled: SDK registration controller `PUT /v1/controlplanes` calls `registerControlPlane` and returns HTTP 200; an unsupported authorization type gets HTTP 400.
- **Implementation:** Registered in `DataplaneApplication`.
- **Evidence:** None: tests register through the SDK API; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-REG-014

- **SDK support:** Handled: a registration with the same `controlplaneId` replaces the stored one (DPS-REG-001).
- **Implementation:** No application code.
- **Evidence:** None; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-REG-015

- **SDK support:** Handled: SDK registration controller `DELETE /v1/controlplanes/{id}` returns HTTP 204, or HTTP 404 for an unknown ID. Existing flows keep their callback address (Q-05).
- **Implementation:** Registered in `DataplaneApplication`.
- **Evidence:** None; not exercised by the TCK ([scenario map](../../../tck/scenario-map.md#not-exercised)).

### DPS-EXT-001

- **SDK support:** Partial: SDK [`DataAddress`](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/DataAddress.java) serializes `@type`, `endpointType`, `endpoint` and `endpointProperties`, but endpoint properties with `type` instead of `@type` (DPS-EXT-004).
- **Implementation:** Generated addresses carry `@type`, `endpointType` and `endpoint`, and omit `endpointProperties` (DPS-EXT-003). Received addresses are not serialized again: the SDK returns stored addresses only for a pull provider's start and in resume responses, which are not implemented, so received properties are never written with `type` (DPS-EXT-004). No schema validation.
- **Evidence:** None; the base TCK scenarios check address presence only.

### DPS-EXT-002

- **SDK support:** Handled: SDK `DataAddress` adds `@type` `DataAddress` on output and ignores it on input, so received addresses without it are accepted.
- **Implementation:** `EndpointTypes` sets `endpointType`; generated addresses always have an `endpoint`.
- **Evidence:** None: no test asserts `@type`.

### DPS-EXT-003

- **SDK support:** Application-owned: SDK `DataAddress` serializes the list the application supplies, also an empty one.
- **Implementation:** `OnPrepareAction` and `OnStartAction` generate addresses without properties and set `endpointProperties` to `null`; `ObjectMapperProvider` omits it.
- **Evidence:** `SinglePlaneFixture.accept` asserts that response addresses carry no `endpointProperties` (`TransferIntegrationTest.Push.prepareAndStarted_pushConsumer_shouldAdvertiseSinkWithoutBackendJob`, `TransferIntegrationTest.Pull.start_pullProvider_shouldAdvertiseSourceWithoutBackendJob`). Failed for a cause outside the requirement: `DP_P_HTTP_PULL` 01-01 (`[endpointProperties] Expecting actual not to be null`) expects an access token (DPS-HTTP-005) and Token Renewal properties ([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)).

### DPS-EXT-004

- **SDK support:** Partial: SDK `DataAddress.EndpointProperty` serializes `type`, not `@type`, and does not read `@type`.
- **Implementation:** Not used: the example emits no endpoint properties, because its addresses carry no access token (DPS-HTTP-005).
- **Evidence:** None needed.

### DPS-EXT-005

- **SDK support:** Application-owned: SDK 1.3.0 has no AgreementResponse model.
- **Implementation:** Not used: agreement retrieval is optional and not used (DPS-CB-008).
- **Evidence:** None needed.

### DPS-EXT-006

- **SDK support:** Application-owned: SDK 1.3.0 has no AgreementResponse model.
- **Implementation:** Not used: agreement retrieval is optional and not used (DPS-CB-008).
- **Evidence:** None needed.

### DPS-EXT-007

- **SDK support:** Application-owned: SDK 1.3.0 has no AgreementResponse model.
- **Implementation:** Not used: agreement retrieval is optional and not used (DPS-CB-008).
- **Evidence:** None needed.

## Limitations and validation notes

This is an instructional synthetic fixture, not a conformance implementation. The one-worker backend's short sleep
is illustrative simulation, not a protocol guarantee or conformance solution. SDK default in-memory stores are not
thread-safe and do not serialize whole lifecycle commands. Only serialized demo jobs/sessions are intended; even
the initiating command can race its callback. Static unprotected endpoints do not implement suspension, production
security, or per-flow lifecycle control. The current acceptance gate exists only in the test fixture,
not production coordination.

Local test run (2026-12-10): Gradle 9.9.2 `./gradlew clean build` passed on Eclipse Temurin 25 with Java 21
compilation target. JUnit XML and HTML reports are generated under `examples/java-sdk/build/test-results/test`
and `examples/java-sdk/build/reports/tests/test` (removed by `clean`).
Logged non-2xx transfer failures are deliberate negative tests. Evidence covers only the routes, addresses,
synchronous acceptance, successful HTTP/completion and non-2xx/error callbacks described above, not timing guarantees.
An EDC/DSP integration was not exercised; no full DPS conformance is claimed.
OAuth evidence and remaining limitations are recorded separately in the OAuth section below.

The 2026-12-10 local test run had 120 cases, zero failures/errors/skips (48 isolated action unit cases, 22 configuration
unit cases, 25 OAuth, 3 HTTPS, 13 signaling status, 9 transfer integration cases). JUnit (BOM 6.1.3) and Mockito 5.25.0
are test-only dependencies; Mockito isolates the final backend without production interface changes. Tests use JDK
HttpServer/Nimbus, generated in-memory keys/credentials, real SDK OAuth and direct SDK controllers, without external
provider deployment. No TCK, provider integration or complete claims/security conformance was
exercised.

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
The 8/28 result was reproduced with the Compose setup and with a SUT outside Compose. A rerun on 2026-12-09, after the
fixes for conflicting requests, null fields and unadvertised profiles and with the base scenarios' profile parameters
set to the advertised URIs, passed the same 8/28 with the Compose setup and with a SUT outside Compose; only the
failure message of `DP_P_HTTP_PULL` changed. A rerun on 2026-12-10 with SDK 1.3.0, which validates `iss` and `aud`
and checks flow ownership, passed the same 8/28 with the Compose setup and with a SUT outside Compose. Raw reports are written to
`examples/java-sdk/build/reports/tck/` and are not committed.

## HTTP transfer profile (DPS-HTTP-*, DPS-TR-*, DPS-ATC-*)

Obligations are defined in section 8 of the [requirements map](../../../references/requirements-map.md). The example
implements the HTTP profile through the [stand-in backend](../README.md#stand-in-backend) in both directions and
roles, without access tokens and without the optional Token Renewal and Access Token Claims profiles. The SDK has no
HTTP-profile support; all entries are application-owned. HTTPS on the data path is opt-in: by default the example
serves plain HTTP and accepts `http://` addresses, logging a warning, so that local development and the TCK work
without certificates. Outside them, HTTPS is a documented deployment prerequisite
([README](../README.md#tls-and-https-addresses)).

| Requirement | Basis | Status | Open gaps |
| --- | --- | --- | --- |
| [DPS-HTTP-001](#dps-http-001) | Contract / MUST NOT | Implemented but unverified | Advertised values not tested |
| [DPS-HTTP-002](#dps-http-002) | MUST | Verified against the pinned baseline | – |
| [DPS-HTTP-003](#dps-http-003) | MUST | Verified against the pinned baseline | HTTPS requires TLS configuration or TLS termination by the deployment |
| [DPS-HTTP-004](#dps-http-004) | MUST | Verified against the pinned baseline | Rejection requires `dataplane.transfer.require-https` |
| [DPS-HTTP-005](#dps-http-005) | Contract / MUST | Not implemented | No access tokens |
| [DPS-HTTP-006](#dps-http-006) | MUST | Implemented but unverified | No unknown-property test |
| [DPS-HTTP-007](#dps-http-007) | MUST | Partially verified | Tokens not presented (DPS-HTTP-005) |
| [DPS-HTTP-008](#dps-http-008) | MUST | Partially verified | Tokens not presented (DPS-HTTP-005) |
| [DPS-HTTP-009](#dps-http-009) | MUST NOT | Implemented but unverified | No dedicated test |
| [DPS-HTTP-010](#dps-http-010) | Schema | Implemented but unverified | Addresses not validated against the schema |
| [DPS-TR-001](#dps-tr-001) | MAY / MUST | Not applicable | Optional profile not used |
| [DPS-TR-002](#dps-tr-002) | MUST | Not applicable | – |
| [DPS-TR-003](#dps-tr-003) | MUST | Not applicable | Optional profile not used |
| [DPS-TR-004](#dps-tr-004) | MUST | Not applicable | – |
| [DPS-TR-005](#dps-tr-005) | SHOULD | Not implemented | No token renewal; reason stated |
| [DPS-TR-006](#dps-tr-006) | MUST | Not applicable | – |
| [DPS-TR-007](#dps-tr-007) | MUST | Not applicable | Optional profile not used |
| [DPS-TR-008](#dps-tr-008) | SHOULD | Not applicable | – |
| [DPS-TR-009](#dps-tr-009) | MUST / SHOULD | Not applicable | Optional profile not used |
| [DPS-TR-010](#dps-tr-010) | MUST | Not applicable | Optional profile not used |
| [DPS-TR-011](#dps-tr-011) | Schema | Not applicable | Optional profile not used |
| [DPS-ATC-001](#dps-atc-001) | MUST / MUST NOT | Verified against the pinned baseline | – |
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

- **Implementation:** `DataplaneApplication` registers both profile values; `InvalidRequest.hasSupportedProfile` accepts any profile the SDK classifies as push or pull.
- **Evidence and limitations:** No test of the advertised values. Both directions are implemented, so no unsupported value is advertised.

### DPS-HTTP-002

- **Implementation:** `EndpointTypes`; `OnPrepareAction` (push) and `OnStartAction` (pull) generate addresses with the matching type; `OnStartAction` and `OnStartedAction` reject received addresses with another type.
- **Evidence and limitations:** `OnPrepareActionTest.Push.action_pushFlow_shouldAdvertiseSinkAddressWithoutSubmittingJob`, `OnStartActionTest.Pull.action_pullFlowWithoutAddress_shouldAdvertiseSourceAddress`, `OnStartActionTest.Push.action_pushFlowWithMissingOrInvalidAddress_shouldBeRejectedWithoutWork`, `OnStartedActionTest.Pull.action_pullFlowWithInvalidAddress_shouldBeRejectedWithoutWork`. `DP_P_HTTP_PULL` 01-01 failed for a cause outside the requirement, at the missing access token (DPS-HTTP-005).

### DPS-HTTP-003

- **Implementation:** Optional: `TlsConfiguration` and `JettyManager` serve the transfer endpoints over HTTPS when a keystore is configured; `dataplane.transfer.url` then uses `https`. Alternatively, the deployment terminates TLS and `dataplane.transfer.url` uses the public `https://` URL; both are documented deployment prerequisites ([README](../README.md#tls-and-https-addresses)). Default is plain HTTP with a warning.
- **Evidence and limitations:** `HttpsIntegrationTest.transfer_overHttps_shouldComplete`, `server_plainHttpRequestWithTlsEnabled_shouldNotBeServed`. Plain HTTP is the default for local development and the TCK.

### DPS-HTTP-004

- **Implementation:** Optional: with `dataplane.transfer.require-https=true` (`HttpsRequirement`), `OnStartAction` and `OnStartedAction` reject non-HTTPS addresses with HTTP 400. Default accepts `http://` for local development and the TCK; the [README](../README.md#tls-and-https-addresses) documents the setting as a deployment prerequisite.
- **Evidence and limitations:** `OnStartActionTest` and `OnStartedActionTest`: `action_nonHttpsEndpointWithHttpsRequired_shouldBeRejectedWithoutWork`, `action_httpsEndpointWithHttpsRequired_shouldSubmitJob`, `action_httpEndpointByDefault_shouldSubmitJob`; `ConfigurationTest.Https.from_enabled_shouldRequireHttpsTransferUrl`.

### DPS-HTTP-005

- **Implementation:** Not implemented: generated addresses carry no `authorization`; `BackendService` presents no token from received addresses; the stand-in endpoints are unprotected.
- **Evidence and limitations:** Tests only show that received addresses with `authorization` are preserved (`OnStartedActionTest.Pull.action_pullFlowWithValidAddress_shouldSubmitOneJobAndPreserveAddress`). `DP_P_HTTP_PULL` 01-01 failed (`[endpointProperties] Expecting actual not to be null`).

### DPS-HTTP-006

- **Implementation:** Received `endpointProperties` are not interpreted, so unknown properties are ignored.
- **Evidence and limitations:** No test with an unknown property; `DP_C_HTTP_PULL` 01-01 passed with Token Renewal properties.

### DPS-HTTP-007

- **Implementation:** `OnStartAction` returns the pull source address at STARTED; `OnStartedAction` submits a GET job to the received endpoint. HTTPS and tokens as in DPS-HTTP-003 to 005.
- **Evidence and limitations:** `TransferIntegrationTest.Pull.transfer_pull_shouldCompleteDataFlow`, `TransferIntegrationTest.Pull.start_pullProvider_shouldAdvertiseSourceWithoutBackendJob`.

### DPS-HTTP-008

- **Implementation:** `OnPrepareAction` returns the push sink address at PREPARED; `OnStartAction` submits a POST job to the received endpoint. HTTPS and tokens as in DPS-HTTP-003 to 005.
- **Evidence and limitations:** `TransferIntegrationTest.Push.transfer_push_shouldCompleteDataFlow`, `TransferIntegrationTest.Push.prepareAndStarted_pushConsumer_shouldAdvertiseSinkWithoutBackendJob`.

### DPS-HTTP-009

- **Implementation:** The actions do not read `metadata`.
- **Evidence and limitations:** Action tests and TCK scenarios run without `metadata`; no dedicated test.

### DPS-HTTP-010

- **Implementation:** Generated addresses are not validated against the profile schema.
- **Evidence and limitations:** None: no test validates generated addresses against the schema. With HTTPS configured (DPS-HTTP-003), they use `https://` endpoints and carry no endpoint properties.

### DPS-TR-001

- **Implementation:** Token Renewal is not used: generated addresses carry no renewal properties. As requesting party, the consumer accepts and ignores received renewal properties and sends no refresh requests (DPS-TR-005).
- **Evidence and limitations:** `DP_C_HTTP_PULL` 01-01 passed (renewal properties accepted). `DP_P_HTTP_PULL` 01-01 failed because the TCK requires the optional profile ([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)); classified as unsupported optional feature.

### DPS-TR-002

- **Implementation:** Not used: the example issues neither renewable addresses nor access tokens.
- **Evidence and limitations:** None needed.

### DPS-TR-003

- **Implementation:** Not used: the example has no refresh endpoint.
- **Evidence and limitations:** `DP_P_HTTP_PULL` 01-01 failed because the TCK requires the optional profile ([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)).

### DPS-TR-004

- **Implementation:** Not used: the example issues no refresh tokens.
- **Evidence and limitations:** None needed.

### DPS-TR-005

- **Implementation:** Not implemented: the consumer does not renew tokens, also when a received address carries `refreshToken`. Interpretation: this SHOULD applies whenever a peer issues renewable addresses, independent of this example's profile choice. Reason for not following it: the stand-in backend's transfers are single short requests, and the example does not use the Token Renewal profile; a data plane whose consumer transfers outlive the access token should implement renewal.
- **Evidence and limitations:** None; not exercised by the TCK.

### DPS-TR-006

- **Implementation:** Not used: the example sends no refresh requests (DPS-TR-005) and has no refresh endpoint.
- **Evidence and limitations:** None needed.

### DPS-TR-007

- **Implementation:** Not used: the example sends no refresh requests (DPS-TR-005) and has no refresh endpoint that validates client tokens.
- **Evidence and limitations:** `DP_P_HTTP_PULL` 02-02 failed because the TCK requires the optional profile ([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)).

### DPS-TR-008

- **Implementation:** Not used: rotation only concerns a consumer that refreshes tokens, and the example sends no refresh requests (DPS-TR-005).
- **Evidence and limitations:** None needed.

### DPS-TR-009

- **Implementation:** Not used: the example has no refresh endpoint.
- **Evidence and limitations:** `DP_P_HTTP_PULL` 02-01, 02-02 failed because the TCK requires the optional profile ([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)).

### DPS-TR-010

- **Implementation:** Not used: the example has no refresh endpoint.
- **Evidence and limitations:** `DP_P_HTTP_PULL` 01-01 failed because the TCK requires the optional profile ([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)).

### DPS-TR-011

- **Implementation:** Not used: generated addresses carry no renewal properties.
- **Evidence and limitations:** `DP_P_HTTP_PULL` 01-01 failed because the TCK requires the optional profile ([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)).

### DPS-ATC-001

- **Implementation:** `OnStartAction` and `OnStartedAction` never read `authorization` values; received addresses are kept unchanged. The example does not present received tokens either (DPS-HTTP-005).
- **Evidence and limitations:** `OnStartedActionTest.Pull.action_pullFlowWithValidAddress_shouldSubmitOneJobAndPreserveAddress` keeps an address with an opaque token unchanged. That received tokens are not presented is a gap of DPS-HTTP-005.

### DPS-ATC-002

- **Implementation:** Not used: the example issues no access tokens.
- **Evidence and limitations:** None needed.

### DPS-ATC-003

- **Implementation:** Not used: the example issues no access tokens.
- **Evidence and limitations:** None needed.

### DPS-ATC-004

- **Implementation:** Not used: the stand-in endpoints accept requests without tokens (DPS-HTTP-005), and no token follows this profile.
- **Evidence and limitations:** None needed.

### DPS-ATC-005

- **Implementation:** Not used: the stand-in endpoints accept requests without tokens (DPS-HTTP-005), and no token follows this profile.
- **Evidence and limitations:** None needed.

### DPS-ATC-006

- **Implementation:** Not used: the example issues no access tokens and does not read token claims.
- **Evidence and limitations:** None needed.

### DPS-ATC-007

- **Implementation:** Not used: the example issues no access tokens.
- **Evidence and limitations:** None needed.

### DPS-ATC-008

- **Implementation:** Not used: the example issues and validates no JWT access tokens.
- **Evidence and limitations:** None needed.

### DPS-ATC-009

- **Implementation:** Not used: the example issues no opaque tokens and offers no introspection.
- **Evidence and limitations:** None needed.

### DPS-ATC-010

- **Implementation:** Not used: the example issues no CWT tokens.
- **Evidence and limitations:** None needed.

### DPS-ATC-011

- **Implementation:** Not used: the example implements neither Token Renewal nor this profile.
- **Evidence and limitations:** None needed.

## TCK evidence by requirement

Derived from the 2026-12-10 run through the [scenario map](../../../tck/scenario-map.md). A failed scenario is listed
under every requirement it maps to, although it usually fails at one step; the
[recorded result](../README.md#recorded-tck-result) gives the cause. Every scenario additionally depends on
DPS-API-020 and DPS-MSG-018 (status polling) and on accepting the TCK's message fields. Requirements not listed have
no TCK evidence. A row with passed scenarios only is still not verified unless the scenarios and local tests together
cover the whole obligation. A failed scenario prevents verification unless its recorded cause lies outside the
requirement (see [implementation-ledger.md](../../../references/implementation-ledger.md)). The ledger entries give
each status and name the parts not covered.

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

Obligations are defined in section 7.4 of the [requirements map](../../../references/requirements-map.md); the
obligation notes below restate them only as context for this example's findings. DPS-OAUTH-002 records a schema
limitation rather than an obligation of its own; the required fields it refers to are tracked under DPS-OAUTH-001.
Section 7.4 covers the profile's data-plane obligations, so no further obligations are derived; the TCK does not
test authorization profiles. Relevant SDK reference:
[`Oauth2ClientCredentialsAuthorization`,
v1.3.0](https://github.com/eclipse-dataplane-core/dataplane-sdk-java/blob/v1.3.0/dataplane-sdk-core/src/main/java/org/eclipse/dataplane/domain/registration/Oauth2ClientCredentialsAuthorization.java).
All entries have at most partial local evidence and no TCK evidence.

Claim validation gaps are recorded under DPS-OAUTH-005 and DPS-OAUTH-006 (MUST requirements the SDK does not fully
enforce, accepted for now) and DPS-OAUTH-007 (a SHOULD not followed).
The SDK authenticates every signaling route and rejects requests for a flow created by another registered control
plane with HTTP 403 (`OAuthIntegrationTest.flowOperation_missingAuthorization_shouldReturn401AndKeepFlow` and
`flowOperation_otherControlPlane_shouldReturn403AndKeepFlow`). SDK 1.3.0 strips seven characters without validating the Bearer scheme.
Control-plane registration and deletion routes are unprotected.
SDK `registerOn` sends bootstrap PUT without Authorization; callback token failures can
be ignored when constructing the HTTP request, potentially sending an unauthenticated
callback. Token HTTP status and `token_type` are not validated. These are documented
limitations, not production security or verified protocol behavior.

| Requirement | Basis | Status | Open gaps |
| --- | --- | --- | --- |
| [DPS-OAUTH-001](#dps-oauth-001) | Contract | Unresolved | Rejecting incomplete peer objects not specified (Q-05) |
| [DPS-OAUTH-002](#dps-oauth-002) | Schema | Verified against the pinned baseline | – |
| [DPS-OAUTH-003](#dps-oauth-003) | MUST / MAY | Implemented but unverified | Rotation, multiple keys (MUST) and missing `kid` (MAY) not tested |
| [DPS-OAUTH-004](#dps-oauth-004) | MUST | Implemented but unverified | `sub` of the data plane's own tokens not checked |
| [DPS-OAUTH-005](#dps-oauth-005) | MUST | Verified against the pinned baseline | Missing `exp`: see DPS-OAUTH-006 |
| [DPS-OAUTH-006](#dps-oauth-006) | MUST | Partially verified | `iat`, `exp` not required |
| [DPS-OAUTH-007](#dps-oauth-007) | SHOULD | Not implemented | No `jti` replay detection |

### DPS-OAUTH-001

- **Obligation and applicability (context):** Selected OAuth authorization object requires `type=oauth2_client_credentials`, `tokenEndpoint`, `clientId`, `clientSecret`; `jwksUri` is optional profile metadata. Applies to both registration directions.
- **SDK support and implementation:** Partial: SDK profile stores fields. `OAuthConfiguration` requires explicit local fields and both inbound/advertised JWKS URIs as a demo policy; Main registers SDK OAuth and advertises local profile. Peer profile is separately operator-supplied.
- **Evidence and limitations:** `ConfigurationTest.OAuth` (`from_missingValue_shouldFailNamingKey`, `from_blankValue_shouldFailNamingKey`, `from_invalidEndpoint_shouldFailNamingKey`, `from_httpsOrLoopbackHttpEndpoint_shouldBeAccepted`) and `OAuthIntegrationTest.registration_oauthConfigured_shouldAdvertiseOwnOAuthConfiguration` verify required local fields, URI validation and that registration advertises the data plane's own OAuth configuration, not the peer's. Peer-registered objects without `tokenEndpoint`, `clientId` or `clientSecret` are accepted; as for missing message fields (DPS-MSG-004), whether to reject them is not specified (Q-05). Peer `jwks` and `jwksUri` are optional and not bound automatically.

### DPS-OAUTH-002

- **Obligation and applicability (context):** The signaling AuthorizationEntry schema does not require the profile's fields or declare `jwks`/`jwksUri`, so schema validation does not enforce DPS-OAUTH-001. Applies to both registration directions.
- **SDK support and implementation:** Partial: SDK `AuthorizationProfile` is an open attribute map that accepts any fields, including `jwks` and `jwksUri`, and validates none. `OAuthConfiguration` checks the local fields beyond the schema; peer-registered profiles are not checked (DPS-REG-003).
- **Evidence and limitations:** `ConfigurationTest.OAuth` tests listed under DPS-OAUTH-001 cover the local fields; `OAuthIntegrationTest` registers peer profiles through the SDK. The schema requires none of the fields, so accepting peer profiles without them matches it; the profile's required fields are DPS-OAUTH-001.

### DPS-OAUTH-003

- **Obligation and applicability (context):** If keys are supplied, receiving party MUST verify JWT signature using the matching `kid` key (without `kid`, MAY try keys). Applies to incoming CP tokens.
- **SDK support and implementation:** Partial: SDK/Nimbus verifies against configured inbound JWKS; not the advertised local JWKS.
- **Evidence and limitations:** `OAuthIntegrationTest.prepare_invalidAuthorization_shouldReturn401WithoutPersistingFlow` uses local JWKS and RSA-signed JWTs, rejecting wrong signature with matching `kid` and unsigned tokens. Missing-`kid`, rotation and multi-key coverage absent.

### DPS-OAUTH-004

- **Obligation and applicability (context):** JWT `sub` MUST identify issuing plane: CP token equals `controlplaneId`; DP token equals `dataplaneId`.
- **SDK support and implementation:** Partial: SDK extracts `sub`; prepare/start resolve that registered CP and save its ID. Provider owns correct plane identity mapping; callback token comes from peer token endpoint.
- **Evidence and limitations:** `OAuthIntegrationTest.prepare_validToken_shouldSelectRegisteredControlPlane` succeeds for the registered CP; rejection cases cover missing subject and valid unknown CP with HTTP 401/no flow; `flowOperation_otherControlPlane_shouldReturn403AndKeepFlow` shows that another registered CP's token is resolved to that CP, which may not access the flow. `callback_transferFinished_shouldAuthenticateWithPeerClientCredentials` verifies that the callback token is obtained from the registered peer token endpoint with the peer credentials; the token's claims are issued by that endpoint and not checked by the data plane. Whether the `sub` of the data plane's own tokens equals `dataplaneId` depends on the OAuth server's client configuration; the example does not check it.

### DPS-OAUTH-005

- **Obligation and applicability (context):** Receiving parties MUST reject expired tokens. Applies to incoming JWTs.
- **SDK support and implementation:** Partial: Nimbus default temporal verification checks present `exp` with default clock skew; SDK does not require `exp` presence.
- **Evidence and limitations:** `OAuthIntegrationTest.prepare_invalidAuthorization_shouldReturn401WithoutPersistingFlow` rejects signed tokens expired beyond the clock skew on prepare. Tokens without `exp` are a gap of DPS-OAUTH-006.

### DPS-OAUTH-006

- **Obligation and applicability (context):** Access tokens MUST be JWTs with `iss`, `sub`, `aud`, `iat` and `exp`. Applies to incoming control-plane tokens; the data plane's own tokens are issued by its OAuth server.
- **SDK support and implementation:** Partial: SDK `Oauth2ClientCredentialsAuthorization.extractCallerId` processes signed JWTs with Nimbus, requires `sub`, requires `iss` to equal the expected issuer and `aud` to contain the expected audience. It does not require `iat` or `exp`; this gap is accepted for now. `DataplaneApplication` passes the configured `DATAPLANE_OAUTH2_ISSUER` as issuer and the data plane ID as audience; it adds no claim validator. A single expected issuer applies to all registered control planes.
- **Evidence and limitations:** `OAuthIntegrationTest.prepare_invalidAuthorization_shouldReturn401WithoutPersistingFlow` rejects unsigned tokens and tokens without `sub`, `iss` or `aud`, or with a wrong `iss` or `aud`. Not implemented: rejection of tokens without `iat` or `exp`.

### DPS-OAUTH-007

- **Obligation and applicability (context):** Tokens SHOULD contain `jti`, and receivers SHOULD use it to reject replays. Applies to incoming tokens.
- **SDK support and implementation:** Application-owned: the SDK does not read `jti`; the example has no replay detection.
- **Evidence and limitations:** None.

## Conformance

**Verdict: not conformant** against signaling `v1.0-RC4` and profiles commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb`
with `oauth2_client_credentials` and the HTTP transfer profile. The chapter summarizes the ledger above following the
rule in [implementation-ledger.md](../../../references/implementation-ledger.md). MAY requirements, the SHOULD
requirements not followed for a stated reason (DPS-TR-005), and requirements that are not applicable or verified are not
listed.

Main gaps:

- Suspension and resumption are not implemented.
- Access tokens received in a DataAddress are not presented to its endpoint.
- Termination neither aborts a running request nor closes the pull source.
- Completion is not coordinated with saving STARTED.
- A missing `dataFlowId` or `controlplaneId` is answered with HTTP 500 instead of a client error.
- SDK `v1.3.0` limitations: the errored callback sets TERMINATED, state checks are not atomic, tokens without
  `iat` or `exp` are accepted, and no `jti` replay detection is implemented.

### Missing

19 requirements are not implemented, or implemented only in part; the gap names the missing part.

| Requirement | Basis | Gap |
| --- | --- | --- |
| [DPS-CON-004](#dps-con-004) | Contract | A running request is not aborted on termination; the pull source stays reachable |
| [DPS-STM-001](#dps-stm-001) | MUST | SUSPENDED not supported |
| [DPS-STM-005](#dps-stm-005) | MUST | Suspension not implemented |
| [DPS-STM-008](#dps-stm-008) | MUST NOT | Check and save not atomic; completion not ordered after saving STARTED |
| [DPS-SEQ-005](#dps-seq-005) | Contract | Suspension not implemented |
| [DPS-SEQ-006](#dps-seq-006) | Contract | Resumption not implemented |
| [DPS-SEQ-007](#dps-seq-007) | Contract | Resumption not implemented |
| [DPS-MSG-007](#dps-msg-007) | MUST / Schema | Missing `dataFlowId` yields HTTP 500, not a client error |
| [DPS-API-013](#dps-api-013) | Contract | Endpoint answers HTTP 500: suspension not implemented (DPS-STM-005) |
| [DPS-API-015](#dps-api-015) | Contract | Endpoint answers HTTP 500: resumption not implemented (DPS-STM-005) |
| [DPS-API-016](#dps-api-016) | Contract / Schema | Address not applied: resumption not implemented; `messageId` (Q-05) |
| [DPS-CB-006](#dps-cb-006) | Contract | SDK sets TERMINATED on errored |
| [DPS-REG-010](#dps-reg-010) | Contract / Schema | Missing `controlplaneId` yields HTTP 500; HTTP registration not tested |
| [DPS-REG-011](#dps-reg-011) | Contract / Schema | Registered callback endpoint not required to use HTTPS |
| [DPS-HTTP-005](#dps-http-005) | Contract / MUST | Received access tokens not presented |
| [DPS-HTTP-007](#dps-http-007) | MUST | Tokens not presented (DPS-HTTP-005) |
| [DPS-HTTP-008](#dps-http-008) | MUST | Tokens not presented (DPS-HTTP-005) |
| [DPS-OAUTH-006](#dps-oauth-006) | MUST | `iat` and `exp` not required |
| [DPS-OAUTH-007](#dps-oauth-007) | SHOULD | `jti` replay detection not implemented |

### Open specification questions

14 requirements cannot be assessed until an open question of the
[requirements map](../../../references/requirements-map.md#10-ambiguities-inconsistencies-and-unresolved-decisions) is
resolved.

| Requirement | Basis | Gap |
| --- | --- | --- |
| [DPS-MSG-002](#dps-msg-002) | Contract | Registered endpoint form open (Q-11); callback subpath not tested |
| [DPS-MSG-003](#dps-msg-003) | Contract / Schema | Rejecting a missing input `messageId` not specified (Q-05) |
| [DPS-MSG-004](#dps-msg-004) | Contract / Schema | Rejecting missing values not specified (Q-05) |
| [DPS-MSG-005](#dps-msg-005) | Contract / Schema | Rejecting missing values not specified (Q-05) |
| [DPS-MSG-006](#dps-msg-006) | Contract / Schema | Rejecting missing values not specified (Q-05) |
| [DPS-MSG-008](#dps-msg-008) | Contract / Schema | Rejecting missing values not specified (Q-05) |
| [DPS-MSG-009](#dps-msg-009) | Contract / Schema | Rejecting missing values not specified (Q-05); dataset not used to select data |
| [DPS-MSG-011](#dps-msg-011) | Contract / Schema | Rejecting a missing value not specified (Q-05); claims not retained by the SDK |
| [DPS-API-014](#dps-api-014) | Contract / Schema | Rejecting a missing `messageId` not specified (Q-05) |
| [DPS-API-018](#dps-api-018) | Contract / Schema | Rejecting a missing `messageId` not specified (Q-05); `reason` not tested |
| [DPS-REG-002](#dps-reg-002) | Unresolved conflict | Prose and schema conflict (Q-03) |
| [DPS-REG-006](#dps-reg-006) | Contract / Schema | Endpoint form open (Q-11) |
| [DPS-REG-008](#dps-reg-008) | Contract / Schema | Empty `labels` array sent; prose and schema conflict (Q-03) |
| [DPS-OAUTH-001](#dps-oauth-001) | Contract | Rejecting incomplete peer objects not specified (Q-05) |

### Not verified

24 requirements are implemented, but no passing TCK scenario or local test covers the part named.

| Requirement | Basis | Gap |
| --- | --- | --- |
| [DPS-STM-007](#dps-stm-007) | Contract / MAY | Termination from PREPARED not covered |
| [DPS-STM-010](#dps-stm-010) | Contract | When sending begins not tested; STARTING not applicable |
| [DPS-STM-012](#dps-stm-012) | MUST | Terminate and completed not tested |
| [DPS-MSG-001](#dps-msg-001) | MUST | Outgoing callbacks over HTTPS not tested |
| [DPS-MSG-012](#dps-msg-012) | Contract / Schema | No test |
| [DPS-MSG-013](#dps-msg-013) | Contract / Schema | No test |
| [DPS-API-020](#dps-api-020) | Contract | Client-error response not tested |
| [DPS-REG-001](#dps-reg-001) | Contract | No test |
| [DPS-REG-003](#dps-reg-003) | Contract / MAY / Schema | Rejection of a missing or unsupported `type` not tested |
| [DPS-REG-004](#dps-reg-004) | MAY / Contract | No test |
| [DPS-REG-005](#dps-reg-005) | Contract / Schema | Value not asserted |
| [DPS-REG-007](#dps-reg-007) | Contract / Schema | Value not asserted |
| [DPS-REG-009](#dps-reg-009) | Contract | Update not tested |
| [DPS-REG-013](#dps-reg-013) | MAY / Contract | No HTTP test |
| [DPS-REG-014](#dps-reg-014) | Contract | No test |
| [DPS-REG-015](#dps-reg-015) | MUST / Contract | No test |
| [DPS-EXT-001](#dps-ext-001) | MUST | `@type` not asserted; no schema validation |
| [DPS-EXT-002](#dps-ext-002) | Schema | `@type` not asserted |
| [DPS-HTTP-001](#dps-http-001) | Contract / MUST NOT | Advertised values not tested |
| [DPS-HTTP-006](#dps-http-006) | MUST | No unknown-property test |
| [DPS-HTTP-009](#dps-http-009) | MUST NOT | No dedicated test |
| [DPS-HTTP-010](#dps-http-010) | Schema | Addresses not validated against the schema |
| [DPS-OAUTH-003](#dps-oauth-003) | MUST / MAY | Rotation and multiple keys not tested |
| [DPS-OAUTH-004](#dps-oauth-004) | MUST | `sub` of the data plane's own tokens not checked |
