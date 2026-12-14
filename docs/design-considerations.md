# Design considerations for a data plane

This document describes what any data plane must provide according to the pinned specification, where those parts
interact, and which design decisions an implementation has to make and record. It prescribes no architecture,
component structure, technology or deployment: a data plane may be a new service or part of an existing application,
and the transfer technology, environment and project conventions decide how the responsibilities are realized.

Obligations are defined in the [requirements map](requirements-map.md); this document only groups them. General
rules for implementing them are in [AGENTS.md](../AGENTS.md#implementation-principles), and the integration approaches
and how to choose one in [AGENTS.md](../AGENTS.md#choosing-an-integration-approach).

## Responsibilities

Every data plane covers the following responsibilities. They describe *what* must exist, not separate components:
one module may cover several of them, and an SDK or component may provide some of them entirely.

| Responsibility | What it covers | Requirements |
| --- | --- | --- |
| Signaling endpoints | Receiving prepare, start, started, suspend, resume, terminate, completed and status requests from the control plane, authenticating them, and answering with the protocol-defined status codes and messages. | Sections 4 and 5 of the map; DPS-MSG-001, DPS-REG-004 |
| Data-flow state | One data flow per `dataFlowId`, its current state and the permitted transitions; rejecting requests that conflict with the stored flow. | Section 2; DPS-API-007, DPS-STM-008, DPS-CON-004 |
| Transfer execution | Starting, observing, suspending and stopping the actual transfer, or granting and revoking access to it, in the transfer technology. | Section 3; DPS-CON-001 to DPS-CON-004 |
| Outbound reporting | Sending callbacks to the control plane: `completed` and `errored`, and `prepared` and `started` if those transitions are asynchronous. | Section 6 |
| Data-path access | Authorizing access to the data endpoint, independently of signaling authorization, for example with tokens in the DataAddress. | Section 8 for the HTTP profile |
| Registration and configuration | The identity, signaling endpoint, supported profiles and credentials the data plane advertises, and the control planes it accepts. | Section 7 |

## Where responsibilities interact

Most defects appear where two responsibilities meet rather than inside one of them. Whatever the structure, check
these points:

- **State and transfer agree.** A state reported to the control plane reflects what the transfer actually did, not
  only that a request was handled (DPS-CON-004).
- **Termination reaches the transfer.** A terminate request stops the transfer or revokes access to it, not only
  the stored state (DPS-API-017). The same applies to suspension (DPS-SEQ-005).
- **Final states stay final.** After COMPLETED or TERMINATED, neither incoming requests nor late results of the
  transfer change the state, and no further result is reported (DPS-STM-008). This needs coordination between the
  state and the transfer, because a transfer can finish while a terminate request is handled.
- **Existing flows are not replaced.** A start for an existing `dataFlowId` is rejected (DPS-API-007); a repeated
  prepare needs a documented decision (Q-05).
- **Results are reported by the right side.** Which data plane reports completion depends on the role and the
  direction (DPS-SEQ-004, DPS-CB-004):

  | Direction | Provider data plane | Consumer data plane |
  | --- | --- | --- |
  | Push | Sends the data and reports `completed` | Receives the data; is notified through `/:id/completed` |
  | Pull | Serves the data; is notified through `/:id/completed` | Retrieves the data and reports `completed` |

- **Errors are classified.** Only non-recoverable errors are reported with `errored` (DPS-CB-005, DPS-CB-007); what
  counts as non-recoverable is the implementation's decision for the transfer technology (Q-07). Reporting an error
  does not itself change the state (DPS-CB-006).
- **The consumer is ready early.** For push, a consumer may receive data before its started notification
  (DPS-API-012).
- **Finite and non-finite data differ.** For data without a defined end, the transfer does not complete on its own
  (DPS-CON-002).

## Decisions to make and record

The specification leaves the following open. None has a default in this repository; decide each based on the
transfer at hand and the environment, ask where the instructions do not settle it, and record the decision and its
reason in the implementation's development log (see
[AGENTS.md](../AGENTS.md#documenting-steps-and-decisions)).

- **Embedding.** A standalone service, or part of an existing application or platform? Which existing parts, such as
  authentication, persistence, configuration, logging or tests, does the data plane reuse?
- **Integration approach.** SDK-based, a pre-built component, or an implementation without either, and which
  responsibilities that leaves to the application; see
  [Choosing an integration approach](../AGENTS.md#choosing-an-integration-approach).
- **Roles and directions.** Provider, consumer or both; push, pull or both; finite or non-finite data.
- **Synchronous or asynchronous transitions.** Whether prepare and start complete within the request or report later
  through callbacks (DPS-STM-011, DPS-STM-013). This depends on how long the transfer technology needs to provision
  or start.
- **State durability.** Whether data flows, and pending callbacks, must survive a restart, and what happens to
  running transfers when the data plane stops.
- **Concurrency and scaling.** Whether several instances serve the same flows and share state, and how concurrent
  requests and transfer results for one flow are ordered.
- **Exposure.** Whether the signaling endpoint and the data endpoint are exposed separately, to whom, and where TLS
  ends (DPS-MSG-001, DPS-HTTP-003). The data plane may terminate TLS itself, or leave it to the deployment, for
  example an ingress or reverse proxy, with the public `https://` URLs configured as the advertised and issued
  endpoints. Either is valid; record the choice and what the deployment must provide.
- **Authorization.** The scheme for signaling, which may be one of the optional profiles, and the mechanism for the
  data path.
- **Tenancy.** Whether one deployment serves one or several participants or control planes.
- **Local interpretations.** Behavior the specification leaves open, such as specific error codes and repeated
  messages (Q-05), and the open questions in [section 10](requirements-map.md#10-ambiguities-inconsistencies-and-unresolved-decisions)
  of the map that affect the implementation.

## How the examples realize the responsibilities

The examples show one answer each, for their stand-in or reference data path. They illustrate the responsibilities;
they are not recommended structures.

| Responsibility | [Java SDK example](../examples/java-sdk/README.md) | [Siglet example](../examples/siglet-file-sharing/README.md) |
| --- | --- | --- |
| Signaling endpoints | SDK controllers in a standalone Jetty server; application actions validate requests | Siglet |
| Data-flow state | SDK in-memory store; the application rejects conflicting requests | Siglet, with PostgreSQL in the JAD deployment |
| Transfer execution | Stand-in backend with one worker; terminate cancels pending jobs | None: the data path is the existing file sharing app |
| Outbound reporting | Application forwards backend results to the SDK's callbacks | None: Siglet sends no callbacks |
| Data-path access | Not implemented: unprotected stand-in endpoints | Siglet issues, renews and revokes tokens; the app verifies them |
| Registration and configuration | SDK registration with `oauth2_client_credentials` | Siglet configuration; no registration with a control plane |
| Decisions | Standalone, synchronous, in-memory, single instance | Component deployed alongside an existing application |

Each example's README and requirements ledger record its decisions and gaps in detail.
