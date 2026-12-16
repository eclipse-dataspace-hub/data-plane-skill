# Implementation ledger

Each implementation keeps its own ledger that tracks, for every requirement of the
[requirements map](requirements-map.md) and every obligation derived for a selected profile the map does not cover
(see [Selected profiles](#selected-profiles)), what the SDK or component provides, what the application implements,
the evidence, and the resulting status. The map is an implementation aid, not a replacement specification; review its
open questions before implementing affected behavior. The example ledgers linked in
[`../examples/README.md`](../examples/README.md) show the layout.

## Selected profiles

State at the start of the ledger the exact profiles the implementation selects, each with its pinned source: the
transfer profiles, such as `http-pull`; the optional profiles they reference that are used, such as Token Renewal;
and the authorization profile, or the component-specific scheme used instead. For each selected profile, record its
coverage as one of:

- **Mapped:** the requirements map covers the profile; at the baseline, these are `oauth2_client_credentials`
  (section 7.4) and the HTTP profile with Token Renewal and Access Token Claims (section 8). Track the map's entries.
- **Derived:** the map does not cover the profile, for example `oauth2_token_exchange`. Read the profile's
  authoritative source at the pinned version and derive its data-plane obligations following the map's structure and
  mapping rules: source, basis, obligation and applicability. Add them in a separate ledger section, with
  ledger-local IDs, for example `LOC-TX-001`, marked as derived by the implementation rather than taken from the map,
  and track them like map entries. Record ambiguities found as ledger-local open questions.
- **Unverified:** the derivation has not been done, or not completely. Say so; an empty or missing section is not
  evidence that a profile has no obligations.

A component-specific scheme that is not one of the defined profiles has no profile obligations to derive; describe the
scheme and state that no authorization profile is selected.

## Fields

Key the ledger by requirement ID, with the following fields:

| Field          | Content                                                                                           |
|----------------|---------------------------------------------------------------------------------------------------|
| SDK support    | Handled, partial, application-owned, or unresolved, with references to the pinned SDK or component. |
| Implementation | Relevant classes or methods; mark missing implementation explicitly.                              |
| Evidence       | Applicable TCK scenario and/or local test, with result references when available.                 |
| Status         | Unresolved, not applicable, not implemented, implemented but unverified, partially verified, or verified against the pinned baseline. |

## Status values

- **Unresolved:** whether the implementation meets the obligation, or whether the obligation applies to it, depends
  on an open question of the requirements map (a Q-item), for example a conflict between prose and schema, or on a
  ledger-local open question of a derived profile. Name the question. Do not use this status for implementation gaps.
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

## Layout

List every requirement of the map and every derived obligation in the ledger. Mark a requirement as not applicable only
if its applicability condition does not hold for the implementation, for example an optional profile it does not select,
and state why. Keep the ledger readable when rendered: list each requirement in a summary table with its ID, its basis
as given in the map (MUST, SHOULD, MAY, Contract, Schema), its status and a few words on the open gaps, linked to a
detail section headed by the requirement ID that holds the other fields as a list. Do not put long text in table cells.

## Recording rules

- Confirm SDK or component support against its pinned source or documentation; do not infer support from names alone.
- Record partial SDK or component support explicitly, including the behavior the application must still supply.
- Map tests to the obligations they actually exercise. A named scenario or passing suite alone is not sufficient evidence.
- Mark TCK coverage gaps explicitly and identify additional local tests or other evidence needed.
- Record ambiguities and justified applicability decisions rather than silently omitting requirements.
- Update affected entries when the implementation or the evidence changes.

## Basis and conformance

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
  types (push, pull); for the HTTP profile, it then advertises only the directions it supports (DPS-HTTP-001). That
  rule constrains what is advertised; it does not decide which obligations apply. Requirements, or parts of them,
  whose applicability in the map is limited to a role or transfer type the data plane does not support, such as
  "Consumer only" or "Provider push start", are not applicable and are not gaps; name the role or transfer type in the
  rationale. Requirements that apply to all implementations, such as the state machine (DPS-STM-001), are not narrowed
  by the supported scope. Where it is disputed whether such a requirement, or a part of it, applies to the supported
  scope, for example states that occur only in an unsupported role, mark it unresolved with Q-06 rather than not
  applicable. State the supported scope in the ledger.
- **Finite and non-finite data:** a data plane may support only finite or only non-finite data, as its transfer
  technology requires. Non-finite data, such as ongoing API access or an event stream, has no normal end: the flow
  lasts until it is terminated. For a data plane that supports only non-finite data, requirements, or parts of them,
  on detecting and reporting normal completion are not applicable, while receiving completion signaled by the control
  plane still applies. State the supported kind of data in the ledger.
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
skill's interpretation.

## Conformance chapter

End every ledger with a "Conformance" chapter after the requirement entries, so that a reader sees at a glance
whether the implementation conforms and what is missing. It summarizes the ledger and adds no findings of its own.
It considers the applicable MUST, MUST NOT, Contract and Schema requirements, including derived ones, for a mixed
basis only that part, and the SHOULD requirements not followed without a stated reason. It lists each of them in at
most one of three lists, the first that applies:

- **Missing:** not implemented, implemented only in part, or conflicting with the implementation; the SHOULD
  requirements not followed without a stated reason. Name the missing part.
- **Open specification questions:** the remaining gap, or whether the requirement applies, depends on an open
  question of the requirements map or of a derived profile. Name the question. This includes requirements marked
  unresolved with Q-06.
- **Not verified:** fully implemented, but no passing TCK scenario or local test covers the obligation or the part
  named. List here also each selected profile whose coverage is unverified (see
  [Selected profiles](#selected-profiles)).

The verdict, against the pinned baseline and the selected profiles, follows from the lists:

- **Not conformant:** the "Missing" list is not empty.
- **Conformance not verified:** nothing is missing, but open specification questions, unverified requirements or
  selected profiles with unverified coverage remain.
- **Conformant:** all three lists are empty, and the coverage of every selected profile is mapped or derived.

Do not list MAY requirements, SHOULD requirements that are followed or not followed for a stated reason, or
requirements that are not applicable or verified. Update the chapter whenever a status changes.
