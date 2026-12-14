# Agent Development Guide

## Purpose

This repository provides an agent-friendly development package for implementing data planes that conform to the
Eclipse Dataplane Signaling specification.

It is not a control-plane implementation project. Control-plane functionality is provided by other projects, like
[Eclipse Dataspace Components (EDC)](https://github.com/eclipse-edc).

## Scope and responsibilities

### In scope

- Data-plane-side signaling behavior.
- Integration with a concrete data-transfer backend.
- Configuration and operational error reporting.
- Tests and conformance evidence.
- Development fixtures needed to exercise the data plane.

### Out of scope

- Production control-plane implementation.
- Unrelated EDC functionality.
- Unsupported protocol extensions.
- Changes to upstream specifications or TCK expectations to accommodate implementation defects.

A development simulator or fixture may stand in for a control plane, but must not be presented as a production
implementation.

## Authoritative sources

- Signaling specification: https://github.com/eclipse-dataplane-signaling/dataplane-signaling
- Signaling profiles: https://github.com/eclipse-dataplane-signaling/profiles
- Signaling Technology Compatibility Kit (TCK): https://github.com/eclipse-dataspacetck/dps-tck
- SDKs and components, see [examples/README.md](examples/README.md) for the pinned versions:
  - Java SDK: https://github.com/eclipse-dataplane-core/dataplane-sdk-java
  - Rust SDK: https://github.com/eclipse-dataplane-core/dataplane-sdk-rust
  - Siglet: https://github.com/eclipse-dataplane-core/siglet

Use the pinned sources below for implementation decisions. Treat examples and local guidance as explanatory, not as
replacements for normative requirements.

If local guidance conflicts with the pinned specification, report the conflict rather than silently choosing a
different behavior.

## Shared baseline

Every integration approach targets the same protocol baseline:

- Specification version or commit: `v1.0-RC4`
- User-approved profiles commit: `cec9098523cdb1e955d848aa299e6b0d26bb57bb`,
  [specifications](https://github.com/eclipse-dataplane-signaling/profiles/tree/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications).
- TCK version or commit: `v1.3.3`
- Supported development platforms: Linux, macOS

Authorization profiles are optional: the profiles document says implementations SHOULD use one of its profiles, not
that they must. The authorization profile is therefore chosen per implementation and recorded with its example in
[examples/README.md](examples/README.md). The Java SDK example uses `oauth2_client_credentials`, a commonly used
profile, which is also the profile mapped in the requirements map. Other implementations may use another profile or
a component-specific scheme; they do not need to satisfy `oauth2_client_credentials` in addition. The pinned TCK
contains no authorization-profile scenarios: it sends one configured `Authorization` header to the data plane.

The SDK or component version, implementation language, and toolchain are specific to each integration approach. The
versions in [examples/README.md](examples/README.md) and the example READMEs are the ones the examples were built and
tested with; they are guidance, not requirements for a new data plane. The versions a new data plane uses are chosen
by the person instructing the agent, and such instructions take precedence. Without them, use the example's versions
and do not choose different ones on your own. Any SDK or component version must be compatible with the shared
baseline. An SDK or component without an example here, such as the Rust SDK, has no tested version: ask which version
to use before implementing against it. Do not upgrade the versions pinned in the examples themselves without approval.

## Repository navigation

Current entry points:

- `AGENTS.md`: agent instructions.
- `README.md`: human-oriented introduction and repository overview.
- `docs/requirements-map.md`: implementation-independent specification obligations and source links.
- `docs/design-considerations.md`: the responsibilities every data plane covers, where they interact, and the
  design decisions to make and record, without prescribing an architecture.
- `examples/README.md`: the examples, the approach each demonstrates, and their pinned versions and status.
- `examples/java-sdk/README.md`: the Java SDK example's architecture, commands, configuration, TCK execution, and
  limitations.
- `examples/java-sdk/docs/requirements-ledger.md`: the Java SDK example's SDK support, implementation, and evidence
  tracking against the requirements map.
- `examples/siglet-file-sharing/README.md`: Siglet example referencing the external file sharing app; integration
  guide for a Siglet data path and a TCK run of the pinned Siglet image. Its ledger is
  `examples/siglet-file-sharing/docs/requirements-ledger.md`.
- `tck/README.md`: the shared Docker Compose setup for running the pinned TCK, and how to add it to an implementation.
- `tck/scenario-map.md`: the pinned TCK scenarios mapped to requirement IDs, known TCK issues, and requirements the
  TCK does not exercise.

## Role of the examples

The examples only demonstrate how an integration approach works. They are references to help you get started, not
finished implementations, templates to deliver, or a base to extend as is:

- Their data path is a synthetic backend or an existing application, not your transfer technology, and their
  setups use development settings, such as plain HTTP by default and a mock OAuth server for the TCK.
- They cover only a subset of roles, transfer types and options, and they are not conformant; their ledgers list the
  gaps.
- Their choices, such as the authorization profile, roles and design decisions, are not defaults for a new data
  plane. Only their versions serve as defaults, as described in [Shared baseline](#shared-baseline).

Build the data plane the task requires, derived from the task and the requirements map. Do not deliver an example, or
an example with only the data path replaced, as the result. Where you reuse parts of an example, they become part of
your implementation: check them against the requirements map, and close the gaps the example's ledger records instead
of inheriting them.

## Workflow for a new data plane

When tasked with implementing a data plane for a given transfer technology, proceed in these steps. Each step names
the section with the details.

1. **Understand the task.** Read the description of the transfer technology and identify the roles (provider,
   consumer), transfer types (push, pull), finite or non-finite data, the data source or sink, the authorization of
   signaling and of the data path, and the target runtime and deployment. Ask about anything that is missing or
   ambiguous before deciding on it.
2. **Read the requirements.** Read the [requirements map](docs/requirements-map.md), including its open questions,
   and the [design considerations](docs/design-considerations.md).
3. **Choose the integration approach** and confirm the versions to use; see
   [Choosing an integration approach](#choosing-an-integration-approach) and [Shared baseline](#shared-baseline).
4. **Study the approach's example:** its README, ledger, tests and TCK setup, listed in
   [examples/README.md](examples/README.md). Use it as a reference, not as the implementation; see
   [Role of the examples](#role-of-the-examples).
5. **Determine the coverage.** Check against the pinned SDK or component source which obligations it handles and
   which the application owns, and start the implementation's ledger; see
   [Implementation ledger structure](#implementation-ledger-structure).
6. **Make the design decisions** listed in the design considerations, such as roles and transfer types, state
   durability, exposure and TLS, and failure criteria.
7. **Implement** the signaling integration, the data path, configuration, registration and failure reporting,
   keeping signaling separate from the transfer technology; see [Implementation principles](#implementation-principles).
8. **Test** the application-owned behavior and the data path with local tests.
9. **Run the TCK** through the [shared setup](tck/README.md) and evaluate the result; see
   [Conformance and evidence](#conformance-and-evidence).
10. **Record the evidence:** the TCK result in the README, the statuses and the Conformance chapter in the ledger;
    see [Recording conformance results](#recording-conformance-results).
11. **Document the implementation** in its README: architecture, commands, configuration, deployment prerequisites
    and limitations.
12. **Hand off** as described in [Definition of done](#definition-of-done), reporting the conformance verdict and any
    blockers.

When a requirement is ambiguous, document the uncertainty and seek clarification instead of inventing protocol behavior.

### Documenting steps and decisions

Document every step taken and every decision made, so that a human can follow and review the process. Keep a
development log and update it as you go, not only at the end. Where the implementation and its documentation, including
the log, are placed may be given in your instructions; follow them. Without such instructions, place the log in
`docs/development-log.md` of the implementation. For each step, record:

- What was done and what it produced, with links to the files.
- Decisions, with the alternatives considered and the rationale, for example the integration approach, versions,
  supported roles and transfer types, and design decisions.
- Questions asked and the answers received, and assumptions made where no answer was available.
- Problems encountered, such as failing tests or TCK scenarios, and how they were resolved or why they remain open.

Link the log from the implementation's README. The README and the ledger describe the resulting state; the log
records how it was reached.

## Choosing an integration approach

Every approach must meet the obligations in the [requirements map](docs/requirements-map.md) against the shared
baseline; approaches differ in **which obligations the chosen SDK or component handles and which the application must
implement**.

| Approach | What you implement | What is provided | Examples |
| --- | --- | --- | --- |
| **SDK-based** | Lifecycle callbacks that drive the transfer technology, plus configuration, registration, and wiring. | Signaling endpoints, message handling, and data-flow state management, to the extent the pinned SDK supports them. | [Java SDK](examples/README.md#java-sdk) |
| **Pre-built signaling component** | Only the data path: the data infrastructure verifies tokens issued by the component and serves or retrieves data. | A deployable data plane that implements signaling and issues and manages access tokens for each flow. | [Siglet](examples/README.md#siglet) |
| **Without an SDK or component** | All responsibilities: signaling endpoints, data-flow state, outbound callbacks, registration, and the transfer itself. | No signaling functionality; the [requirements map](docs/requirements-map.md) defines what to implement. The shared [TCK setup](tck/README.md) can still be used. | None |

The SDK-based approach is not limited to Java: a [Rust SDK](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust)
is also available and can be used instead of the Java SDK, for example when the transfer technology or the runtime
favors Rust. This repository has no Rust example, no tested version and no ledger for it. Use the Java SDK example as
the reference for the integration's structure, but check which obligations the Rust SDK handles against its pinned
source, and ask which version to use before implementing against it.

Implementing the specification without an SDK or component is also possible, for example when no SDK fits the
language or runtime, or an existing application already provides the HTTP, state and authorization infrastructure. All
obligations are then application-owned, and the examples serve only as illustrations of the protocol flow. The
[design considerations](docs/design-considerations.md) list the responsibilities such an implementation must cover.

Before implementing, evaluate the approaches against the requirements of the transfer at hand and record the decision
and its rationale in the development log (see [Documenting steps and decisions](#documenting-steps-and-decisions)).
If the requirements are insufficient to decide, ask for clarification rather than guessing. Consider in particular:

- **Who moves the data.** Whether data is accessed through an existing, token-protected endpoint, or the data plane
  must actively send, retrieve, or transform data.
- **Transfer types and lifecycle.** Required roles (provider, consumer), push and/or pull, finite or non-finite data,
  asynchronous preparation/startup, completion reporting, suspension/resumption, and termination behavior.
- **Language and runtime.** Fit with the transfer technology's client libraries, team skills, and deployment platform.
- **Security model.** The authorization profile for signaling, and how access to the data path is authorized.
  Profiles are optional and chosen per implementation; an approach that uses a different profile or scheme than an
  example is not deficient for that reason.
- **Operational dependencies.** Persistence, key management, and other infrastructure the approach requires.
- **Coverage and evidence.** Which requirement-map obligations the SDK or component handles, which remain
  application-owned, and whether a TCK setup exists. Check the pinned source; do not infer support from names.

Do not treat an example's scope as the limit of an approach: an example may cover a subset of what its SDK or
component supports.


## Specification implementation guidance

Use a requirements map to navigate from the pinned specification to the obligations a data plane must meet, and a
per-implementation ledger to track SDK support, application code, and conformance evidence against those obligations.
The map is an implementation aid, not a replacement specification.

The requirements map is in [docs/requirements-map.md](docs/requirements-map.md). It contains only spec-derived
information and must not reference any specific implementation or example. Review its unresolved issues before
implementing affected behavior.

### Requirements map structure

Record one independently verifiable obligation per entry using the following fields:

| Field          | Content                                                                                           |
|----------------|---------------------------------------------------------------------------------------------------|
| Requirement ID | Stable local identifier, separate from upstream section numbering.                                |
| Source         | Specification version, section, and link to the pinned source.                                    |
| Obligation     | Concise description preserving normative terms such as MUST, SHOULD, and MAY.                     |
| Applicability  | Data-plane responsibility and any conditions; justify exclusions.                                 |

### Implementation ledger structure

Each implementation keeps its own ledger, keyed by requirement ID, with the following fields:

| Field          | Content                                                                                           |
|----------------|---------------------------------------------------------------------------------------------------|
| SDK support    | Handled, partial, application-owned, or unresolved, with references to the pinned SDK or component. |
| Implementation | Relevant classes or methods; mark missing implementation explicitly.                              |
| Evidence       | Applicable TCK scenario and/or local test, with result references when available.                 |
| Status         | Unresolved, not applicable, not implemented, implemented but unverified, partially verified, or verified against the pinned baseline. |

Status values:

- **Unresolved:** whether the implementation meets the obligation depends on an open question of the requirements
  map (a Q-item), for example a conflict between prose and schema. Name the question. Do not use this status for
  implementation gaps.
- **Not applicable:** the requirement's applicability condition does not hold for the implementation.
- **Not implemented:** the obligation is not implemented, or not in the default configuration, unless the
  configuration is a documented deployment prerequisite (see "Requirements the deployment can meet" below).
- **Implemented but unverified:** the obligation is fully implemented, but no passing TCK scenario or local test
  covers it.
- **Partially verified:** passing TCK scenarios or local tests cover part of the obligation. Name the rest: the
  parts that are not implemented, and the parts that no passing scenario or test covers.
- **Verified against the pinned baseline:** passing TCK scenarios and local tests together cover the obligation.

Local tests count as evidence as much as TCK scenarios. A failed TCK scenario does not prevent verification if its
recorded cause lies outside the requirement, namely a documented TCK/specification conflict, a role or transfer type
the implementation does not support, or a step that exercises another requirement, and other passing scenarios or
local tests cover the behavior the requirement describes. Name the scenario and the cause in the evidence.

List every requirement of the map in the ledger. Mark a requirement as not applicable only if its applicability
condition does not hold for the implementation, for example an optional profile it does not select, and state why.
Keep the ledger readable when rendered: list each requirement in a summary table with its ID, its basis as given in
the map (MUST, SHOULD, MAY, Contract, Schema), its status and a few words on the open gaps, linked to a detail section
headed by the requirement ID that holds the other fields as a list. Do not put long text in table cells.

The status records what is implemented and verified, not whether the implementation conforms. Use the basis to judge
what a status means:

- **MAY:** optional. An implementation that does not use the option marks the requirement as not applicable, stating
  that the option is not selected. This is not a gap.
- **SHOULD:** recommended. An implementation that does not follow it marks the requirement as not implemented and
  states the reason in the detail section. A deviation with a stated reason is not non-conformance; "accepted for now"
  is not a reason.
- **MUST, MUST NOT, Contract, Schema:** an unmet requirement that applies is a conformance gap.
- **Mixed basis**, for example "MUST / SHOULD": name in the open gaps which part a gap concerns.
- **Optional behavior within a requirement**, for example the PREPARING and STARTING states, which only asynchronous
  preparation and startup use (MAY): the parts that concern only an option the implementation does not use are not
  applicable and are not gaps. State this in the detail section.
- **Unsupported roles and transfer types:** a data plane may support only some roles (provider, consumer) and transfer
  types (push, pull), provided it advertises only those it supports (DPS-HTTP-001 for the HTTP profile). Requirements,
  or parts of them, that concern only a role or transfer type it does not support are not applicable and are not
  gaps. State the supported scope in the ledger.
- **Requirements the deployment can meet:** transport security of the endpoints a data plane serves and advertises,
  such as HTTPS for the signaling API (DPS-MSG-001) and for the data API (DPS-HTTP-003), may be provided by deployment
  and configuration, for example by TLS termination at an ingress or reverse proxy with the public `https://` URLs
  configured as the advertised and issued endpoints. This is a valid path; the implementation's README documents what
  the deployment must provide. If the implementation provides the behavior itself, for example through TLS
  configuration that the README documents as a deployment prerequisite, its status follows the evidence as usual. If
  not, the status remains not implemented, the detail section states that deployment and configuration can cover it,
  and the Conformance chapter lists it under "Missing" with the gap "Not implemented in the component, but may be
  covered by deployment/configuration". Behavior of the implementation's own logic, such as rejecting received
  `http://` addresses (DPS-HTTP-004), cannot be left to the deployment, although configuration may enable it.

The pinned specification does not cite RFC 2119; reading its uppercase terms with their RFC 2119 meaning is this
repository's interpretation.

End every ledger with a "Conformance" chapter after the requirement entries, so that a reader sees at a glance
whether the implementation conforms and what is missing. It summarizes the ledger and adds no findings of its own.
It considers the applicable MUST, MUST NOT, Contract and Schema requirements, for a mixed basis only that part, and
the SHOULD requirements not followed without a stated reason. It lists each of them in at most one of three lists,
the first that applies:

- **Missing:** not implemented, implemented only in part, or conflicting with the implementation; the SHOULD
  requirements not followed without a stated reason. Name the missing part.
- **Open specification questions:** the remaining gap depends on an open question of the requirements map. Name the
  question.
- **Not verified:** fully implemented, but no passing TCK scenario or local test covers the obligation or the part
  named.

The verdict, against the pinned baseline and the selected profiles, follows from the lists:

- **Not conformant:** the "Missing" list is not empty.
- **Conformance not verified:** nothing is missing, but open specification questions or unverified requirements
  remain.
- **Conformant:** all three lists are empty.

Do not list MAY requirements, SHOULD requirements that are followed or not followed for a stated reason, or
requirements that are not applicable or verified. Update the chapter whenever a status changes.

### Coverage and navigation

Organize entries by the following topics where applicable to the pinned specification:

- Data-plane endpoints, operations, and request/response payloads.
- Interaction sequences, lifecycle states, and permitted transitions.
- Error responses and behavior for invalid or unexpected requests.
- Transfer initiation, suspension, resumption, and termination where specified.
- Security and authorization obligations defined by the protocol.

Include data-plane obligations arising from outbound interactions, not only incoming API requests. Describe
control-plane behavior only as context needed to understand those obligations; do not turn it into implementation scope.

### Mapping rules

- Read the normative text and its referenced definitions before summarizing an obligation.
- Keep normative requirements, informative examples, and local recommendations clearly distinguishable.
- Confirm SDK or component support against its pinned source or documentation; do not infer support from names alone.
- Record partial SDK or component support explicitly, including the behavior the application must still supply.
- Map tests to the obligations they actually exercise. A named scenario or passing suite alone is not sufficient evidence.
- Mark TCK coverage gaps explicitly and identify additional local tests or other evidence needed.
- Record ambiguities and justified applicability decisions rather than silently omitting requirements.
- Update affected entries when implementation, evidence, or the approved baseline changes.

## Implementation principles

- Inspect the existing code and the pinned SDK or component before adding functionality.
- Prefer supported SDK or component functionality over duplicate protocol logic.
- Explicitly identify behavior that remains application-owned.
- Separate signaling integration from backend-specific transfer logic.
- Preserve protocol-defined lifecycle, payload, and error semantics.
- Do not infer normative requirements solely from examples or passing tests.
- Do not invent versions, commands, SDK capabilities, or protocol requirements. If an unresolved detail blocks
  implementation, identify the blocker and ask for clarification.
- Keep changes focused; preserve unrelated user changes.
- Report failures as described in "Failure reporting".
- Never commit credentials, tokens, or sensitive transfer data.
- Use local fixtures and synthetic data for development.

### Failure reporting

Exit codes, diagnostic labels and log formats depend on the deployment and may have to follow existing application
or organizational policies. Follow any such conventions given in your instructions. Without them, apply these
defaults:

- **Clear, concise messages:** state what failed and why, with the relevant identifier (configuration key, data flow
  ID, URL), for example `TLS requires dataplane.tls.keystore.password when dataplane.tls.keystore.path is set`.
- **Propagate, do not hide:** invalid configuration fails startup instead of falling back to a guessed default, and
  invalid requests are rejected with the protocol-defined error response instead of a success response. Scripts
  exit nonzero when a step they run fails.
- **Log what cannot be returned:** failures in background work, such as transfers or callbacks, have no caller to
  report to. Log them with the data flow ID and the cause. Where the protocol defines a way to report them, such as
  an errored callback or a terminated flow, use it as well.
- **No sensitive data:** never include credentials, tokens or transfer payloads in messages or logs.

## Changing an existing implementation

For a change to an existing data plane, such as an example or one built by following the workflow above:

1. Identify the affected requirements and the ledger entries.
2. Inspect the relevant code, tests and existing patterns, and the pinned SDK or component.
3. Implement the smallest complete change, and add or update tests for affected application-owned behavior.
4. Run the applicable build, tests and conformance scenarios.
5. Update the directly affected documentation, the ledger and its Conformance chapter, and the development log, if
   the implementation keeps one.

## Commands

Commands are specific to each integration approach and documented in its example. Run them from the example's
directory, not the repository root.

- Java SDK (`examples/java-sdk`): build `./gradlew build`; unit and integration tests `./gradlew test`; conformance
  `./tck/run-tck.sh` (requires Docker with Compose; runs the example, a mock OAuth server and the TCK in Docker
  Compose, and removes the environment). It runs the full pinned data-plane suite without exclusions, writes a
  per-scenario summary to `build/reports/tck/summary.txt`, and is not part of ordinary builds. Its last recorded run
  passed 8 of 28 scenarios; see `examples/java-sdk/README.md` for the documented gaps and cleanup.
- New implementations: run the TCK through the shared setup in `tck/` by adding an implementation-specific Compose
  file with the SUT and a `setup` service; see `tck/README.md`, which also describes running the TCK against a SUT
  outside Compose.
- Siglet (`examples/siglet-file-sharing`): no local build; build and deployment of the file sharing app are
  described in the pinned remote repositories linked from its README. Conformance `./tck/run-tck.sh` (requires Docker
  with Compose) runs the full pinned suite against the unmodified Siglet image with a dev-mode Vault and a mock OAuth
  server. Its last recorded run passed 9 of 28 scenarios; see `examples/siglet-file-sharing/README.md`.

Do not describe commands as available until they are implemented.

## Conformance and evidence

- Use the pinned TCK and document applicable scenarios.
- The shared TCK setup runs the full pinned data-plane suite by default, for every role, transfer type and profile.
  Scenarios for behavior the data plane does not support are expected to fail; such failures are not defects. When
  testing your implementation, you may exclude the TCK packages of transfer types it does not support with
  `TCK_TEST_PACKAGES`; see [tck/README.md](tck/README.md#full-suite-and-expected-failures).
- Never weaken assertions, exclude applicable scenarios, or modify expected outcomes merely to obtain a passing result.
- Distinguish implementation failures from environment or dependency failures.
- Record normative requirements not covered by the selected TCK and provide additional evidence where needed.
- Report conformance against the specific baseline and scenarios exercised. A TCK pass is not proof of every requirement
  or production readiness.
- Preserve useful results and logs without exposing sensitive information.
- The examples' tests cover the SDK or component integration, not their data path. Test the backend for the actual
  transfer technology as that technology and the project require; the examples do not prescribe how.

### Recording conformance results

- Use [`tck/scenario-map.md`](tck/scenario-map.md) to relate TCK scenarios to requirement IDs, to interpret failures
  and to find requirements the TCK does not exercise.
- Raw TCK output is written to the implementation's `build/reports/tck/`. It is regenerated by every run and is not
  committed.
- Record the reviewed result in the implementation's README under "Recorded TCK result": date, platform, pinned
  versions, TCK parameters that differ from the defaults with their reason (including excluded packages), the pass
  count, and every failed scenario with its cause.
- Classify each failure cause as one of: implementation defect, SDK or component limitation, unsupported optional
  feature, role or transfer type, TCK/specification conflict, or environment failure. Explain the cause; do not just
  repeat the TCK message.
- In the implementation ledger, cite TCK evidence by scenario ID and local tests by test class and method. Mark a
  requirement as verified only if every scenario and test mapped to it passed, or failed for a cause outside the
  requirement, and together they cover the obligation (see the status values under "Implementation ledger
  structure"). For requirements the TCK does not exercise, add
  local tests or record the missing evidence.
- After updating the ledger, update its "Conformance" chapter (see "Implementation ledger structure"). Report its
  verdict in the final handoff rather than claiming conformance from a TCK pass count.
- The results recorded for the examples show how a run was evaluated. They are not evidence for any other
  implementation: run the TCK and the tests against your own implementation and record your own result.

## Definition of done

A change is complete when:

- The requested behavior is implemented, not stubbed.
- Relevant normative requirements have been addressed.
- The build and applicable tests succeed.
- Applicable conformance scenarios succeed, or blockers are explicitly reported without claiming completion.
- Directly affected documentation remains accurate, and the development log records the steps and decisions.
- No unrelated changes or sensitive data are included.

In the final handoff, summarize the meaningful change and state any
remaining limitations or blockers.
