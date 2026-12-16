# Maintaining this repository

This repository provides the agent skill
[`skills/data-plane-development`](skills/data-plane-development/SKILL.md) for building data planes that conform to the
Eclipse Dataplane Signaling specification. These instructions are for changes to the skill itself: its instructions,
references, examples and TCK setup. When asked to build or change a data plane, use the skill's
[`SKILL.md`](skills/data-plane-development/SKILL.md) instead.

## Layout

- `README.md`: human-oriented introduction, repository overview and how to install the skill.
- `skills/data-plane-development/SKILL.md`: the skill's frontmatter and main instructions.
- `skills/data-plane-development/references/`: the requirements map, design considerations, and the rules for the
  implementation ledger, conformance evidence and failure reporting, loaded on demand.
- `skills/data-plane-development/examples/`: the examples, each with its README and requirements ledger.
- `skills/data-plane-development/tck/`: the shared TCK setup and the TCK scenario map.

## Skill format

The skill follows the [Agent Skills specification](https://agentskills.io/specification):

- The frontmatter `name` matches the directory name. The `description`, at most 1024 characters, states what the
  skill does and when to use it; update it when the scope changes.
- Keep `SKILL.md` below 500 lines and about 5000 tokens. Put detailed material in `references/` and link it directly
  from `SKILL.md`; avoid chains of references.
- The skill is installed by copying its directory. Links and paths within the skill are relative and must not point
  outside the skill directory, for example to this file or the root `README.md`.
- `SKILL.md` and the references address the agent building a data plane. Rules for maintaining the skill belong in
  this file.

## Pinned baseline and versions

The baseline is defined in [Shared baseline](skills/data-plane-development/SKILL.md#shared-baseline). Upgrade the
specification, profiles or TCK only with approval, and then update the requirements map, the TCK scenario map,
`tck/evaluate-tck.sh` and the examples' ledgers together. Do not upgrade the SDK or component versions pinned in the
examples without approval.

## Requirements map

The [requirements map](skills/data-plane-development/references/requirements-map.md) contains only spec-derived
information and must not reference any specific implementation or example. It is an implementation aid, not a
replacement specification.

### Structure

Record one independently verifiable obligation per entry using the following fields:

| Field          | Content                                                                                           |
|----------------|---------------------------------------------------------------------------------------------------|
| Requirement ID | Stable local identifier, separate from upstream section numbering.                                |
| Source         | Specification version, section, and link to the pinned source.                                    |
| Obligation     | Concise description preserving normative terms such as MUST, SHOULD, and MAY.                     |
| Applicability  | Data-plane responsibility and any conditions; justify exclusions.                                 |

### Coverage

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
- Record ambiguities as open questions and justified applicability decisions rather than silently omitting
  requirements.
- Update affected entries when the approved baseline changes, and update the examples' ledgers when IDs, obligations
  or applicability change.

## Examples

The examples demonstrate the integration approaches, as described in
[Role of the examples](skills/data-plane-development/SKILL.md#role-of-the-examples). Change them as described in
[Changing an existing implementation](skills/data-plane-development/SKILL.md#changing-an-existing-implementation), and
keep each example's README, ledger and Conformance chapter consistent with the rules in
[implementation-ledger.md](skills/data-plane-development/references/implementation-ledger.md) and
[conformance-and-evidence.md](skills/data-plane-development/references/conformance-and-evidence.md). Update the recorded
TCK results and the pass counts in the skill's [Commands](skills/data-plane-development/SKILL.md#commands) after a new
run. Commands are documented in each example's README and run from its directory.

## Conventions

- Wrap Markdown prose at 120 characters; tables are exempt.
- Check that relative links and anchors resolve after moving or renaming files or headings.
- Never commit credentials, tokens, or sensitive transfer data.
