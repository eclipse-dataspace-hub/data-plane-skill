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
and maps the `oauth2_client_credentials` authorization profile in section 7.4; the rest of the profiles inventory,
including the `oauth2_token_exchange` authorization profile, remains unmapped. Authorization profiles are optional, so
section 7.4 applies only to implementations that select that profile.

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
  (see Q-06).
- Suggested checks are **local test ideas**, not prescribed test cases, existing tests, TCK mappings, test results, or
  extra requirements. How behavior not covered by the TCK is verified depends on the transfer technology and the
  implementation, and is recorded in the implementation's ledger (see
  [Conformance and evidence](../AGENTS.md#conformance-and-evidence) in AGENTS.md).
- Non-normative examples are not evidence of correct protocol behavior.

## 1. Transfer concepts and wire-protocol boundaries

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-CON-001 | [Transfer types][s-types] | Contract | Push sends provider data to a consumer-supplied endpoint; pull makes provider data available at a provider-supplied endpoint for consumer access. | Corresponding supported transfer type. | Exercise endpoint ownership and transfer initiation for the selected profile. |
| DPS-CON-002 | [Finite/non-finite data][s-finite] | Contract | Distinguish data with a defined end from data without a specified end; do not equate an ongoing API or stream with an already completed transfer. | Supported dataset/profile semantics. | Check normal end-of-data handling separately from an ongoing stream or API. |
| DPS-CON-003 | [Back channels][s-back] | Contract | If a wire protocol has a back channel, its endpoint is supplied and managed by the provider, for both push and pull. | Back-channel-capable profiles. | Verify back-channel ownership; absence of a back channel is not a failure. |
| DPS-CON-004 | [State machine][s-machine] | Contract | Represent the current physical transfer as a data flow; state transitions correspond to wire-protocol operations. | All data flows. | Verify that reported states reflect backend behavior rather than only HTTP handler execution. |

## 2. State machine and transition timing

The state diagram is role-independent: it is not a sequence of API calls made to both roles. Which role receives
which signal is listed at the start of [section 5](#5-incoming-data-plane-api).

Initial prepare and start can complete synchronously, returning the final state in the HTTP response (DPS-STM-013),
or asynchronously, acknowledging the request and reporting the final state later by callback (DPS-STM-011). The
callback is a new outgoing request to the control plane, not a second response to the original request; the status
endpoint (DPS-API-020) exposes the current state in the meantime. The specification sets no duration threshold for
choosing asynchronous handling. Prepare and start end when PREPARED or STARTED is reached, which only a successful
transition does; COMPLETED is the terminal state for normal completion of the data flow.

The specification does not define how a failed preparation or startup is handled. A data plane can report a
non-recoverable failure with the errored callback (DPS-CB-005); this causes no state transition (DPS-CB-006), and the
control plane decides how to proceed, for example by terminating the flow.

STARTING is not observable on the consumer. The provider data plane reports its own STARTING state only to its control
plane, and the consumer receives the started notification once the provider has reached STARTED. The consumer then
reaches STARTED within that request (DPS-STM-003).

Sources: [asynchronous transitions](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#asynchronous-transitions),
[synchronous operation](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#synchronous-operation),
[Prepare](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#prepare),
[Start](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#start),
and [control-plane callbacks](https://github.com/eclipse-dataplane-signaling/dataplane-signaling/blob/v1.0-RC4/specifications/signaling.md#control-plane-endpoint).

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-STM-001 | [State definition][s-state] | MUST | Support the defined state machine, including INITIALIZED, PREPARING, PREPARED, STARTING, STARTED, SUSPENDED, COMPLETED, and TERMINATED. | All implementations; role/profile interpretation needs review (Q-06). | Check model/serialization coverage for all eight states. |
| DPS-STM-002 | [State definition][s-state] | MUST | On the consumer, support INITIALIZED to PREPARING to PREPARED through prepare (DPS-API-001). | Consumer only, push and pull. | Prepare flows synchronously and asynchronously and check each resulting state. |
| DPS-STM-003 | [State definition][s-state] | MUST | On the consumer, the started notification (DPS-API-010) moves a PREPARED flow to STARTED within the request, as required by DPS-STM-012; the diagram's path through STARTING is not visible on the consumer. | Consumer only, push and pull. | Send the started notification for a PREPARED flow and check that the response and status report STARTED. |
| DPS-STM-004 | [State definition][s-state] | MUST | On the provider, support INITIALIZED to STARTING to STARTED through start (DPS-API-004). | Provider only, push and pull. | Start flows synchronously and asynchronously and check each resulting state. |
| DPS-STM-005 | [State definition][s-state] | MUST | Support STARTED to SUSPENDED and SUSPENDED to STARTED. | Suspension/resumption. | Suspend and resume a running flow. |
| DPS-STM-006 | [State definition][s-state] | MUST | Support STARTED to COMPLETED, representing normal completion; COMPLETED is terminal as described in DPS-STM-008. | Completion path; finite/non-finite distinctions apply. | Complete a finite transfer normally and inspect its final state. |
| DPS-STM-007 | [State definition][s-state] | Contract / MAY | Termination is available from any nonterminal state; TERMINATED represents ending before normal completion. | Nonterminal flows; the explicit terminal-state rule in DPS-STM-008 limits "any state" to nonterminal states. | Terminate flows in each nonterminal state; the response to a repeated terminate or completed on a terminal flow is unspecified (Q-05). |
| DPS-STM-008 | [State definition][s-state] | MUST NOT | Once COMPLETED or TERMINATED is reached, do not transition to another state. | All terminal flows. | Attempt subsequent lifecycle operations and verify no state change; exact rejection codes are unspecified. |
| DPS-STM-009 | [State descriptions][s-state] | Contract | PREPARING: the consumer is preparing to receive or send data, which may involve provisioning resources such as access tokens or preparing data; a consumer that accepts prepare asynchronously reports this state. PREPARED: the consumer is ready to receive or send data. What preparation involves per transfer type is described in DPS-API-001. | Consumer only, push and pull. | Hold preparation pending and assert PREPARING, then let it succeed and assert PREPARED. |
| DPS-STM-010 | [State descriptions][s-state] | Contract | STARTING: the consumer or provider is starting the wire protocol; a provider that accepts start asynchronously reports this state. STARTED: the consumer or provider has started sending data using the wire protocol. What startup involves per transfer type is described in DPS-API-004 and DPS-API-010. | Provider start and consumer started notification; STARTING is observable only on the provider, as noted above. | Hold provider startup pending and assert STARTING, then let it succeed and assert STARTED. |
| DPS-STM-011 | [Asynchronous transitions][s-async] and [push messaging notes][s-push] | MAY | The initial transitions, INITIALIZED to PREPARED through prepare and INITIALIZED to STARTED through start, MAY complete asynchronously: the request is acknowledged in PREPARING or STARTING (DPS-API-002, DPS-API-005) and the final state is reported by callback (DPS-CB-002, DPS-CB-003). | Consumer prepare and provider start; not the consumer started notification. | Hold the work pending and check the acknowledged state, then the callback with the final state. |
| DPS-STM-012 | [Asynchronous transitions][s-async] | MUST | Perform all other transitions synchronously. | Transitions other than initial prepare/start. | Do not introduce asynchronous suspend/resume/terminate responses; the `/completed` callback is not affected (Q-01). |
| DPS-STM-013 | [Synchronous operation][s-sync] and [push messaging notes][s-push] | MAY | Prepare and start MAY instead complete within the incoming request and return PREPARED or STARTED directly (DPS-API-003, DPS-API-006), without exposing an intermediate state or sending a prepared or started callback. This also covers setup work that finishes within the request. | Consumer prepare and provider start. | Exercise no-op and quick setup; expect HTTP 200 with the final state, not HTTP 202 merely because setup work exists. |

## 3. Transfer sequencing and addresses

Signaling messages map to state transitions in the same way for push and pull; the transfer types differ in when
DataAddresses are transmitted ([protocol messaging][s-messaging]).

### 3.1 Push and pull sequences

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-SEQ-001 | [Push messaging][s-push] | Contract | A consumer prepare produces the DataAddress at PREPARED that the provider uses as its push destination. | Consumer push receiver. | Verify the prepared result contains a usable consumer address. |
| DPS-SEQ-002 | [Push messaging][s-push] | Contract | The provider starts a push using the destination DataAddress conveyed by its control plane. | Provider push sender. | Verify the backend sends to the supplied consumer endpoint. |
| DPS-SEQ-003 | [Pull messaging][s-pull] and [started notification][s-notification] | Contract | Provider `/start` prepares pull access and generates the DataAddress at STARTED; consumer `/:id/started` receives that address and signals it may begin pulling. | Provider and consumer pull roles; distinct entry points. | Verify provider endpoint readiness/address generation first, then consumer pull initiation using the started notification's address. |
| DPS-SEQ-004 | [Push/pull diagrams][s-push] and [pull][s-pull] | Contract | In push, provider-side normal completion is reported to its control plane and completion is signaled to the consumer data plane; in pull, the consumer reports completion and the provider receives completion signaling. | Corresponding transfer role. | Exercise both directions with a control-plane fixture; do not implement DSP forwarding in the data plane. |

### 3.2 Suspension and resumption

Only the party that initiated a suspension can trigger its resumption ([suspension/resumption][s-suspension]). This
concerns participants and is enforced by the control planes over DSP: in all four illustrated sequences, each data
plane receives suspend and resume only from its own control plane, and the messages carry no initiator. It is
therefore not a data-plane requirement. The transitions between STARTED and SUSPENDED are described in DPS-STM-005,
and the suspend and resume endpoints are listed in [section 5.2](#52-suspend-and-resume).

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-SEQ-005 | [Suspension/resumption][s-suspension] | Contract | Transfer no data while SUSPENDED. | Suspended transfers. | Verify wire-protocol behavior actually stops data exchange, including pull access. |
| DPS-SEQ-006 | [Provider push/provider suspend][s-push-provider] and [consumer suspend][s-push-consumer] | Contract | On push resumption, the consumer data plane is resumed before the provider; the provider receives the resumed consumer DataAddress. | Push roles; either suspension initiator. | Exercise both illustrated initiator sequences and renewed destination addresses. |
| DPS-SEQ-007 | [Consumer pull/provider suspend][s-pull-provider] and [consumer suspend][s-pull-consumer] | Contract | On pull resumption, the provider data plane is resumed before the consumer; the consumer receives the provider DataAddress. | Pull roles; either suspension initiator. | Exercise both illustrated sequences and renewed source addresses. |

## 4. Common transport, identifiers, and message fields

### 4.1 Transport, message IDs, and shared prepare/start fields

The prepare and start schemas inherit the same base message. Requiredness and JSON types below are taken from both
the message tables and the pinned local base schema. Sender-owned values are input contracts, not instructions to
implement DSP negotiation or to independently reverify control-plane claims.

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-MSG-001 | [Base URL][s-base] | MUST | Use HTTPS for the signaling API base URL. | Incoming API and outgoing signaling calls. | Check advertised/configured signaling URLs and actual TLS deployment; HTTP wire-protocol examples do not override this rule. |
| DPS-MSG-002 | [Base URL][s-base] | Contract | Paths are relative to an implementation-specific base URL, which may include a context or version subpath. | All endpoints. | Exercise routing and callback URL construction with a non-root base path. |
| DPS-MSG-003 | Message tables for [prepare][s-prepare-msg], [start][s-start-msg], [started notification][s-notification-msg], [suspend][s-suspend-msg], [resume][s-resume-msg], [terminate][s-terminate-msg], and [status][s-status-msg]; schemas [base][j-base], [notification][j-notification], [suspend][j-suspend], [resume][j-resume], [terminate][j-terminate], and [status][j-status] | Contract / Schema | Every signaling message except DataFlowStatusResponseMessage (DPS-MSG-018) requires string `messageId`, described as unique for the message. UUID syntax and replay/deduplication behavior are not specified. | Prepare, start, started notification, suspend, resume, and terminate inputs; DataFlowStatusMessage outputs. | Check requiredness and type on inputs and generated IDs on outputs, without inventing a UUID-only or replay rule. |
| DPS-MSG-004 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `participantId`, identifying the sender under DSP. | Prepare/start inputs. | Check missing/wrong-type values and sender identity mapping. |
| DPS-MSG-005 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `counterPartyId`, identifying the counterparty under DSP. | Prepare/start inputs. | Check requiredness/type and preserve the counterparty identity. |
| DPS-MSG-006 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `dataspaceContext`, identifying the context when operating in multiple dataspaces. | Prepare/start inputs, including single-dataspace requests because the field remains required. | Check requiredness/type and context propagation. |
| DPS-MSG-007 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | MUST / Schema | Require string `dataFlowId`; it MUST equal the control-plane-assigned transfer process ID. | Prepare/start inputs. | Use a fixture with a known transfer process ID and preserve it throughout the flow. |
| DPS-MSG-008 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `agreementId`, referring to the agreement negotiated by the control plane. | Prepare/start inputs. | Check requiredness/type and agreement association, without adding negotiation functionality. |
| DPS-MSG-009 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `datasetId`, identifying the dataset to transfer from the DCAT catalog. | Prepare/start inputs. | Check dataset selection against the request rather than the example's field values. |
| DPS-MSG-010 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require string `profile`, identifying the transfer type/profile. The local schema does not enumerate profiles or enforce URI syntax. | Prepare/start inputs. | Exercise the selected supported profile; unsupported-profile response details require a separate decision (Q-05). |
| DPS-MSG-011 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | Require object `claims`, containing counterparty DSP claims already verified by the control plane. The schema defines no mandatory claim members. | Prepare/start inputs. | Check object typing and preserve supplied claims; do not require the example's `membership` or `sub` universally. |
| DPS-MSG-012 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | `labels` is optional and, when present, is an array of strings describing flow flavors. | Prepare/start inputs. | Exercise absence and typed values; do not import registration's prose cardinality into these arrays. |
| DPS-MSG-013 | [Prepare fields][s-prepare-msg], [start fields][s-start-msg], [base schema][j-base] | Contract / Schema | `metadata` is an optional object usable during preparation/startup; no mandatory backend keys are defined here. | Prepare/start inputs. | Exercise absence and backend-specific metadata without treating example keys as universal. |

### 4.2 Status messages and shared schema limits

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-MSG-014 | [Status message][s-status-msg] and [schema][j-status] | MUST / Schema | Require string `dataFlowId`; it MUST equal the originating request's `dataFlowId`. | DataFlowStatusMessage. | Check correlation on responses and callbacks across concurrent flows. |
| DPS-MSG-015 | [Status message][s-status-msg] and [schema][j-status] | Contract / Schema | Require `state` as the current data-flow state, serialized as one of the eight defined uppercase strings. | DataFlowStatusMessage. | Check every defined state and reject accidental enum/name mismatches in generated output. |
| DPS-MSG-016 | [Status message][s-status-msg] and [schema][j-status] | Contract / Schema | `dataAddress` is optional structurally, but when an address must be conveyed is governed by DPS-SEQ-001 and DPS-SEQ-003 for prepare and start, and by DPS-SEQ-006 and DPS-SEQ-007 for resumption. | DataFlowStatusMessage, particularly push preparation and pull startup/resume. | Combine schema checks with the address checks of the referenced DPS-SEQ entries. |
| DPS-MSG-017 | [Status message][s-status-msg] and [schema][j-status] | Contract / Schema | `error` is an optional string describing a processing error. No universal error object or mandatory error code is defined. | DataFlowStatusMessage, including errored callbacks. | Check serialization and useful error reporting; do not invent required schema fields. |
| DPS-MSG-018 | [Status response][s-status-response] and [schema][j-status-response] | Contract / Schema | DataFlowStatusResponseMessage requires string `dataFlowId` and `state`; state has the same eight-value enum. It does not require `messageId`. | GET status responses. | Distinguish the status-query response from DataFlowStatusMessage. |

The local signaling message schemas ([directory][j-directory]) are open objects: none declares
`additionalProperties: false`, and they impose no general nonempty-string, UUID, array-uniqueness, or string-length
constraint. Document any stricter local validation separately rather than presenting it as a signaling requirement.
The local schemas use JSON Schema draft-07; resolve inherited message and authorization constraints against the
pinned schema content, not an assumed immutable live URL (Q-04).

## 5. Incoming data-plane API

The listed success shapes and generic 4xx alternatives are endpoint contracts. Unless a row explicitly specifies a
failure, the document does not determine the exact HTTP status or error body for every invalid request.

Prepare, start, the started notification, and completed are each received by one role only. In particular, a
prepared consumer flow continues with `/:id/started`, never with a provider-style `/dataflows/start`, and the
consumer's incoming `/:id/started` notification is distinct from the outgoing `started` callback (DPS-CB-003).

| Incoming signal | Receiving role | Requirements |
| --- | --- | --- |
| `POST /dataflows/prepare` | Consumer, push and pull | DPS-API-001 to DPS-API-003; addresses as in DPS-SEQ-001 |
| `POST /dataflows/start` | Provider, push and pull | DPS-API-004 to DPS-API-009; addresses as in DPS-SEQ-002 and DPS-SEQ-003 |
| `POST /dataflows/:id/started` | Consumer, push and pull | DPS-API-010 to DPS-API-012 |
| `POST /dataflows/:id/suspend`, `/resume` | Both roles | DPS-API-013 to DPS-API-016; semantics in section 3.2 |
| `POST /dataflows/:id/terminate`, `GET /dataflows/:id/status` | Both roles | DPS-API-017, DPS-API-018, DPS-API-020 |
| `POST /dataflows/:id/completed` | Provider for pull, consumer for push | DPS-API-019 |

### 5.1 Prepare, start, and started notification

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-API-001 | [Prepare][s-prepare] and [schema][j-prepare], [push messaging][s-push], and [pull messaging][s-pull] | Contract | On the consumer, expose `POST /dataflows/prepare` accepting DataFlowPrepareMessage; initialize the flow and any required resources, reaching PREPARING or PREPARED (DPS-STM-002). For push, preparation provisions the endpoint that will later receive the pushed data, and its DataAddress is returned at PREPARED (DPS-SEQ-001). For pull, the provider supplies the address later (DPS-SEQ-003), so backend preparation depends on the profile and may be a no-op. | Consumer only, both push and pull. | Check shared fields and tracked flow state; verify pull prepare neither provisions a receiving endpoint nor begins pulling in the no-op case. |
| DPS-API-002 | [Prepare][s-prepare] | MUST | While consumer preparation remains in PREPARING, acknowledge the request with HTTP 202, DataFlowStatusMessage, and `Location` set to the relative flow-status URL. | Consumer only, asynchronous preparation. | Assert 202/PREPARING and usable Location while work is held pending; then verify PREPARED and the prepared callback (DPS-CB-002). |
| DPS-API-003 | [Prepare][s-prepare] | MUST | If consumer preparation finishes within the request and reaches PREPARED, return HTTP 200 with DataFlowStatusMessage. This covers synchronous completion as described in DPS-STM-013. | Consumer only, synchronous preparation. | Assert 200, PREPARED, correlation, and receiving address for push; no separate prepared callback is needed. |
| DPS-API-004 | [Start][s-start] and [schema][j-start] | Contract | On the provider, expose `POST /dataflows/start` accepting DataFlowStartMessage, reaching STARTING or STARTED (DPS-STM-004). Push and pull behavior is described in DPS-SEQ-002 and DPS-SEQ-003. | Provider only, both push and pull. | Check method and path, and the distinct push-delivery and pull-readiness behavior. |
| DPS-API-005 | [Start][s-start] | MUST | While provider startup remains in STARTING, acknowledge the request with HTTP 202, DataFlowStatusMessage, and `Location` set to the relative flow-status URL. | Provider only, asynchronous start. | Assert 202/STARTING and status Location while work is held pending; then verify STARTED and the started callback (DPS-CB-003). |
| DPS-API-006 | [Start][s-start] | MUST | If provider startup finishes within the request and reaches STARTED, return HTTP 200 with DataFlowStatusMessage. This covers synchronous completion as described in DPS-STM-013. | Provider only, synchronous start. | Assert 200, STARTED, correlation, and provider-generated pull address; no separate started callback is needed for this outcome. |
| DPS-API-007 | [Start message][s-start-msg] | MUST | Return HTTP 4xx if a data flow already exists for the request's `dataFlowId`. | `/dataflows/start`. | Repeat a start for the same ID; a prepared consumer flow is started via `/:id/started`, not `/start`, so this rule does not apply to it. |
| DPS-API-008 | [Start message][s-start-msg] | Contract / Schema | `dataAddress` is optional structurally and supplies the provider-push destination when applicable (DPS-SEQ-002). | Provider push start. | Verify typed address handling and actual destination selection. |
| DPS-API-009 | [Start message][s-start-msg] | MUST | Omit `dataAddress` for consumer-pull `/start`; supplying one MUST produce HTTP 4xx. | Provider startup for pull. | Send a pull start with an address and assert a 4xx; the non-normative start example conflicts (Q-02). |
| DPS-API-010 | [Started notification][s-notification] | Contract / MUST | On the consumer, expose `POST /dataflows/:id/started` with DataFlowStartedNotificationMessage and return HTTP 200 on success, transitioning to STARTED as described in DPS-STM-003. This is not provider `/start`. | Consumer only, both push and pull. | Check the synchronous state change and response for push and pull. |
| DPS-API-011 | [Notification message][s-notification-msg] | Contract / Schema | Optional `dataAddress` conveys the pull source; it must be omitted for provider-push transfers. The prose does not name a mandatory rejection code for violating this omission. | Consumer started notifications. | Exercise pull address use and push omission without inventing a specified exact error. |
| DPS-API-012 | [Implementation notice][s-notification-msg] | SHOULD / MAY | For provider-push, the consumer SHOULD be ready to receive after the prepare response, since the provider MAY send before the consumer receives `/:id/started`. | Consumer push receiver. | Send data before the started notification and inspect receiver readiness; with asynchronous preparation, readiness applies once PREPARED is reported in the callback. |

### 5.2 Suspend and resume

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-API-013 | [Suspend][s-suspend] | Contract | Expose `POST /dataflows/:id/suspend` accepting DataFlowSuspendMessage; return HTTP 200 on success or generic HTTP 4xx for client error. | Suspension, with the semantics described in section 3.2. | Check endpoint and synchronous backend suspension, not just state mutation. |
| DPS-API-014 | [Suspend message][s-suspend-msg] and [schema][j-suspend] | Contract / Schema | Optional `reason` is a string describing the suspension; `messageId` is required as described in DPS-MSG-003. | Suspend inputs. | Exercise the optional reason and wrong JSON types. |
| DPS-API-015 | [Resume][s-resume] | Contract | Expose `POST /dataflows/:id/resume` accepting DataFlowResumeMessage; return HTTP 200 with DataFlowStatusMessage on success or generic HTTP 4xx for client error. | Resumption, with the semantics described in section 3.2. | Check synchronous transition, body correlation/state, and restored transfer behavior. |
| DPS-API-016 | [Resume message][s-resume-msg] and [schema][j-resume] | Contract / Schema | Optional `dataAddress` conveys the resumed source or destination address, as described in DPS-SEQ-006 and DPS-SEQ-007; `messageId` is required as described in DPS-MSG-003. | Resume inputs and address-changing profiles. | Exercise omitted and updated addresses. |

### 5.3 Terminate, completed, and status

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-API-017 | [Terminate][s-terminate] | Contract | Expose `POST /dataflows/:id/terminate` accepting DataFlowTerminateMessage; return HTTP 200 on success or generic HTTP 4xx for client error. | Termination. | Check backend termination and terminal-state persistence. |
| DPS-API-018 | [Terminate message][s-terminate-msg] and [schema][j-terminate] | Contract / Schema | Optional `reason` is a string describing the termination; `messageId` is required as described in DPS-MSG-003. | Terminate inputs. | Exercise the optional reason and wrong JSON types. |
| DPS-API-019 | [Completed][s-completed] | Contract | Expose `POST /dataflows/:id/completed` with an empty request body; return HTTP 200 on success or generic HTTP 4xx for client error. The signal reports normal completion. | Receiving role as described in DPS-SEQ-004. | Check the empty-body endpoint and the final COMPLETED state, without inventing a completion request message. |
| DPS-API-020 | [Status][s-status] | Contract | Expose `GET /dataflows/:id/status` with an empty request body; return HTTP 200 with DataFlowStatusResponseMessage or generic HTTP 4xx for client error. | All managed flows, including polling initial asynchronous operations. | Check method/path, live state, ID, and distinct status response serialization. |

## 6. Outgoing control-plane interactions

These are **data-plane client responsibilities**, not instructions to implement a control-plane server.

The control plane answers each request in this section with HTTP 200 on success or a generic HTTP 4xx for a client
error, and the data plane has to handle both. How it handles an error response is not specified and is decided per
implementation: whether it can recover, for example by correcting and resending the request, or whether the failure is
non-recoverable. The state machine has no error state, so such a failure does not change the flow's state by itself;
how it is surfaced, for example by logging, is also an implementation decision. Retries and timeouts are not
specified either.

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-CB-001 | [Control-plane endpoint][s-cp] | MUST | Every control-plane endpoint's `:dataFlowId` path parameter MUST equal the originating prepare/start request's `dataFlowId`. | Callbacks and agreement retrieval. | Check URL/body correlation and routing to the appropriate registered control plane. |
| DPS-CB-002 | [Prepared callback][s-cb-prepared] | Contract | When asynchronously accepted consumer preparation (DPS-STM-011) has succeeded and PREPARED is reached, signal it using `POST /transfers/:dataFlowId/dataflow/prepared` with DataFlowStatusMessage. A non-recoverable preparation failure is reported with the errored callback instead, as described in DPS-CB-005. | Consumer asynchronous preparation; for push, the message carries the destination address (DPS-SEQ-001). | Capture the callback once PREPARED is reached, checking state, correlation, and push address; inject a preparation failure and expect no prepared callback. |
| DPS-CB-003 | [Started callback][s-cb-started] | Contract | When asynchronously accepted provider startup (DPS-STM-011) has succeeded and STARTED is reached, signal it using `POST /transfers/:dataFlowId/dataflow/started` with DataFlowStatusMessage. A non-recoverable startup failure is reported with the errored callback instead, as described in DPS-CB-005. | Provider asynchronous startup; for pull, the message carries the access address (DPS-SEQ-003). | Capture the callback once STARTED is reached, checking state, correlation, and pull address; inject a startup failure and expect no started callback; do not confuse it with the consumer's incoming `/:id/started`. |
| DPS-CB-004 | [Completed callback][s-cb-completed] | Contract | When the data transfer has completed normally, signal COMPLETED using `POST /transfers/:dataFlowId/dataflow/completed` with DataFlowStatusMessage. | Provider for push flows, consumer for pull flows (DPS-SEQ-004). | Capture completion from a push provider and a pull consumer, also when prepare/start completed synchronously (Q-01). |
| DPS-CB-005 | [Errored callback][s-errored] | Contract | Report a non-recoverable wire-protocol error using `POST /transfers/:dataFlowId/dataflow/errored` with DataFlowStatusMessage. | Unrecoverable backend errors. | Inject a terminal backend error and inspect callback state/correlation/error description. |
| DPS-CB-006 | [Errored callback][s-errored] | Contract | The errored request itself does not cause a state transition. | Error callback signaling. | Verify the local state is unchanged after sending the notification; recovery, for example termination, is decided by the control plane. |
| DPS-CB-007 | [Errored note][s-errored] | Note | Report only terminal, non-recoverable errors; handle transient errors in the data plane. This guidance uses lowercase "should". | Backend error classification. | Exercise transient recovery separately from non-recoverable reporting. |
| DPS-CB-008 | [Agreement retrieval][s-agreement] and [agreement response][s-agreement-msg] | MAY / Contract | MAY retrieve the associated agreement using `GET /transfers/:dataFlowId/agreement`; a successful response carries AgreementResponse, the DSP Agreement object constrained as described in DPS-EXT-005 to DPS-EXT-007. | Implementations using agreement retrieval. | Exercise URL correlation, agreement decoding with a DSP-schema-valid fixture, and peer error handling. |

Context, not data-plane requirements: the control plane MUST NOT forward an errored event to the counterparty and
decides recovery itself. No data-plane-to-control-plane `terminated` callback exists, because terminations detected
independently by both sides could not be correlated; do not invent one to report local termination. What counts as
abnormal termination is left to the wire protocol specification (Q-07).

## 7. Registration and authorization

Registration can be configuration-based, endpoint-based, or both. Neither endpoint registration nor a particular
authorization mechanism is universally mandatory.

Registration granularity is implementation-specific, for example per deployment or per participant, and
authorization keys can be rotated by updating a registration. Security should be enforced in both signaling
directions, at the network layer or with a mutual authorization profile; registration conveys the data needed to
bootstrap authorization. A control plane MAY accept data-plane registration through configuration, applied in an
implementation-specific way ([registration][s-registration], [configuration-based registration][s-dp-config]).

### 7.1 Shared registration behavior

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-REG-001 | [Registration][s-registration] | Contract | Registration can be repeated to update information; updates have replace semantics, not merge semantics. | Supported registration updates. | Replace a registration and check removed optional values are not retained unintentionally. |
| DPS-REG-002 | [Data-plane registration message][s-dp-reg], [control-plane registration type][s-cp-reg], and their schemas ([data plane][j-dp-reg], [control plane][j-cp-reg]) | Unresolved conflict | The prose makes `authorization` optional in both registration messages, but both pinned schemas require it. | Data-plane and control-plane registration. | Do not silently decide omission behavior; resolve Q-03. |
| DPS-REG-003 | [Data-plane authorization][s-dp-auth], [control-plane authorization][s-cp-auth], and [authorization schema][j-auth] | Contract / MAY / Schema | A supplied authorization object requires string `type` naming a supported authorization profile in the prose, and MAY have profile-specific properties; the schema does not require `type`. | Authorization objects in both registration directions. | Check the selected profile's content without assuming a universal client secret; the mandatory-type discrepancy is Q-03. |
| DPS-REG-004 | [Registration/update endpoint][s-dp-put] and [endpoint registration][s-cp-put] | MAY / Contract | Either registration endpoint may require implementation-specific authorization, such as OAuth 2.0 or an API key, and its relative path may include context such as a participant ID or API version. | Endpoint-based registration in either direction. | Use the configured base path and the agreed authorization mechanism; do not assume OAuth is compulsory. |

### 7.2 Data-plane registration with a control plane

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-REG-005 | [Data-plane registration message][s-dp-reg] and [schema][j-dp-reg] | Contract / Schema | Supply string `dataplaneId` identifying the data plane. | Data-plane registration payload/configuration. | Check requiredness/type and stable registration identity. |
| DPS-REG-006 | [Data-plane registration message][s-dp-reg] and [schema][j-dp-reg] | Contract / Schema | Supply string `endpoint`, the data-plane signaling endpoint; schema declares `format: uri`, while HTTPS is required as described in DPS-MSG-001. | Data-plane registration. | Check endpoint URI/TLS and any signaling subpath. |
| DPS-REG-007 | [Data-plane registration message][s-dp-reg] and [profiles][s-profiles] | Contract / Schema | Supply `profiles` as an array of strings for supported transfer profiles; prose requires one or more. Profiles may be standard or dataspace-defined. | Data-plane registration. | Advertise actual supported profiles; schema alone permits an empty array (Q-03). |
| DPS-REG-008 | [Data-plane registration message][s-dp-reg] and [schema][j-dp-reg] | Contract / Schema | Optional `labels` is an array of strings; prose says one or more when supplied. | Registration labels. | Exercise absence and nonempty labels; schema cardinality gap is Q-03. |
| DPS-REG-009 | [Registration/update endpoint][s-dp-put] and [data-plane deletion][s-dp-delete] | Contract | If the control plane offers endpoint registration, the data plane may register by sending DataPlaneRegistrationMessage via `PUT /dataplanes` (HTTP 200 or generic HTTP 4xx); reusing `dataplaneId` updates the registration, as described in DPS-REG-001. It may deregister using `DELETE /dataplanes/:dataplaneId` (HTTP 204 or generic HTTP 4xx). | Optional data-plane registration client. | Exercise registration, replace-style update, and deregistration with a fixture. |

Context, not a data-plane requirement: a control plane that supports endpoint registration MUST also support
endpoint deletion ([data-plane deletion][s-dp-delete]).

### 7.3 Control-plane registration with the data plane

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-REG-010 | [Control-plane registration type][s-cp-reg] and [schema][j-cp-reg] | Contract / Schema | Require string `controlplaneId` identifying the control plane. | Supported control-plane registration mechanisms. | Check requiredness/type and registration identity. |
| DPS-REG-011 | [Control-plane registration type][s-cp-reg] and [schema][j-cp-reg] | Contract / Schema | Require string `endpoint`, the control-plane signaling base URL for callbacks; schema declares `format: uri`, with HTTPS required as described in DPS-MSG-001. | Control-plane registration. | Check callback construction with a registered context subpath. |
| DPS-REG-012 | [Control-plane configuration registration][s-cp-config] | MAY | A data plane may accept control-plane registration through implementation-specific configuration. | Configuration-based registration. | Check callback endpoint/credentials can be supplied by the chosen configuration mechanism. |
| DPS-REG-013 | [Endpoint registration][s-cp-put] | MAY / Contract | If offered, expose `PUT /controlplanes` accepting ControlPlaneRegistrationMessage, returning HTTP 200 on success or generic HTTP 4xx for client error. | Optional endpoint-based registration server. | Exercise initial registration with required fields. |
| DPS-REG-014 | [Endpoint registration][s-cp-put] and [registration][s-registration] | Contract | Subsequent PUT calls using the same `controlplaneId` update that registration, with replace semantics as described in DPS-REG-001. | Endpoint-based registration. | Replace endpoint and authorization and check omitted fields are not merged from the old object. |
| DPS-REG-015 | [Control-plane deletion][s-cp-delete] | MUST / Contract | If endpoint registration is supported, expose `DELETE /controlplanes/:controlplaneId`, returning HTTP 204 on success or generic HTTP 4xx for client error. | Mandatory consequence of enabling DPS-REG-013. | Register, delete, and verify registration removal; unknown-ID details remain unspecified. |

### 7.4 Authorization profile: OAuth 2 client credentials

Source: the baseline profiles commit's
[OAuth 2 Client Credentials Grant and Token Claims][p-oauth]. Authorization profiles are optional in general
(implementations SHOULD use one of the defined profiles); these entries apply only to implementations that select
`oauth2_client_credentials`. Other profiles in that document, such as `oauth2_token_exchange`, are not mapped.

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-OAUTH-001 | [Client credentials][p-oauth] | Contract | The authorization object requires `type` equal to `oauth2_client_credentials`, `tokenEndpoint`, `clientId`, and `clientSecret`. Optional `jwks` (inline key set) or `jwksUri` carry the public keys for tokens issued by that party; they should generally not be used together (lowercase guidance). | Authorization objects in both registration directions. | Check required fields for local advertised and peer-registered objects; exercise both `jwks` and `jwksUri` if supported. |
| DPS-OAUTH-002 | [Authorization schema][j-auth] and [client credentials][p-oauth] | Schema | The signaling AuthorizationEntry schema declares `tokenEndpoint`, `clientId`, and `clientSecret` only as optional strings, without URI format constraints, and does not declare `jwks` or `jwksUri`; being an open schema, it permits them. Schema validation therefore does not enforce DPS-OAUTH-001. | Authorization objects in both registration directions. | Validate the profile's required fields in addition to the schema; check that `jwks`/`jwksUri` are accepted. |
| DPS-OAUTH-003 | [Client credentials][p-oauth] and [token claims][p-oauth-claims] | MUST / MAY | If `jwks` or `jwksUri` was provided, the receiving party MUST verify the token signature with those keys, using the key whose `kid` matches the JWT `kid` header; without `kid`, it MAY try each key. If neither was provided, signature verification is skipped and verification relies on the claims. | Incoming signaling tokens. | Reject wrong signatures with a matching `kid`; exercise missing `kid`, multi-key sets, and key rotation. |
| DPS-OAUTH-004 | [Token claims][p-oauth-claims] | MUST | The `sub` claim identifies the issuing party: it MUST equal `dataplaneId` for data-plane tokens and `controlplaneId` for control-plane tokens. | Incoming control-plane tokens and outgoing data-plane tokens. | Check that incoming `sub` resolves to the registered control plane and that issued tokens carry the data-plane ID. |
| DPS-OAUTH-005 | [Token claims][p-oauth-claims] | MUST | Receiving parties MUST reject expired tokens. | Incoming tokens. | Reject tokens whose `exp` is in the past; document clock-skew handling. |
| DPS-OAUTH-006 | [Token claims][p-oauth-claims] | MUST | The access token MUST be a JWT and MUST contain `iss`, `sub`, `aud` (identifier of the receiving plane), `iat`, and `exp`. | Incoming and issued tokens. | Reject tokens missing each required claim and tokens whose `aud` does not identify the receiving plane. |
| DPS-OAUTH-007 | [Token claims][p-oauth-claims] | SHOULD | Tokens SHOULD contain `jti`; receiving parties SHOULD use it to detect and reject replayed tokens. | Incoming and issued tokens. | Replay a token with the same `jti` and check rejection, or document why replay detection is omitted. |

## 8. Referenced DSP schema constraints

These are dependency constraints observed through the external DSP `2025/1` references, not additional prose invented
for signaling. The references resolve outside the pinned signaling tag. Resolve/version these dependencies before
using them as reproducible evidence; see Q-04. Full nested DSP policy/contract validation remains a separate task.

| ID | Source | Basis | Obligation or constraint | Applicability | Suggested check |
| --- | --- | --- | --- | --- | --- |
| DPS-EXT-001 | [DataAddress prose][s-address] | MUST | Support DataAddress serialization as defined by DSP, not just the non-normative signaling example. | Any message carrying an address. | Validate produced addresses against the referenced DSP definition; see Q-02. |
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
| Q-01 | DPS-SEQ-004, DPS-STM-011/013, DPS-CB-002/003/004 | The push note says the response signals `/prepared`, `/started`, and `/completed` only occur in asynchronous transitions, but only the initial prepare and start transitions may be asynchronous, and STARTED to COMPLETED is not one of them. Read literally, `/completed` would never be sent. Working reading, consistent with both sequence diagrams: `/prepared` and `/started` are callbacks only after a HTTP 202 response, while `/completed` is always a callback, because the data plane detects completion itself and there is no request to answer. Do not suppress completion reporting because prepare or start completed synchronously. |
| Q-02 | DPS-API-009, DPS-EXT-001/002/003/004 | The non-normative start example has an `http-pull` profile plus a forbidden start address. Populated address examples omit DSP `@type` values, and status/resume examples use `{}` addresses that fail the referenced DSP schema. Use normative rules and schema-valid fixtures, not these examples verbatim. |
| Q-03 | DPS-REG-002/003/007/008 | Registration prose makes authorization optional; both schemas require it. Prose requires authorization `type`; its schema does not. Prose requires one or more profiles/registration labels, but schemas lack `minItems`. Resolve these prose/schema differences explicitly rather than treating schema validation as a complete registration contract. |
| Q-04 | Section 4.2 schema notes, DPS-EXT-001 through DPS-EXT-007, DPS-REG-003/007 | Local schema references under `w3id.org/dspace-sig/v1.0` currently redirect to published `HEAD` resources, although inspected content matches the RC4 local dependencies. RC4 profile links use `HEAD`; the baseline pins profiles commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb` instead (section 7.4). DSP schema references are external; inspected DSP schemas use draft 2019-09 while signaling uses draft-07. Other reproducible resolution/validator work remains unresolved; do not silently update the baseline. |
| Q-05 | All incoming API/client integrations | This document does not prescribe specific 400/404/409 codes, a universal HTTP error-body schema, duplicate prepare behavior, responses to terminate or completed on an already terminal flow, replay/idempotency policy, unsupported-profile details, retry/backoff, callback delivery guarantees, or registration deletion effects on active flows. Define necessary local behavior separately, consistent with normative states and endpoint contracts, and check additional profile/TCK constraints before making conformance claims. |
| Q-06 | State, role, and profile applicability | All states/transitions MUST be supported, but endpoint roles differ and the text does not provide a full role/profile conformance matrix. Select the implementation's roles/profiles explicitly and review exclusions; do not infer that a narrow implementation is automatically fully conformant. |
| Q-07 | DPS-CB-005/006/007 | The signaling specification requires wire protocol specifications to define what constitutes abnormal termination, which determines when `errored` is sent. The pinned [HTTP profile][p-http] defines no abnormal termination. Implementations using it must define and document their own criteria for non-recoverable errors; do not present them as profile requirements. |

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
The `x-*` links are external schema identifiers, whose resolution must be controlled separately.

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
- [p-http]: https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/profiles/http.md
- [p-oauth]: https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/authorization-profiles.md#oauth-2-client-credentials-grant
- [p-oauth-claims]: https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/authorization-profiles.md#client-credentials-token-claims
- [x-address]: https://w3id.org/dspace/2025/1/transfer/data-address-schema.json
- [x-context]: https://w3id.org/dspace/2025/1/common/context-schema.json
- [x-contract]: https://w3id.org/dspace/2025/1/negotiation/contract-schema.json