# Data Plane Skill

This repository provides the agent skill [`data-plane-development`](skills/data-plane-development/SKILL.md), which
enables coding agents (and the humans guiding them) to build data planes that conform to the [Eclipse Dataplane
Signaling specification](https://github.com/eclipse-dataplane-signaling/dataplane-signaling). Given a description of the
concrete transfer technology, an agent uses the skill to understand the requirements, implement the data plane, and test
it against the official Technology Compatibility Kit (TCK).

It is not a control-plane implementation project. Control-plane functionality is provided by other projects, like
[Eclipse Dataspace Components (EDC)](https://github.com/eclipse-edc).

> **Status:** work in progress.

## Repository layout

| Path | Purpose |
| --- | --- |
| [`AGENTS.md`](AGENTS.md) | Instructions for agents maintaining this repository and the skill. |
| [`skills/data-plane-development/SKILL.md`](skills/data-plane-development/SKILL.md) | The skill's instructions for building a data plane: scope, pinned baseline, authoritative sources, workflow, and definition of done. |
| [`skills/data-plane-development/references/`](skills/data-plane-development/references) | Requirements map, design considerations, and the rules for the implementation ledger, conformance evidence and failure reporting. |
| [`skills/data-plane-development/examples/`](skills/data-plane-development/examples/README.md) | Examples of the integration approaches (Java SDK, Siglet), each with a requirements ledger and a TCK setup. |
| [`skills/data-plane-development/tck/`](skills/data-plane-development/tck/README.md) | Shared Docker Compose setup for running the pinned TCK, and the TCK scenario map. |

## Pinned baseline

All integration approaches share this protocol baseline:

| Component | Version |
| --- | --- |
| [Signaling specification](https://github.com/eclipse-dataplane-signaling/dataplane-signaling) | `v1.0-RC4` |
| [Signaling profiles](https://github.com/eclipse-dataplane-signaling/profiles) | commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb`; authorization profiles are optional and chosen per implementation (see [`examples/README.md`](skills/data-plane-development/examples/README.md)) |
| [DPS TCK](https://github.com/eclipse-dataspacetck/dps-tck) | `v1.3.3` |
| Development platforms | Linux, macOS |

SDK/component versions and toolchains are pinned per integration approach in
[`examples/README.md`](skills/data-plane-development/examples/README.md). None of these are upgraded independently.

The pinned versions were the current ones when this repository was created, the latest releases where releases exist.
The open questions, known TCK issues, gaps and bugs recorded here refer to these versions; newer versions may have
answered or fixed some of them. Keep this in mind when using the skill with, or comparing it against, newer versions.

## Using the skill

Install the skill by copying the directory `skills/data-plane-development` into a skills location of your agent, keeping
the directory name. For GitHub Copilot, these are `.github/skills/`, `.claude/skills/` or `.agents/skills/` in a
project, or `~/.copilot/skills/` for all projects; see [Adding agent skills for GitHub Copilot
CLI](https://docs.github.com/copilot/how-tos/copilot-cli/customize-copilot/create-skills). Copy only the files tracked
in Git, not local build output such as `build/` or `.gradle/`, for example with:

```bash
git archive HEAD skills/data-plane-development | tar -x -C <target> --strip-components=1
```

Then give the agent a description of the transfer technology and ask it to build a data plane. It follows the
[workflow](skills/data-plane-development/SKILL.md#workflow-for-a-new-data-plane) of the skill and keeps a development
log of its steps and decisions, so that you can follow and review the process.

The examples are provided to illustrate the integration approaches and to help agents get started. They are not intended
as production-ready implementations, and they may not cover all requirements.

To get to know the material yourself:

1. Read [`SKILL.md`](skills/data-plane-development/SKILL.md) for scope, baseline and workflow.
2. Review the [requirements map](skills/data-plane-development/references/requirements-map.md) for what a conforming
   data plane must do.
3. Compare the [integration approaches](skills/data-plane-development/SKILL.md#choosing-an-integration-approach).
4. Explore the [examples](skills/data-plane-development/examples/README.md).
