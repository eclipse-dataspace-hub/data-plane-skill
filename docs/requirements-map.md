# Data-plane requirements map

## Baseline and purpose

This is a reviewable implementation inventory extracted from
[Data Plane Signaling, v1.0-RC4](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md)
and its referenced message schemas on 2026-11-23. The specification remains authoritative. The descriptions below are
implementation-oriented paraphrases, not new protocol rules or a claim of conformance.

The map is independent of any implementation language, SDK, or example. It records only obligations derived from the
pinned sources in [AGENTS.md](../AGENTS.md). SDK support, implementation references, test/TCK evidence, and status
belong in a separate ledger maintained by each implementation, keyed by the requirement IDs below.

The baseline also pins profiles commit
[`cec9098523cdb1e955d848aa299e6b0d26bb57bb`](https://github.com/eclipse-dataplane-signaling/profiles/tree/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications)
and maps the `oauth2_client_credentials` authorization profile in section 7.3; the rest of the profiles inventory,
including the `oauth2_token_exchange` authorization profile, remains unmapped. Authorization profiles are optional, so
section 7.3 applies only to implementations that select that profile.
Coverage includes the full supplied signaling document: concepts, states, messaging, incoming data-plane endpoints,
outgoing control-plane calls, and registration. Local referenced schemas were inspected as well. Referenced DSP
DataAddress and agreement constraints are identified separately; this is not a complete inventory of DSP, transfer
profiles, authorization profiles, or a backend wire protocol.

## Reading and maintaining the map

- IDs are local and stable; they are not upstream requirement numbers.
- **MUST**, **MUST NOT**, **SHOULD**, and **MAY** preserve explicit uppercase terms in the prose.
- **Contract** denotes a declared endpoint, message field, state meaning, or protocol rule without an uppercase term.
- **Schema** denotes a machine-readable constraint. Schema validation alone does not establish semantic compliance.
- **Note** denotes explanatory or lowercase recommendation text, not an additional uppercase MUST or SHOULD.
- Applicability is conditional on role, transfer type, or optional feature where indicated. An implementation that
  excludes an applicable obligation records the exclusion in its ledger; exclusion does not waive the obligation
  (see Q-09).
- Suggested checks are **local test ideas**, not existing tests, TCK mappings, test results, or extra requirements. [TODO refine test cases]
- Non-normative examples are not evidence of correct protocol behavior.

## 1. Transfer concepts and wire-protocol boundaries

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-CON-001 | [Transfer types][s-types] | Contract | Push sends provider data to a consumer-supplied endpoint; pull makes provider data available at a provider-supplied endpoint for consumer access. | Corresponding supported transfer type. | Exercise endpoint ownership and transfer initiation for the selected profile. |
| DPS-CON-002 | [Finite/non-finite data][s-finite] | Contract | Distinguish data with a defined end from data without a specified end; do not equate an ongoing API or stream with an already completed transfer. | Supported dataset/profile semantics. | Check normal end-of-data handling separately from an ongoing stream or API. |
| DPS-CON-003 | [Back channels][s-back] | Contract | If a wire protocol has a back channel, its endpoint is supplied and managed by the provider, for both push and pull. | Back-channel-capable profiles. | Verify back-channel ownership; absence of a back channel is not a failure. |
| DPS-CON-004 | [State machine][s-machine] | Contract | Represent the current physical transfer as a data flow; state transitions correspond to wire-protocol operations. | All data flows. | Verify that reported states reflect backend behavior rather than only HTTP handler execution. |

## 2. State machine and transition timing

### Role-specific entry points

The abstract state diagram is not a sequence of API calls made to both roles. In particular, consumer preparation
is not followed by a provider-style `/dataflows/start` call on that consumer.

| Incoming signal | Receiving data-plane role | Push behavior | Pull behavior |
| --- | --- | --- | --- |
| `POST /dataflows/prepare` | Consumer only, for push and pull. | Prepare the receiving endpoint/resources and return the destination DataAddress at PREPARED. | Initialize the consumer flow and acknowledge PREPARED, without provisioning a receiving endpoint or starting the pull. Backend preparation can be a no-op (working interpretation, Q-11). |
| `POST /dataflows/start` | Provider only. | Start pushing to the received consumer DataAddress; data may arrive before the consumer's started notification. | Prepare/expose the provider's pull access and return its DataAddress at STARTED; the consumer initiates the actual pull later. |
| `POST /dataflows/:id/started` | Consumer only. | Notify the consumer that the provider has started; this is not the prerequisite for receiver readiness. | Convey the provider DataAddress and signal that the consumer may begin pulling. |

Sources: [push messaging](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#push-protocol-messaging),
[pull messaging](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#pull-protocol-messaging),
[Start](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#start),
and [Started Notification](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#started-notification).

Provider endpoint preparation for pull happens during `/start`, not during a provider `/prepare` phase. STARTED
therefore does not require that a consumer has already requested or received bytes. Also distinguish the consumer's
incoming `/:id/started` notification from an outgoing `/transfers/:dataFlowId/dataflow/started` callback.

For consumer pull, "no-op prepare" refers to backend-specific preparation, not the protocol handler: the consumer
still processes the required request fields, initializes/tracks the flow, and reports PREPARED. With no pending
preparation work, the synchronous response is HTTP 200 with DataFlowStatusMessage. No receiving DataAddress is
generated in this phase, and pulling waits for `/:id/started` with the provider address. The no-op characterization
is a working interpretation from review, not an explicit requirement that every pull profile perform zero setup.

### In-progress versus finished preparation/startup

PREPARING and STARTING indicate that the request was accepted but its preparation/startup work is still in progress
when the HTTP response is sent. PREPARED and STARTED indicate that the respective phase has finished successfully.
The distinction is completion timing, not simply whether any setup work exists: no-op setup can finish synchronously,
but so can setup that completes within the incoming request.

| Operation and role | Asynchronous initial response | Later successful completion | Synchronous alternative |
| --- | --- | --- | --- |
| Consumer `/dataflows/prepare` | HTTP 202 with DataFlowStatusMessage in PREPARING and `Location` pointing to the relative status URL. The consumer is still preparing. | Transition to PREPARED and send DataFlowStatusMessage to `POST /transfers/:dataFlowId/dataflow/prepared`; include the receiving DataAddress for push. | Finish preparation during the request and return HTTP 200 with PREPARED. No separate prepared callback is needed for this synchronous outcome. |
| Provider `/dataflows/start` | HTTP 202 with DataFlowStatusMessage in STARTING and `Location` pointing to the relative status URL. Provider startup is still underway. | Transition to STARTED and send DataFlowStatusMessage to `POST /transfers/:dataFlowId/dataflow/started`; include the provider DataAddress for pull. | Finish startup during the request and return HTTP 200 with STARTED. No separate started callback is needed for this synchronous outcome. |

The completion callback is a new outgoing HTTP request to the control plane, not a second response to the original
request. The status endpoint also exposes the current state while preparation/startup proceeds. The specification
does not set a duration threshold for choosing asynchronous handling.

Finishing these phases means PREPARED or STARTED, **not COMPLETED**: COMPLETED is the terminal state for normal
completion of the actual data flow. Consumer `/:id/started` remains a separate, synchronous incoming notification;
it is not an asynchronous provider-start completion callback.

Sources: [asynchronous transitions](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#asynchronous-transitions),
[synchronous operation](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#synchronous-operation),
[Prepare](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#prepare),
[Start](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#start),
and [control-plane callbacks](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#control-plane-endpoint).

### State requirements

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-STM-001 | [State definition][s-state] | MUST | Support the defined state machine, including INITIALIZED, PREPARING, PREPARED, STARTING, STARTED, SUSPENDED, COMPLETED, and TERMINATED. | All implementations; role/profile interpretation needs review (Q-09). | Check model/serialization coverage for all eight states. |
| DPS-STM-002 | [State definition][s-state] | MUST | Support the abstract preparation path: initialization through prepare, PREPARING to PREPARED, and the diagram's PREPARED to STARTING edge. The consumer API subsequently receives `/:id/started`, not `/start`. | Consumer only, push and pull; backend pull preparation may be a no-op (Q-11). Abstract edge interpretation remains Q-01. | Exercise consumer preparation followed by its started notification; do not call provider `/start` on the prepared consumer. |
| DPS-STM-003 | [State definition][s-state], [start][s-start], and [pull messaging][s-pull] | MUST / Contract | Support initialization through provider `/start` and STARTING to STARTED: begin push delivery or make provider pull access ready. | Provider only, for both push and pull. | Start a push with the destination address; start a pull without an input address and verify the provider-generated access address. |
| DPS-STM-004 | [State definition][s-state] | MUST | Support STARTED to SUSPENDED and SUSPENDED to STARTED. | Suspension/resumption. | Suspend and resume a running flow. |
| DPS-STM-005 | [State definition][s-state] | MUST | Support STARTED to COMPLETED; COMPLETED means normal completion and is terminal. | Completion path; finite/non-finite distinctions apply. | Complete a finite transfer normally and inspect its final state. |
| DPS-STM-006 | [State definition][s-state] | Contract / MAY | Termination is available from any nonterminal state; TERMINATED represents ending before normal completion. The diagrams' notes say any state can terminate, with the synchronous note using MAY. | Termination; reconcile with terminal-state prohibition in DPS-STM-007. | Terminate flows in each nonterminal state; see Q-02 before defining terminal-state repeat behavior. |
| DPS-STM-007 | [State definition][s-state] | MUST NOT | Once COMPLETED or TERMINATED is reached, do not transition to another state. | All terminal flows. | Attempt subsequent lifecycle operations and verify no state change; exact rejection codes are unspecified. |
| DPS-STM-008 | [State descriptions][s-state], [prepare][s-prepare], [push messaging][s-push], and [pull messaging][s-pull] | Contract | PREPARING means consumer preparation is still underway at the asynchronous response; PREPARED means it has finished successfully. Push includes receiving endpoint/resources; pull may need no backend setup. | Consumer only, push and pull; no-op interpretation recorded in Q-11. | Hold preparation pending, assert PREPARING, then finish it and assert PREPARED plus callback; separately exercise no-op/quick synchronous preparation. |
| DPS-STM-009 | [State descriptions][s-state], [start][s-start], [pull messaging][s-pull], and [started notification][s-notification] | Contract | STARTING means provider startup is still underway at the asynchronous response; STARTED means startup has finished: push delivery has begun or pull access is ready. The consumer separately reaches STARTED through its synchronous `/:id/started` notification and may initiate pull. | Provider `/start` and consumer `/:id/started`; push and pull. | Hold provider startup pending, assert STARTING, then finish it and assert STARTED plus callback; do not require an already active consumer pull. |
| DPS-STM-010 | [Asynchronous transitions][s-async], [prepare][s-prepare], and [start][s-start] | MAY / Contract | Initial consumer preparation/provider startup may complete asynchronously: acknowledge pending work as PREPARING/STARTING in HTTP 202, then report successful phase completion as PREPARED/STARTED through the corresponding control-plane callback. | Consumer prepare or provider start choosing asynchronous completion; not consumer `/:id/started`. | Verify initial acceptance is not reported as completed setup, and the later callback carries the correct final phase state and original flow ID. |
| DPS-STM-011 | [Asynchronous transitions][s-async] | MUST | Perform all other transitions synchronously. | Transitions other than initial prepare/start. | Do not introduce asynchronous suspend/resume/terminate responses; see Q-03 for callbacks and prepared-to-started timing. |
| DPS-STM-012 | [Synchronous operation][s-sync] | MAY | Consumer prepare/provider start may finish during the incoming request and return PREPARED/STARTED respectively, without exposing intermediate states or requiring a separate phase-completion callback. This covers no-op work and setup that finishes synchronously. | Synchronous consumer preparation or provider startup. | Exercise both no-op and quick setup; assert HTTP 200 with the finished phase state, not HTTP 202 merely because setup work exists. |

## 3. Transfer sequencing, addresses, and suspension

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-SEQ-001 | [Protocol messaging][s-messaging] | Contract | Use the same signaling-to-state mapping for push and pull; their address exchange differs. | Both transfer types when supported. | Compare state changes while checking direction-specific address placement. |
| DPS-SEQ-002 | [Push messaging][s-push] | Contract | A consumer prepare produces the DataAddress at PREPARED that the provider uses as its push destination. | Consumer push receiver. | Verify the prepared result contains a usable consumer address. |
| DPS-SEQ-003 | [Push messaging][s-push] | Contract | The provider starts a push using the destination DataAddress conveyed by its control plane. | Provider push sender. | Verify the backend sends to the supplied consumer endpoint. |
| DPS-SEQ-004 | [Pull messaging][s-pull] and [started notification][s-notification] | Contract | Provider `/start` prepares pull access and generates the DataAddress at STARTED; consumer `/:id/started` receives that address and signals it may begin pulling. | Provider and consumer pull roles; distinct entry points. | Verify provider endpoint readiness/address generation first, then consumer pull initiation using the started notification's address. |
| DPS-SEQ-005 | [Push/pull diagrams][s-push] and [pull][s-pull] | Contract | In push, provider-side normal completion is reported to its control plane and completion is signaled to the consumer data plane; in pull, the consumer reports completion and the provider receives completion signaling. | Corresponding transfer role. | Exercise both directions with a control-plane fixture; do not implement DSP forwarding in the data plane. |
| DPS-SEQ-006 | [Push messaging notes][s-push] | Contract | Return finished PREPARED/STARTED outcomes in the synchronous HTTP response, or first acknowledge pending PREPARING/STARTING work and later send the corresponding prepared/started callback. Setup completion is distinct from data-flow COMPLETED. | Initial consumer prepare/provider start. | Check response versus callback mode and phase state; completion-callback wording conflicts remain tracked in Q-03. |
| DPS-SEQ-007 | [Suspension/resumption][s-suspension] | Contract | A STARTED flow can be suspended and later resumed. | Running transfers. | Suspend a running transfer and resume it. |
| DPS-SEQ-008 | [Suspension/resumption][s-suspension] | Contract | Transfer no data while SUSPENDED. | Suspended transfers. | Verify wire-protocol behavior actually stops data exchange, including pull access. |
| DPS-SEQ-009 | [Suspension/resumption][s-suspension] | Contract | Only the party that initiated suspension can trigger resumption. | Suspension/resumption across participants. | Verify initiator ownership with a fixture; responsibility and missing signaling identity are unresolved (Q-04). |
| DPS-SEQ-010 | [Provider push/provider suspend][s-push-provider] and [consumer suspend][s-push-consumer] | Contract | On push resumption, the consumer data plane is resumed before the provider; the provider receives the resumed consumer DataAddress. | Push roles; either suspension initiator. | Exercise both illustrated initiator sequences and renewed destination addresses. |
| DPS-SEQ-011 | [Consumer pull/provider suspend][s-pull-provider] and [consumer suspend][s-pull-consumer] | Contract | On pull resumption, the provider data plane is resumed before the consumer; the consumer receives the provider DataAddress. | Pull roles; either suspension initiator. | Exercise both illustrated sequences and renewed source addresses. |

## 4. Common transport, identifiers, and message fields

### 4.1 Transport and shared prepare/start fields

The prepare and start schemas inherit the same base message. Requiredness and JSON types below are taken from both
the message tables and the pinned local base schema. Sender-owned values are input contracts, not instructions to
implement DSP negotiation or to independently reverify control-plane claims.

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-MSG-001 | [Base URL][s-base] | MUST | Use HTTPS for the signaling API base URL. | Incoming API and outgoing signaling calls. | Check advertised/configured signaling URLs and actual TLS deployment; HTTP wire-protocol examples do not override this rule. |
| DPS-MSG-002 | [Base URL][s-base] | Contract | Paths are relative to an implementation-specific base URL, which may include a context or version subpath. | All endpoints. | Exercise routing and callback URL construction with a non-root base path. |
| DPS-MSG-003 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `messageId`, described as unique for the message. UUID syntax and replay/deduplication behavior are not specified. | Prepare/start inputs. | Check requiredness/type; use distinct message IDs without inventing a UUID-only or replay rule. |
| DPS-MSG-004 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `participantId`, identifying the sender under DSP. | Prepare/start inputs. | Check missing/wrong-type values and sender identity mapping. |
| DPS-MSG-005 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `counterPartyId`, identifying the counterparty under DSP. | Prepare/start inputs. | Check requiredness/type and preserve the counterparty identity. |
| DPS-MSG-006 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `dataspaceContext`, identifying the context when operating in multiple dataspaces. | Prepare/start inputs, including single-dataspace requests because the field remains required. | Check requiredness/type and context propagation. |
| DPS-MSG-007 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | MUST / Schema | Require string `dataFlowId`; it MUST equal the control-plane-assigned transfer process ID. | Prepare/start inputs. | Use a fixture with a known transfer process ID and preserve it throughout the flow. |
| DPS-MSG-008 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `agreementId`, referring to the agreement negotiated by the control plane. | Prepare/start inputs. | Check requiredness/type and agreement association, without adding negotiation functionality. |
| DPS-MSG-009 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `datasetId`, identifying the dataset to transfer from the DCAT catalog. | Prepare/start inputs. | Check dataset selection against the request rather than the example's field values. |
| DPS-MSG-010 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `profile`, identifying the transfer type/profile. The local schema does not enumerate profiles or enforce URI syntax. | Prepare/start inputs. | Exercise the selected supported profile; unsupported-profile response details require a separate decision (Q-08). |
| DPS-MSG-011 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require object `claims`, containing counterparty DSP claims already verified by the control plane. The schema defines no mandatory claim members. | Prepare/start inputs. | Check object typing and preserve supplied claims; do not require the example's `membership` or `sub` universally. |
| DPS-MSG-012 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | `labels` is optional and, when present, is an array of strings describing flow flavors. | Prepare/start inputs. | Exercise absence and typed values; do not import registration's prose cardinality into these arrays. |
| DPS-MSG-013 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | `metadata` is an optional object usable during preparation/startup; no mandatory backend keys are defined here. | Prepare/start inputs. | Exercise absence and backend-specific metadata without treating example keys as universal. |

### 4.2 Status messages and shared schema limits

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-MSG-014 | [Status message][s-status-msg] and [schema][j-status] | Contract / Schema | DataFlowStatusMessage requires string `messageId`, described as a unique message identifier. | Prepare/start/resume responses and lifecycle/error callbacks. | Check generated message IDs and serialization. |
| DPS-MSG-015 | [Status message][s-status-msg] and [schema][j-status] | MUST / Schema | Require string `dataFlowId`; it MUST equal the originating request's `dataFlowId`. | DataFlowStatusMessage. | Check correlation on responses and callbacks across concurrent flows. |
| DPS-MSG-016 | [Status message][s-status-msg] and [schema][j-status] | Contract / Schema | Require `state` as the current data-flow state, serialized as one of the eight defined uppercase strings. | DataFlowStatusMessage. | Check every defined state and reject accidental enum/name mismatches in generated output. |
| DPS-MSG-017 | [Status message][s-status-msg] and [schema][j-status] | Contract / Schema | `dataAddress` is optional structurally, but direction-specific sequencing still governs when an address must be conveyed. | DataFlowStatusMessage, particularly push preparation and pull startup/resume. | Combine schema checks with DPS-SEQ address checks. |
| DPS-MSG-018 | [Status message][s-status-msg] and [schema][j-status] | Contract / Schema | `error` is an optional string describing a processing error. No universal error object or mandatory error code is defined. | DataFlowStatusMessage, including errored callbacks. | Check serialization and useful error reporting; do not invent required schema fields. |
| DPS-MSG-019 | [Status response][s-status-response] and [schema][j-status-response] | Contract / Schema | DataFlowStatusResponseMessage requires string `dataFlowId` and `state`; state has the same eight-value enum. It does not require `messageId`. | GET status responses. | Distinguish the status-query response from DataFlowStatusMessage. |
| DPS-MSG-020 | [Local schemas][j-directory] | Schema | Local signaling message schemas are open objects: no `additionalProperties: false` is declared. They impose no general nonempty-string, UUID, array-uniqueness, or string-length constraint. | Local schema-based validation; external referenced schemas may add constraints. | Avoid claiming these unstated restrictions are signaling requirements; document any local restrictions separately. |
| DPS-MSG-021 | [Base reference][j-prepare], [authorization reference][j-dp-reg] | Schema / dependency | Resolve inherited message and authorization constraints against the pinned schema content, not an assumed immutable live URL. Local schemas use draft-07. | Validation tooling. | Inspect reference resolution; floating URLs and mixed external dialects are tracked in Q-07. |

## 5. Incoming data-plane API

The listed success shapes and generic 4xx alternatives are endpoint contracts. Unless a row explicitly specifies a
failure, the document does not determine the exact HTTP status or error body for every invalid request.

### 5.1 Prepare and start

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-API-001 | [Prepare][s-prepare], [push messaging][s-push], and [pull messaging][s-pull] | Contract | On the consumer, expose `POST /dataflows/prepare` accepting DataFlowPrepareMessage; initialize the flow and any required resources, reaching PREPARING or PREPARED. Push prepares the receiving endpoint; pull may have no backend preparation work (Q-11). | Consumer only, both push and pull. | Check shared fields and tracked flow state; verify pull prepare neither provisions a receiving endpoint nor begins pulling in the no-op case. |
| DPS-API-002 | [Prepare][s-prepare] | MUST | While consumer preparation remains in PREPARING, acknowledge the request with HTTP 202, DataFlowStatusMessage, and `Location` set to the relative flow-status URL. This is acceptance of pending work, not preparation completion. | Consumer only, asynchronous preparation. | Assert 202/PREPARING and usable Location while work is held pending; then verify PREPARED and the prepared callback (DPS-CB-002). |
| DPS-API-003 | [Prepare][s-prepare] | MUST | If consumer preparation finishes within the request and reaches PREPARED, return HTTP 200 with DataFlowStatusMessage. This applies to no-op or synchronously completed setup. | Consumer only, synchronous preparation. | Assert 200, PREPARED, correlation, and receiving address for push; no separate prepared callback is needed. |
| DPS-API-004 | [Prepare][s-prepare] and [schema][j-prepare] | Contract / Schema | The prepare message uses the shared base fields and optional labels/metadata; endpoint table lists generic HTTP 4xx for client errors. No duplicate-prepare rule is stated. | Prepare input handling. | Exercise malformed inputs without claiming a specific 4xx code or duplicate behavior (Q-08). |
| DPS-API-005 | [Start][s-start], [push messaging][s-push], and [pull messaging][s-pull] | Contract | On the provider, expose `POST /dataflows/start` accepting DataFlowStartMessage, reaching STARTING or STARTED. Start push delivery to the supplied destination, or prepare/expose pull access and generate its address. | Provider only, both push and pull. | Check provider method/path and the distinct push-delivery versus pull-readiness behavior. |
| DPS-API-006 | [Start][s-start] | MUST | While provider startup remains in STARTING, acknowledge the request with HTTP 202, DataFlowStatusMessage, and `Location` set to the relative flow-status URL. Startup has not finished yet. | Provider only, asynchronous start. | Assert 202/STARTING and status Location while work is held pending; then verify STARTED and the started callback (DPS-CB-003). |
| DPS-API-007 | [Start][s-start] | MUST | If provider startup finishes within the request and reaches STARTED, return HTTP 200 with DataFlowStatusMessage. This applies to no-op or synchronously completed startup work. | Provider only, synchronous start. | Assert 200, STARTED, correlation, and provider-generated pull address; no separate started callback is needed for this outcome. |
| DPS-API-008 | [Start message][s-start-msg] | MUST | Return HTTP 4xx if a data flow already exists for the request's `dataFlowId`. | `/dataflows/start`. | Repeat a start for the same ID; reconcile prepared flows via Q-01 rather than silently adding an exception. |
| DPS-API-009 | [Start message][s-start-msg] | Contract / Schema | `dataAddress` is optional structurally and supplies the provider-push destination when applicable. | Provider push start. | Verify typed address handling and actual destination selection. |
| DPS-API-010 | [Start message][s-start-msg] | MUST | Omit `dataAddress` for consumer-pull `/start`; supplying one MUST produce HTTP 4xx. | Provider startup for pull. | Send a pull start with an address and assert a 4xx; the non-normative start example conflicts (Q-05). |

### 5.2 Started notification, suspend, and resume

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-API-011 | [Started notification][s-notification] | Contract / MUST | On the consumer, expose `POST /dataflows/:id/started` with DataFlowStartedNotificationMessage, transition to STARTED, and return HTTP 200 on success. This is not provider `/start`. | Consumer only, both push and pull. | Check push notification handling and pull initiation permission, with synchronous state/response. |
| DPS-API-012 | [Notification message][s-notification-msg] and [schema][j-notification] | Contract / Schema | Require string `messageId`, described as unique. | Started notifications. | Check requiredness/type. |
| DPS-API-013 | [Notification message][s-notification-msg] | Contract / Schema | Optional `dataAddress` conveys the pull source; it must be omitted for provider-push transfers. The prose does not name a mandatory rejection code for violating this omission. | Consumer started notifications. | Exercise pull address use and push omission without inventing a specified exact error. |
| DPS-API-014 | [Started notification][s-notification] | Contract | A pull started notification permits the consumer to fetch; a push notification indicates the provider may already be sending. | Consumer roles. | Verify pull initiation and push readiness independently of notification arrival order. |
| DPS-API-015 | [Implementation notice][s-notification-msg] | SHOULD / MAY | For provider-push, the consumer SHOULD be ready to receive after the prepare response, since the provider MAY send before the consumer receives `/:id/started`. | Consumer push receiver. | Send data before the started notification and inspect receiver readiness; asynchronous interpretation needs review (Q-03). |
| DPS-API-016 | [Suspend][s-suspend] | Contract | Expose `POST /dataflows/:id/suspend` accepting DataFlowSuspendMessage; return HTTP 200 on success or generic HTTP 4xx for client error. | Suspension. | Check endpoint and synchronous backend suspension, not just state mutation. |
| DPS-API-017 | [Suspend message][s-suspend-msg] and [schema][j-suspend] | Contract / Schema | Require unique string `messageId`; optional `reason` is a string describing suspension. | Suspend inputs. | Exercise required ID, optional reason, and wrong JSON types. |
| DPS-API-018 | [Resume][s-resume] | Contract | Expose `POST /dataflows/:id/resume` accepting DataFlowResumeMessage; return HTTP 200 with DataFlowStatusMessage on success or generic HTTP 4xx for client error. | Resumption. | Check synchronous transition, body correlation/state, and restored transfer behavior. |
| DPS-API-019 | [Resume message][s-resume-msg] and [schema][j-resume] | Contract / Schema | Require unique string `messageId`; optional `dataAddress` conveys the resumed source/destination as appropriate. | Resume inputs and address-changing profiles. | Exercise omitted and updated addresses, following DPS-SEQ-010/011. |

### 5.3 Terminate, completed, and status

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-API-020 | [Terminate][s-terminate] | Contract | Expose `POST /dataflows/:id/terminate` accepting DataFlowTerminateMessage; return HTTP 200 on success or generic HTTP 4xx for client error. | Termination. | Check backend termination and terminal-state persistence. |
| DPS-API-021 | [Terminate message][s-terminate-msg] and [schema][j-terminate] | Contract / Schema | Require unique string `messageId`; optional `reason` is a string describing termination. | Terminate inputs. | Exercise requiredness/types and reason handling. |
| DPS-API-022 | [Completed][s-completed] | Contract | Expose `POST /dataflows/:id/completed` with an empty request body; return HTTP 200 on success or generic HTTP 4xx for client error. | Completion notifications. | Check the empty-body endpoint rather than inventing a completion request message. |
| DPS-API-023 | [Completed][s-completed] | Contract | Receive completion on the provider for consumer-pull, and on the consumer for provider-push; it signals normal completion. | Corresponding receiving role. | Verify completion direction and final COMPLETED state. |
| DPS-API-024 | [Status][s-status] | Contract | Expose `GET /dataflows/:id/status` with an empty request body; return HTTP 200 with DataFlowStatusResponseMessage or generic HTTP 4xx for client error. | All managed flows, including polling initial asynchronous operations. | Check method/path, live state, ID, and distinct status response serialization. |

## 6. Outgoing control-plane interactions

These are **data-plane client responsibilities**, not instructions to implement a control-plane server. HTTP 200/4xx
below are the documented peer response contracts. Callback retries, timeouts, and how failures affect a local flow are
not defined in this document.

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-CB-001 | [Control-plane endpoint][s-cp] | MUST | Every control-plane endpoint's `:dataFlowId` path parameter MUST equal the originating prepare/start request's `dataFlowId`. | Callbacks and agreement retrieval. | Check URL/body correlation and routing to the appropriate registered control plane. |
| DPS-CB-002 | [Prepared callback][s-cb-prepared] | Contract | After asynchronously accepted consumer preparation finishes, signal PREPARED using `POST /transfers/:dataFlowId/dataflow/prepared` with DataFlowStatusMessage; peer returns HTTP 200 or generic HTTP 4xx. | Consumer asynchronous preparation; push carries the destination address. Synchronous preparation returns PREPARED in the original response instead. | Capture callback only after successful preparation, checking state, correlation, and push address; distinguish it from data-flow completion. |
| DPS-CB-003 | [Started callback][s-cb-started] | Contract | After asynchronously accepted provider startup finishes, signal STARTED using `POST /transfers/:dataFlowId/dataflow/started` with DataFlowStatusMessage; peer returns HTTP 200 or generic HTTP 4xx. | Provider asynchronous startup; pull carries the access address. Synchronous startup returns STARTED in the original response instead. | Capture callback only after successful startup, checking state, correlation, and pull address; do not confuse it with consumer incoming `/:id/started`. |
| DPS-CB-004 | [Completed callback][s-cb-completed] | Contract | Signal COMPLETED using `POST /transfers/:dataFlowId/dataflow/completed` with DataFlowStatusMessage; peer returns HTTP 200 or generic HTTP 4xx. | Locally observed normal completion, in the role shown by the push/pull sequence. | Capture completion from a push provider or pull consumer; timing wording is unresolved (Q-03). |
| DPS-CB-005 | [Errored callback][s-errored] | Contract | Report a non-recoverable wire-protocol error using `POST /transfers/:dataFlowId/dataflow/errored` with DataFlowStatusMessage; peer returns HTTP 200 or generic HTTP 4xx. | Unrecoverable backend errors. | Inject a terminal backend error and inspect callback state/correlation/error description. |
| DPS-CB-006 | [Errored callback][s-errored] | Contract | The errored request itself does not cause a state transition. | Error callback signaling. | Do not infer an automatic protocol transition solely from sending the notification; local state handling needs review (Q-10). |
| DPS-CB-007 | [Errored note][s-errored] | Note | Report only terminal, non-recoverable errors; handle transient errors in the data plane. This guidance uses lowercase "should". | Backend error classification. | Exercise transient recovery separately from non-recoverable reporting. |
| DPS-CB-008 | [Termination note][s-errored] | Contract | No data-plane-to-control-plane `terminated` callback exists; do not invent one to propagate local termination. | Local termination/error reporting. | Verify callback routes remain the specified ones and distinguish instructed termination from unexpected failure. |
| DPS-CB-009 | [Agreement retrieval][s-agreement] | MAY / Contract | Optionally retrieve the associated agreement using `GET /transfers/:dataFlowId/agreement`; expect HTTP 200 with AgreementResponse or generic HTTP 4xx. | Implementations using agreement retrieval. | Exercise URL correlation, agreement decoding, and peer error handling. |
| DPS-CB-010 | [Agreement response][s-agreement-msg] and [schema][j-agreement] | Schema | AgreementResponse is the DSP Agreement object with required `@context`, not an invented `agreement` wrapper; its constraints depend on referenced DSP schemas. | Agreement retrieval response consumption. | Use a DSP-schema-valid agreement fixture and preserve its JSON-LD context. |

Control-plane-only context, excluded from implementation requirements: the control plane MUST NOT forward an errored
event to the counterparty and decides recovery itself. The associated wire-protocol specification MUST define abnormal
termination. A backend/profile integration needs such a definition, but this package must not implement the control
plane's recovery policy or claim this document defines all wire-level failure semantics.

## 7. Registration and authorization

Registration can be configuration-based, endpoint-based, or both. Neither endpoint registration nor a particular
authorization mechanism is universally mandatory. Once data-plane endpoint registration is offered, deletion is mandatory.

### 7.1 Shared registration behavior and data-plane registration with a control plane

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-REG-001 | [Registration][s-registration] | Contract | Registration can be repeated to update information; updates have replace semantics, not merge semantics. | Supported registration updates. | Replace a registration and check removed optional values are not retained unintentionally. |
| DPS-REG-002 | [Registration][s-registration] | Note | Registration updates can rotate authorization keys; registration granularity is implementation-specific, e.g. deployment or participant. | Registration design and key rotation. | Document granularity; exercise replacement credentials if supported. |
| DPS-REG-003 | [Registration][s-registration] | Note | Security should apply in both signaling directions, through networking controls or a mutual authorization profile. Registration conveys authorization bootstrap information. | Deployment/security design; lowercase "should", not an uppercase MUST. | Document both inbound and outbound protection without assuming a specific OAuth/API-key profile. |
| DPS-REG-004 | [Data-plane registration message][s-dp-reg] and [schema][j-dp-reg] | Contract / Schema | Supply string `dataplaneId` identifying the data plane. | Data-plane registration payload/configuration. | Check requiredness/type and stable registration identity. |
| DPS-REG-005 | [Data-plane registration message][s-dp-reg] and [schema][j-dp-reg] | Contract / Schema | Supply string `endpoint`, the data-plane signaling endpoint; schema declares `format: uri`, while the base URL rule separately requires HTTPS. | Data-plane registration. | Check endpoint URI/TLS and any signaling subpath. |
| DPS-REG-006 | [Data-plane registration message][s-dp-reg] and [profiles][s-profiles] | Contract / Schema | Supply `profiles` as an array of strings for supported transfer profiles; prose requires one or more. Profiles may be standard or dataspace-defined. | Data-plane registration. | Advertise actual supported profiles; schema alone permits an empty array (Q-06). |
| DPS-REG-007 | [Data-plane registration message][s-dp-reg] and [schema][j-dp-reg] | Contract / Schema | Optional `labels` is an array of strings; prose says one or more when supplied. | Registration labels. | Exercise absence and nonempty labels; schema cardinality gap is Q-06. |
| DPS-REG-008 | [Data-plane registration message][s-dp-reg] and [schema][j-dp-reg] | Unresolved conflict | Prose makes `authorization` optional, but the pinned registration schema requires it. | Data-plane registration. | Do not silently decide omission behavior; resolve Q-06. |
| DPS-REG-009 | [Data-plane authorization][s-dp-auth] and [authorization schema][j-auth] | Contract / MAY / Schema | If authorization is supplied, prose requires string `type` naming a supported authorization profile and MAY allow profile-specific properties; the schema does not require `type`. | Authorization objects. | Check selected profile content; mandatory-type discrepancy is Q-06. |
| DPS-REG-010 | [Configuration registration][s-dp-config] | MAY | The control plane may accept configuration-based data-plane registration; configuration application is implementation-specific. | Integration with a control plane using configuration. | Produce agreed registration configuration; do not implement a control-plane configuration server. |
| DPS-REG-011 | [Registration/update endpoint][s-dp-put] | MAY / Contract | If the control plane offers endpoint registration, send DataPlaneRegistrationMessage via `PUT /dataplanes`; peer success is HTTP 200, with generic HTTP 4xx for client error. Reusing `dataplaneId` updates registration. | Optional data-plane registration client. | Exercise initial registration and replace-style update with a fixture. |
| DPS-REG-012 | [Registration/update endpoint][s-dp-put] | MAY / Contract | The peer registration endpoint may require implementation-specific authorization and may have participant/version context in its base path. | Endpoint registration client. | Use the configured base path and agreed authorization mechanism. |
| DPS-REG-013 | [Data-plane deletion][s-dp-delete] | Contract; peer MUST | A control plane offering endpoint registration must expose `DELETE /dataplanes/:dataplaneId`, returning HTTP 204 or generic HTTP 4xx. Calling it is a conditional client integration, not a data-plane server obligation. | Optional deregistration client. | If implemented, check method/path and 204 handling. |

### 7.2 Control-plane registration with the data plane

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-REG-014 | [Control-plane registration type][s-cp-reg] and [schema][j-cp-reg] | Contract / Schema | Require string `controlplaneId` identifying the control plane. | Supported control-plane registration mechanisms. | Check requiredness/type and registration identity. |
| DPS-REG-015 | [Control-plane registration type][s-cp-reg] and [schema][j-cp-reg] | Contract / Schema | Require string `endpoint`, the control-plane signaling base URL for callbacks; schema declares `format: uri`, with HTTPS required by the base URL prose. | Control-plane registration. | Check callback construction with a registered context subpath. |
| DPS-REG-016 | [Control-plane registration type][s-cp-reg] and [schema][j-cp-reg] | Unresolved conflict | Prose makes `authorization` optional, but the pinned schema requires it. | Control-plane registration. | Resolve Q-06 before defining omission validation. |
| DPS-REG-017 | [Control-plane authorization][s-cp-auth] and [authorization schema][j-auth] | Contract / MAY / Schema | Supplied authorization has a prose-mandatory string `type` naming a supported profile and MAY have profile-specific properties; schema omits required `type`. | Control-plane registration authorization. | Validate the chosen profile after resolving Q-06; no universal client-secret requirement exists. |
| DPS-REG-018 | [Control-plane configuration registration][s-cp-config] | MAY | A data plane may accept control-plane registration through implementation-specific configuration. | Configuration-based registration. | Check callback endpoint/credentials can be supplied by the chosen configuration mechanism. |
| DPS-REG-019 | [Endpoint registration][s-cp-put] | MAY / Contract | If offered, expose `PUT /controlplanes` accepting ControlPlaneRegistrationMessage, returning HTTP 200 on success or generic HTTP 4xx for client error. | Optional endpoint-based registration server. | Exercise initial registration with required fields. |
| DPS-REG-020 | [Endpoint registration][s-cp-put] and [registration][s-registration] | Contract | Subsequent PUT calls using the same `controlplaneId` update that registration with replace semantics. | Endpoint-based registration. | Replace endpoint/authorization and check omitted fields are not merged from the old object. |
| DPS-REG-021 | [Endpoint registration][s-cp-put] | MAY / Contract | The endpoint may require implementation-specific authorization; its relative path may sit under participant-specific context. | Endpoint-based registration deployment. | Check agreed authorization and context routing; do not assume OAuth is compulsory. |
| DPS-REG-022 | [Control-plane deletion][s-cp-delete] | MUST / Contract | If endpoint registration is supported, expose `DELETE /controlplanes/:controlplaneId`, returning HTTP 204 on success or generic HTTP 4xx for client error. | Mandatory consequence of enabling DPS-REG-019. | Register, delete, and verify registration removal; unknown-ID details remain unspecified. |
| DPS-REG-023 | [Authorization schema][j-auth] | Schema | AuthorizationEntry declares `type`, `tokenEndpoint`, `clientId`, and `clientSecret` as strings when present, with no required fields or URI format constraints. Other profile-specific properties remain permitted. | Authorization objects in both registration directions. | Check conditional field types; do not make the last three fields mandatory or assume OAuth is universally required. |

### 7.3 Authorization profile: OAuth 2 client credentials

Source: the baseline profiles commit's
[OAuth 2 Client Credentials Grant and Token Claims][p-oauth]. Authorization profiles are optional in general
(implementations SHOULD use one of the defined profiles); these entries apply only to implementations that select
`oauth2_client_credentials`. Other profiles in that document, such as `oauth2_token_exchange`, are not mapped.

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-OAUTH-001 | [Client credentials][p-oauth] | Contract | The authorization object requires `type` equal to `oauth2_client_credentials`, `tokenEndpoint`, `clientId`, and `clientSecret`. Optional `jwks` (inline key set) or `jwksUri` carry the public keys for tokens issued by that party; they should generally not be used together (lowercase guidance). | Authorization objects in both registration directions. | Check required fields for local advertised and peer-registered objects; exercise both `jwks` and `jwksUri` if supported. |
| DPS-OAUTH-002 | [Client credentials][p-oauth] and [token claims][p-oauth-claims] | MUST / MAY | If `jwks` or `jwksUri` was provided, the receiving party MUST verify the token signature with those keys, using the key whose `kid` matches the JWT `kid` header; without `kid`, it MAY try each key. If neither was provided, signature verification is skipped and verification relies on the claims. | Incoming signaling tokens. | Reject wrong signatures with a matching `kid`; exercise missing `kid`, multi-key sets, and key rotation. |
| DPS-OAUTH-003 | [Token claims][p-oauth-claims] | MUST | The `sub` claim identifies the issuing party: it MUST equal `dataplaneId` for data-plane tokens and `controlplaneId` for control-plane tokens. | Incoming control-plane tokens and outgoing data-plane tokens. | Check that incoming `sub` resolves to the registered control plane and that issued tokens carry the data-plane ID. |
| DPS-OAUTH-004 | [Token claims][p-oauth-claims] | MUST | Receiving parties MUST reject expired tokens. | Incoming tokens. | Reject tokens whose `exp` is in the past; document clock-skew handling. |
| DPS-OAUTH-005 | [Token claims][p-oauth-claims] | MUST | The access token MUST be a JWT and MUST contain `iss`, `sub`, `aud` (identifier of the receiving plane), `iat`, and `exp`. | Incoming and issued tokens. | Reject tokens missing each required claim and tokens whose `aud` does not identify the receiving plane. |
| DPS-OAUTH-006 | [Token claims][p-oauth-claims] | SHOULD | Tokens SHOULD contain `jti`; receiving parties SHOULD use it to detect and reject replayed tokens. | Incoming and issued tokens. | Replay a token with the same `jti` and check rejection, or document why replay detection is omitted. |

## 8. Referenced DSP schema constraints

These are dependency constraints observed through the external DSP `2025/1` references, not additional prose invented
for signaling. The references resolve outside the pinned signaling tag. Resolve/version these dependencies before
using them as reproducible evidence; see Q-07. Full nested DSP policy/contract validation remains a separate task.

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-EXT-001 | [DataAddress prose][s-address] | MUST | Support DataAddress serialization as defined by DSP, not just the non-normative signaling example. | Any message carrying an address. | Validate produced addresses against the referenced DSP definition; see Q-05. |
| DPS-EXT-002 | [DSP DataAddress schema][x-address] | Schema | A DataAddress object requires `@type` equal to `DataAddress` and string `endpointType`; `endpoint` is optional and a string when supplied. | DataAddress serialization. | Check required JSON-LD type and endpoint-type value; do not require endpoint universally from the schema alone. |
| DPS-EXT-003 | [DSP DataAddress schema][x-address] | Schema | Optional `endpointProperties` is an array with at least one item when supplied. | Addresses with endpoint properties. | Exercise omission and nonempty properties, not an empty properties array. |
| DPS-EXT-004 | [DSP DataAddress schema][x-address] | Schema | Each endpoint-property object requires `@type` equal to `EndpointProperty`, plus string `name` and `value`. | Endpoint properties, including authorization properties. | Check typed property serialization; the specification example's bearer-token property names are not universal requirements. |
| DPS-EXT-005 | [Agreement schema][j-agreement] and [DSP context schema][x-context] | Schema | AgreementResponse requires `@context`; the referenced context schema is an array of strings containing `https://w3id.org/dspace/2025/1/context.jsonld`. | Optional agreement retrieval. | Decode/validate a valid context without adding this requirement to all signaling messages. |
| DPS-EXT-006 | [Agreement schema][j-agreement] and [DSP Agreement][x-contract] | Schema | The referenced Agreement requires inherited `@id`, `@type` equal to `Agreement`, and string `target`, `assignee`, and `assigner`. | Optional agreement retrieval. | Validate against the complete referenced Agreement definition, not only these summarized fields. |
| DPS-EXT-007 | [DSP Agreement][x-contract] | Schema | The Agreement requires at least one of `permission` or `prohibition`; supplied rule arrays have at least one item. Optional timestamp and nested policy rules have further DSP constraints not fully enumerated here. | Optional agreement retrieval. | Use full DSP schema validation rather than a hand-written partial agreement validator. |

## 9. Ambiguities, inconsistencies, and unresolved decisions

These are review findings, not permission to silently amend the protocol. Record a reviewed interpretation or upstream
clarification before encoding disputed behavior. Keep the original source references and any implementation decision.

| ID | Affected entries | Finding and review action |
| --- | --- | --- |
| Q-01 | DPS-STM-002, DPS-API-008, DPS-API-011 | Role clarification: consumer prepare is followed by consumer `/:id/started`; provider `/start` initializes its own local flow. The duplicate-provider-start rule therefore is not a reason to call `/start` on a prepared consumer. The remaining source ambiguity is the abstract diagram's PREPARED to STARTING edge versus the consumer notification's direct transition to STARTED; do not invent an asynchronous consumer started operation. |
| Q-02 | DPS-STM-006/007 | Notes say any state can terminate, while terminal states MUST NOT transition. Treat terminal-state finality as explicit, but clarify repeated terminate/completed behavior and status codes; no idempotency contract is provided. |
| Q-03 | DPS-STM-010/011/012, DPS-SEQ-005/006, DPS-API-015, DPS-CB-002/003/004 | Only initial prepare/start transitions may be asynchronous, yet the push note says `/prepared`, `/started`, and `/completed` response signals only occur in asynchronous transitions. The completion callbacks are separately defined and illustrated. Clarify callback timing, prepared-to-started timing, and when an asynchronous push receiver must be ready; do not suppress completion reporting merely because initial startup was synchronous. |
| Q-04 | DPS-SEQ-009 | Only the suspension initiator may resume, but suspend/resume messages have no participant/initiator field and arrive from the local control plane. Determine what the control plane enforces and what registration/authenticated context the data plane can use; do not invent a required message field. |
| Q-05 | DPS-API-010, DPS-EXT-001/002/003/004 | The non-normative start example has an `http-pull` profile plus a forbidden start address. Populated address examples omit DSP `@type` values, and status/resume examples use `{}` addresses that fail the referenced DSP schema. Use normative rules and schema-valid fixtures, not these examples verbatim. |
| Q-06 | DPS-REG-006/007/008/009/016/017 | Registration prose makes authorization optional; both schemas require it. Prose requires authorization `type`; its schema does not. Prose requires one or more profiles/registration labels, but schemas lack `minItems`. Resolve these prose/schema differences explicitly rather than treating schema validation as a complete registration contract. |
| Q-07 | DPS-MSG-021, DPS-EXT-001 through DPS-EXT-007, DPS-REG-006/009/017 | Local schema references under `w3id.org/dspace-sig/v1.0` currently redirect to published `HEAD` resources, although inspected content matches the RC4 local dependencies. RC4 profile links use `HEAD`; the baseline pins profiles commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb` instead (section 7.3). DSP schema references are external; inspected DSP schemas use draft 2019-09 while signaling uses draft-07. Other reproducible resolution/validator work remains unresolved; do not silently update the baseline. |
| Q-08 | All incoming API/client integrations | This document does not prescribe specific 400/404/409 codes, a universal HTTP error-body schema, duplicate prepare behavior, replay/idempotency policy, unsupported-profile details, retry/backoff, callback delivery guarantees, or registration deletion effects on active flows. Define necessary local behavior separately, consistent with normative states and endpoint contracts, and check additional profile/TCK constraints before making conformance claims. |
| Q-09 | State, role, and profile applicability | All states/transitions MUST be supported, but endpoint roles differ and the text does not provide a full role/profile conformance matrix. Select the implementation's roles/profiles explicitly and review exclusions; do not infer that a narrow implementation is automatically fully conformant. |
| Q-10 | DPS-CB-005/006/007/008 | An errored callback does not cause a state transition, but reports terminal, non-recoverable wire errors. Determine the local backend/state relationship and abnormal-termination semantics from the selected wire profile; do not assume the callback automatically means TERMINATED or invent a terminated callback. |
| Q-11 | DPS-STM-002/008, DPS-API-001, DPS-CB-002 | Working interpretation from review: prepare is consumer-only for both push and pull, consistent with both RC4 diagrams. For pull, backend preparation can be a no-op, while the consumer still initializes/tracks the flow and returns PREPARED; it does not begin pulling or produce a receiving endpoint. RC4 does not explicitly mandate zero backend setup for every pull profile, so check the selected profile before generalizing. Provider pull endpoint preparation occurs during provider `/start`, and consumer pulling is enabled by `/:id/started`. |

### Deliberate scope exclusions

- DSP negotiation, inter-control-plane Transfer*Message exchanges, and the control plane's recovery/forwarding logic.
- Hosting the control-plane callback, agreement, or `/dataplanes` registration servers.
- A requirement to implement every transfer/authorization profile or optional agreement/registration mode.
- Example-specific tokens, URLs, UUID formats, metadata keys, claim members, and label values.
- Production requirements not defined by this specification, such as persistence technology, metrics, retention,
  deployment orchestration, retry policy, or backend-specific throughput. These may be necessary project requirements,
  but must be labeled separately.

## 10. Review checklist

1. Compare each obligation with its linked source and retain the normative strength.
2. Choose the implementation's roles, transfer profiles, wire protocol, and registration/authorization mode.
3. Resolve or document the Q-* issues that affect that choice.
4. Inspect the pinned SDK, if one is used, and record Handled/Partial/Application-owned/Unresolved decisions with
   pinned references in the implementation's ledger.
5. Inspect the pinned TCK; map actual scenarios and record coverage gaps without assuming coverage from scenario names.
6. Link application code, local tests, and conformance results per requirement ID in the implementation's ledger as
   implementation proceeds.

## Sources

All `s-*` and `j-*` links below target the selected signaling tag; `p-*` links target the baseline profiles commit.
The `x-*` links are external schema identifiers,
whose resolution must be controlled separately.

- [spec]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md
- [s-types]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#data-transfer-types
- [s-finite]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#finite-vs-non-finite-data
- [s-back]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#back-channels
- [s-machine]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#data-flow-state-machine
- [s-state]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#state-machine-definition
- [s-async]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#asynchronous-transitions
- [s-sync]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#synchronous-operation
- [s-messaging]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#protocol-messaging
- [s-address]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#data-address
- [s-push]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#push-protocol-messaging
- [s-pull]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#pull-protocol-messaging
- [s-suspension]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#data-flow-suspensionresumption
- [s-push-provider]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#provider-push---provider-suspendstart
- [s-push-consumer]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#provider-push---consumer-suspendstart
- [s-pull-provider]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#consumer-pull---provider-suspendstart
- [s-pull-consumer]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#consumer-pull---consumer-suspendstart
- [s-base]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#base-url
- [s-prepare]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#prepare
- [s-prepare-msg]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#dataflowpreparemessage
- [s-status-msg]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#dataflowstatusmessage
- [s-start]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#start
- [s-start-msg]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#dataflowstartmessage
- [s-notification]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#started-notification
- [s-notification-msg]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#dataflowstartednotificationmessage
- [s-suspend]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#suspend
- [s-suspend-msg]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#dataflowsuspendmessage
- [s-resume]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#resume
- [s-resume-msg]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#dataflowresumemessage
- [s-terminate]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#terminate
- [s-terminate-msg]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#dataflowterminatemessage
- [s-completed]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#completed
- [s-status]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#status
- [s-status-response]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#dataflowstatusresponsemessage
- [s-cp]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#control-plane-endpoint
- [s-cb-prepared]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#prepared
- [s-cb-started]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#started
- [s-cb-completed]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#completed-1
- [s-errored]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#errored
- [s-agreement]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#agreement-retrieval
- [s-agreement-msg]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#agreementresponse
- [s-registration]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#registration
- [s-dp-reg]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#the-data-plane-registration-message
- [s-profiles]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#transfer-profiles
- [s-dp-auth]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#authorization-object
- [s-dp-config]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#configuration-based-registration
- [s-dp-put]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#registration-and-update-endpoint
- [s-dp-delete]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#deletion
- [s-cp-reg]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#the-control-plane-registration-type
- [s-cp-auth]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#authorization-object-1
- [s-cp-config]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#configuration-based-registration-1
- [s-cp-put]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#endpoint-registration
- [s-cp-delete]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#deletion-1
- [j-directory]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/tree/v1.0-RC4/specifications/schemas
- [j-base]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/DataFlowBaseMessage.schema.json
- [j-prepare]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/DataFlowPrepareMessage.schema.json
- [j-start]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/DataFlowStartMessage.schema.json
- [j-status]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/DataFlowStatusMessage.schema.json
- [j-status-response]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/DataFlowStatusResponseMessage.schema.json
- [j-notification]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/DataFlowStartedNotificationMessage.schema.json
- [j-suspend]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/DataFlowSuspendMessage.schema.json
- [j-resume]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/DataFlowResumeMessage.schema.json
- [j-terminate]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/DataFlowTerminateMessage.schema.json
- [j-agreement]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/AgreementResponse.schema.json
- [j-dp-reg]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/DataPlaneRegistrationMessage.schema.json
- [j-cp-reg]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/ControlPlaneRegistrationMessage.schema.json
- [j-auth]: https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/schemas/AuthorizationEntry.schema.json
- [p-oauth]: https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/authorization-profiles.md#oauth-2-client-credentials-grant
- [p-oauth-claims]: https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/authorization-profiles.md#client-credentials-token-claims
- [x-address]: https://w3id.org/dspace/2025/1/transfer/data-address-schema.json
- [x-context]: https://w3id.org/dspace/2025/1/common/context-schema.json
- [x-contract]: https://w3id.org/dspace/2025/1/negotiation/contract-schema.json