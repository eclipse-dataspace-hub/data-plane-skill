# Data Plane Skill

This repository is a starting point for coding agents (and the humans guiding them) to build data planes that conform
to the [Eclipse Dataplane Signaling specification](https://github.com/eclipse-dataplane-signaling/dataplane-signaling).
An agent receives this repository together with a description of the concrete transfer technology, and uses the
material here to understand the requirements, implement the data plane, and test it against the official
Technology Compatibility Kit (TCK).

It is not a control-plane implementation; production control-plane functionality belongs to
[Eclipse Dataspace Components (EDC)](https://github.com/eclipse-edc).

> **Status:** work in progress.

## Repository layout

| Path | Purpose |
| --- | --- |
| [`AGENTS.md`](AGENTS.md) | Instructions for coding agents: scope, pinned baseline, authoritative sources, workflow, and definition of done. |
| [`docs/requirements-map.md`](docs/requirements-map.md) | Implementation-independent obligations derived from the pinned specification and selected profile, plus open questions. |
| [`docs/design-considerations.md`](docs/design-considerations.md) | Responsibilities of a data plane, where they interact, and the design decisions to record, independent of technology. |
| [`examples/README.md`](examples/README.md) | The examples (Java SDK, Siglet), the integration approach each demonstrates, and their versions and status. |
| [`examples/java-sdk`](examples/java-sdk/README.md) | Reference data plane built with the Java SDK, including unit/integration tests and a Docker Compose TCK setup. |
| [`examples/java-sdk/docs/requirements-ledger.md`](examples/java-sdk/docs/requirements-ledger.md) | How the Java example addresses the requirements map: SDK support, implementation, evidence, and status. |
| [`examples/siglet-file-sharing`](examples/siglet-file-sharing/README.md) | Example of a Siglet-based data path, referencing the external file sharing app and its JAD deployment, with a Docker Compose TCK run of the pinned Siglet image. |
| [`examples/siglet-file-sharing/docs/requirements-ledger.md`](examples/siglet-file-sharing/docs/requirements-ledger.md) | How the Siglet example addresses the requirements map: component support, implementation, evidence, and status. |
| [`tck/README.md`](tck/README.md) | Shared Docker Compose setup for running the pinned TCK against any implementation, and how to add it. |
| [`tck/scenario-map.md`](tck/scenario-map.md) | Pinned TCK scenarios mapped to requirement IDs, known TCK issues, and requirements the TCK does not exercise. |

## Pinned baseline

All integration approaches share this protocol baseline:

| Component | Version |
| --- | --- |
| [Signaling specification](https://github.com/eclipse-dataplane-signaling/dataplane-signaling) | `v1.0-RC4` |
| [Signaling profiles](https://github.com/eclipse-dataplane-signaling/profiles) | commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb`; authorization profiles are optional and chosen per implementation (see [`examples/README.md`](examples/README.md)) |
| [DPS TCK](https://github.com/eclipse-dataspacetck/dps-tck) | `v1.3.3` |
| Development platforms | Linux, macOS |

SDK/component versions and toolchains are pinned per integration approach in [`examples/README.md`](examples/README.md).
None of these are upgraded independently.

## Getting started

1. Read [`AGENTS.md`](AGENTS.md) for scope and working rules; agents use it as their primary instruction file.
2. Review [`docs/requirements-map.md`](docs/requirements-map.md) for what a conforming data plane must do.
3. Compare the integration approaches in [`AGENTS.md`](AGENTS.md#choosing-an-integration-approach) and the examples in
   [`examples/README.md`](examples/README.md).
4. Explore the [Java SDK example](examples/java-sdk/README.md). To build and run its tests (Java 21+):

   ```bash
   cd examples/java-sdk
   ./gradlew build
   ```

   Running the application and the TCK requires OAuth and network configuration; see the example's README.

The Java example is a synthetic development fixture, not a production data plane, and does not claim conformance.
