---
name: data-plane-development
description: >-
  Builds and tests data planes that conform to the Eclipse Dataplane Signaling specification (v1.0-RC4) for a given
  data-transfer technology, using the Java or Rust data plane SDK, the pre-built Siglet component, or no SDK.
  Provides a requirements map derived from the specification, design considerations, reference examples, rules for a
  requirements ledger with a conformance verdict, and a Docker Compose setup for the pinned Dataplane Signaling TCK
  (v1.3.3). Use when asked to implement, extend, or test a data plane, or when asked to assess the conformance of a data
  plane or a Dataplane Signaling endpoint that a dataspace control plane, such as Eclipse EDC, drives.
license: Apache-2.0
compatibility: Linux or macOS. TCK runs need Bash and Docker with Compose; examples need their own toolchains.
---

# Data plane development

## Purpose

This skill guides the implementation of data planes that conform to the Eclipse Dataplane Signaling specification
for a given transfer technology: understanding the requirements, choosing an integration approach, implementing,
testing against the pinned TCK, and recording the evidence.

It does not cover control-plane implementation. Control-plane functionality is provided by other projects, like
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
- SDKs and components, see [examples/README.md](examples/README.md) for the versions of the examples:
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
a component-specific scheme; they do not need to satisfy `oauth2_client_credentials` in addition. The requirements
map covers only the profiles it names; the obligations of any other selected profile, such as `oauth2_token_exchange`,
must be derived from its pinned source as described in
[Selected profiles](references/implementation-ledger.md#selected-profiles). The pinned TCK contains no
authorization-profile scenarios: it sends one configured `Authorization` header to the data plane.

The SDK or component version, implementation language, and toolchain are specific to each integration approach. The
versions in [examples/README.md](examples/README.md) and the example READMEs are the ones the examples were built and
tested with; they are guidance, not requirements for a new data plane. The versions a new data plane uses are chosen
by the person instructing the agent, and such instructions take precedence. Without them, use the example's versions
and do not choose different ones on your own. Any SDK or component version must be compatible with the shared
baseline. An SDK or component without an example here, such as the Rust SDK, has no tested version: ask which version
to use before implementing against it.

The pinned versions of the specification, profiles, TCK, SDKs and components were the current ones when this skill
was created, the latest releases where releases exist. Everything recorded here refers to these versions: the open
questions of the requirements map, the known TCK issues, and the gaps, limitations and bugs recorded for the examples.
Newer versions may have answered or fixed some of them, or introduced changes. Keep this in mind when the pinned
versions are no longer the latest: report newer versions to the person instructing you rather than switching to them,
and when a newer version is used, check whether a recorded question, issue or gap still applies before relying on it.

## Skill contents and working location

Paths are relative to this skill's directory:

- `SKILL.md`: these instructions.
- `references/requirements-map.md`: implementation-independent specification obligations and source links.
- `references/design-considerations.md`: the responsibilities every data plane covers, where they interact, and the
  design decisions to make and record, without prescribing an architecture.
- `references/implementation-ledger.md`: the structure, status values and Conformance chapter of an implementation's
  ledger.
- `references/conformance-and-evidence.md`: running the TCK, and recording its result and other evidence.
- `references/failure-reporting.md`: default rules for reporting failures.
- `examples/README.md`: the examples, the approach each demonstrates, and their versions and status.
- `examples/java-sdk/README.md`: the Java SDK example's architecture, commands, configuration, TCK execution, and
  limitations. Its ledger is `examples/java-sdk/docs/requirements-ledger.md`.
- `examples/siglet-file-sharing/README.md`: Siglet example referencing the external file sharing app; integration
  guide for a Siglet data path and a TCK run of the pinned Siglet image. Its ledger is
  `examples/siglet-file-sharing/docs/requirements-ledger.md`.
- `tck/README.md`: the shared Docker Compose setup for running the pinned TCK, and how to add it to an implementation.
- `tck/scenario-map.md`: the pinned TCK scenarios mapped to requirement IDs, known TCK issues, and requirements the
  TCK does not exercise.

Do not modify the files of this skill; running an example only writes its build output, such as `build/`. Build the
implementation where your instructions place it; without such instructions, in the current workspace, outside the
skill directory. Copy what you reuse, such as the shared TCK files
(see [Commands](#commands)), into the implementation, so that it does not depend on where the skill is installed.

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

When tasked with implementing a data plane for a given transfer technology, proceed in these steps. For a change to
an existing data plane, follow [Changing an existing implementation](#changing-an-existing-implementation) instead;
for an assessment only, [Assessing an existing data plane](#assessing-an-existing-data-plane).
Each step names the section with the details. Read the references as the steps need them, not all up front.

1. **Understand the task.** Read the description of the transfer technology and identify the roles (provider,
   consumer), transfer types (push, pull), finite or non-finite data, the data source or sink, the authorization of
   signaling and of the data path, registration, and the target runtime and deployment. Ask about anything that is
   missing or ambiguous before deciding on it.
2. **Choose the integration approach** and confirm the versions to use; see
   [Choosing an integration approach](#choosing-an-integration-approach) and [Shared baseline](#shared-baseline).
3. **Identify the selected profiles:** the exact transfer profiles, the optional profiles they reference that are
   used, and the authorization profile or the scheme used instead, each with its pinned source. For every profile
   the requirements map does not cover, derive its obligations from that source and add them to the ledger; until
   this is done, record the profile's coverage as unverified; see
   [Selected profiles](references/implementation-ledger.md#selected-profiles).
4. **Read the relevant requirements.** In the [requirements map](references/requirements-map.md), read its
   introduction and sections 1 to 6 and 9, which concern every data plane, focusing on the entries for the selected
   roles and transfer types; section 7 for the registration used, with 7.4 only for `oauth2_client_credentials`; the
   parts of section 8 for the selected HTTP profiles; and the open questions in section 10 that these entries name.
   Read the [design considerations](references/design-considerations.md).
5. **Study the relevant example**, if there is one, listed in [examples/README.md](examples/README.md): for the Java
   SDK or Siglet, its example; for the Rust SDK, the Java SDK example for the structure of the integration only; for an
   implementation without an SDK or component, none. Start with its README and consult its ledger, tests and TCK
   setup for the requirements at hand. Use it as a reference, not as the implementation; see
   [Role of the examples](#role-of-the-examples).
6. **Determine the coverage** and start the implementation's ledger; see
   [implementation ledger](references/implementation-ledger.md). Check against the pinned SDK or component source
   which obligations it handles and which the application owns. The ledger lists every requirement of the map, so go
   through all its entries here, including those not read in step 4, and mark each one not applicable only with a
   rationale.
7. **Make the design decisions** listed in the design considerations, such as roles and transfer types, state
   durability, exposure and TLS, and failure criteria.
8. **Implement** the signaling integration, the data path, configuration, registration and failure reporting,
   keeping signaling separate from the transfer technology; see [Implementation principles](#implementation-principles).
9. **Test** the application-owned behavior and the data path with local tests.
10. **Run the TCK** through the [shared setup](tck/README.md) and evaluate the result; see
    [Conformance and evidence](references/conformance-and-evidence.md).
11. **Record the evidence:** the TCK result in the README, the statuses and the Conformance chapter in the ledger;
    see [Recording conformance results](references/conformance-and-evidence.md#recording-conformance-results).
12. **Document the implementation** in its README: architecture, commands, configuration, deployment prerequisites
    and limitations.
13. **Hand off** as described in [Definition of done](#definition-of-done), reporting the conformance verdict and any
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

Every approach must meet the obligations in the [requirements map](references/requirements-map.md) against the shared
baseline; approaches differ in **which obligations the chosen SDK or component handles and which the application must
implement**.

| Approach | What you implement | What is provided | Examples |
| --- | --- | --- | --- |
| **SDK-based** | Lifecycle callbacks that drive the transfer technology, plus configuration, registration, and wiring. | Signaling endpoints, message handling, and data-flow state management, to the extent the pinned SDK supports them. | [Java SDK](examples/README.md#java-sdk) |
| **Pre-built signaling component** | Only the data path: the data infrastructure verifies tokens issued by the component and serves or retrieves data. | A deployable data plane that implements signaling and issues and manages access tokens for each flow. | [Siglet](examples/README.md#siglet) |
| **Without an SDK or component** | All responsibilities: signaling endpoints, data-flow state, outbound callbacks, registration, and the transfer itself. | No signaling functionality; the [requirements map](references/requirements-map.md) defines what to implement. The shared [TCK setup](tck/README.md) can still be used. | None |

The SDK-based approach is not limited to Java: a [Rust SDK](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust)
is also available and can be used instead of the Java SDK, for example when the transfer technology or the runtime
favors Rust. This skill has no Rust example, no tested version and no ledger for it. Use the Java SDK example as
the reference for the integration's structure, but check which obligations the Rust SDK handles against its pinned
source, and ask which version to use before implementing against it.

Implementing the specification without an SDK or component is also possible, for example when no SDK fits the
language or runtime, or an existing application already provides the HTTP, state and authorization infrastructure. All
obligations are then application-owned, and the examples serve only as illustrations of the protocol flow. The
[design considerations](references/design-considerations.md) list the responsibilities such an implementation must
cover.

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

## Requirements, ledger and evidence

The [requirements map](references/requirements-map.md) lists the obligations a data plane must meet against the
shared baseline. It contains only spec-derived information; review its open questions before implementing affected
behavior. Each implementation tracks SDK support, application code, evidence and status against the map in its own
ledger, ending with a Conformance chapter that gives the verdict; see
[implementation-ledger.md](references/implementation-ledger.md). Run the TCK and record its result and other evidence
as described in [conformance-and-evidence.md](references/conformance-and-evidence.md).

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
- Report failures as described in [Failure reporting](references/failure-reporting.md).
- Never commit credentials, tokens, or sensitive transfer data.
- Use local fixtures and synthetic data for development.

## Changing an existing implementation

For a change to an existing data plane, such as one built by following the workflow above:

1. Identify the affected requirements and the ledger entries.
2. Inspect the relevant code, tests and existing patterns, and the pinned SDK or component.
3. Implement the smallest complete change, and add or update tests for affected application-owned behavior.
4. Run the applicable build, tests and conformance scenarios.
5. Update the directly affected documentation, the ledger and its Conformance chapter, and the development log, if
   the implementation keeps one.

## Assessing an existing data plane

When asked only to assess the conformance of an existing data plane or Dataplane Signaling endpoint, work read-only:
do not modify the target, and do not create a ledger, log or other documentation in its project unless asked.

1. **Establish the baseline and scope.** Confirm the specification, profiles and TCK versions to assess against,
   normally the [shared baseline](#shared-baseline), and identify the roles, transfer types, kind of data,
   registration and [selected profiles](references/implementation-ledger.md#selected-profiles) the target supports
   or claims. Ask if the scope is unclear.
2. **Read the relevant requirements** as in step 4 of the [workflow](#workflow-for-a-new-data-plane).
3. **Inspect the implementation and the available evidence:** its code, configuration, the pinned SDK or component it
   uses, its tests, an existing ledger and recorded TCK results. Run the build, tests or the
   [TCK](tck/README.md), for example against a running endpoint as described in its section on a SUT outside Compose,
   only if asked or agreed, and only from outside the target's project.
4. **Classify each applicable requirement** following
   [implementation-ledger.md](references/implementation-ledger.md): separate known gaps, where the implementation
   is missing or contradicts the obligation, from missing evidence, where it may be met but nothing verifies it, and
   from open specification questions. Do not count missing evidence as a gap, or a passing TCK count as conformance.
5. **Report a scoped verdict** in the handoff: the baseline and scope assessed, the verdict as defined in the
   [Conformance chapter](references/implementation-ledger.md#conformance-chapter) rules, the gaps, the missing
   evidence, the open questions, and what was not assessed, such as unmapped profiles or code that was not available.

## Commands

Commands are specific to each integration approach and documented in its example. Run them from the example's
directory.

- Java SDK (`examples/java-sdk`): build `./gradlew build`; unit and integration tests `./gradlew test`; conformance
  `./tck/run-tck.sh` (requires Docker with Compose; runs the example, a mock OAuth server and the TCK in Docker
  Compose, and removes the environment). It runs the full pinned data-plane suite without exclusions, writes a
  per-scenario summary to `build/reports/tck/summary.txt`, and is not part of ordinary builds. Its last recorded run
  passed 8 of 28 scenarios; see `examples/java-sdk/README.md` for the documented gaps and cleanup.
- New implementations: copy `tck/compose.yaml`, `tck/run-tck.sh` and `tck/evaluate-tck.sh` unchanged into the
  implementation and add an implementation-specific Compose file with the SUT and a `setup` service; see
  [`tck/README.md`](tck/README.md), which also describes running the TCK against a SUT outside Compose.
- Siglet (`examples/siglet-file-sharing`): no local build; build and deployment of the file sharing app are
  described in the pinned remote repositories linked from its README. Conformance `./tck/run-tck.sh` (requires Docker
  with Compose) runs the full pinned suite against the unmodified Siglet image with a dev-mode Vault and a mock OAuth
  server. Its last recorded run passed 9 of 28 scenarios; see `examples/siglet-file-sharing/README.md`.

Do not describe commands as available until they are implemented.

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
