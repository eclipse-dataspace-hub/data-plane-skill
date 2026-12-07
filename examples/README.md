# Examples and integration approaches

This index helps choose how to build a data plane for a given transfer technology. Every approach must meet the
obligations in the [requirements map](../docs/requirements-map.md) against the
[shared baseline](../AGENTS.md#shared-baseline); approaches differ in **which obligations the chosen SDK or component
handles and which the application must implement**.

In all examples the data transfer itself is the shared [stand-in HTTP backend](../docs/stand-in-backend.md), which
follows the HTTP Transfer Profile with fixed endpoint paths and a standardized response body. The stand-in only
exercises the integration; replace it with the actual transfer technology. What each example demonstrates is the
integration around it. Each example documents the directions it implements and any deviations from the stand-in.

## Integration approaches

| Approach | What you implement | What is provided | Examples |
| --- | --- | --- | --- |
| **SDK-based** | Lifecycle callbacks that drive the transfer technology, plus configuration, registration, and wiring. | Signaling endpoints, message handling, and data-flow state management, to the extent the pinned SDK supports them. | [Java SDK](#java-sdk), [Rust SDK](#rust-sdk) |
| **Pre-built signaling component** | Only the data path: the data infrastructure verifies tokens issued by the component and serves or retrieves data. | A deployable data plane that implements signaling and issues and manages access tokens for each flow. | [Siglet](#siglet) |

## Choosing an approach

Evaluate the options against the requirements of the transfer at hand and record the decision and its rationale in
the implementation's documentation. If the requirements are insufficient to decide, ask for clarification rather than
guessing. Consider in particular:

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

## Examples

Versions listed below are the ones each example was built and tested with. They are guidance for a new data plane;
the person instructing the agent decides which versions it uses (see the [shared baseline](../AGENTS.md#shared-baseline)).

### Java SDK

| Aspect | Value |
| --- | --- |
| Approach | SDK-based |
| Location | Local: [`java-sdk`](java-sdk/README.md); ledger: [`java-sdk/docs/requirements-ledger.md`](java-sdk/docs/requirements-ledger.md) |
| SDK | [dataplane-sdk-java](https://github.com/eclipse-dataplane-core/dataplane-sdk-java), `v1.2.1` |
| Toolchain | Java 21 or higher (tested with Eclipse Temurin 25), Gradle wrapper 9.5.1; see [versions](java-sdk/README.md#2-versions-and-prerequisites) |
| Signaling authorization | [`oauth2_client_credentials`](https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/authorization-profiles.md#oauth-2-client-credentials-grant) profile, chosen as a commonly used profile; mapped in the [requirements map](../docs/requirements-map.md#73-authorization-profile-oauth-2-client-credentials) |
| Stand-in backend | HTTP push and pull, both roles; follows the shared definition; HTTPS is optional and off by default ([development-only deviation](java-sdk/README.md#deviations-from-the-stand-in-backend)) |
| Conformance | `./tck/run-tck.sh` with the [shared TCK setup](../tck/README.md); 8 of 28 scenarios pass ([gaps](java-sdk/README.md#recorded-tck-result)) |

Notes:

- The example uses synchronous preparation/startup only, SDK default in-memory stores, and does not implement
  suspension/resumption backend behavior. See its README for all limitations.
- The user accepts SDK `v1.2.1`'s incomplete OAuth JWT claim enforcement for now. Do not treat that acceptance as
  profile conformance, or add a separate claim-validation framework.

### Rust SDK

| Aspect | Value |
| --- | --- |
| Approach | SDK-based |
| Location | External: [dataplane-sdk-rust](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust), `examples/` directory |
| SDK | [dataplane-sdk-rust](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust), [TODO: pin a version compatible with the shared baseline] |
| Toolchain | [TODO] |
| Signaling authorization | [TODO] |
| Stand-in backend | Expected: HTTP push and pull. [TODO: assess the pinned example against the shared stand-in] |
| Conformance | [TODO: the repository contains an `sdk-tck-tests` crate; assess against the pinned TCK] |

Notes:

- The repository also provides a PostgreSQL persistence crate (`sdk-postgres`) and an Axum integration crate
  (`sdk-axum`). Assess their role at the pinned version before relying on them.
- [TODO]: Assess the example's roles, transfer types, and gaps against the requirements map, and decide whether to
  reference it directly or add a local example.

### Siglet

| Aspect | Value |
| --- | --- |
| Approach | Pre-built signaling component; implement the data path only |
| Location | Local documentation: [`siglet-file-sharing`](siglet-file-sharing/README.md); ledger: [`siglet-file-sharing/docs/requirements-ledger.md`](siglet-file-sharing/docs/requirements-ledger.md). Code is external: [file-sharing-app](https://github.com/eclipse-dataspace-hub/file-sharing-app) at commit `ba11496c99b84f1afa7e8e38b6fa8a833621c551`, deployed with [JAD (fork)](https://github.com/FraunhoferISST/dataspace-hub-jad/tree/feat/file-sharing-integration) at commit `6b52f184ea0d685d831a84efd29f600567b6226c` |
| Component | [siglet](https://github.com/eclipse-dataplane-core/siglet), `v0.1.7` (Rust SDK `0.1.3`), image `ghcr.io/eclipse-dataplane-core/siglet:0.1.7` |
| Toolchain | Siglet: published container images; file sharing app: Java 25, Spring Boot 4.1.1; deployment: Kubernetes (JAD) |
| Signaling authorization | Siglet's own JWT scheme, close to the receiver side of the `oauth2_token_exchange` profile; not `oauth2_client_credentials` ([details](siglet-file-sharing/README.md#signaling-authorization)) |
| Stand-in backend | Not used: the file sharing app serves stored files from its own endpoint ([deviations](siglet-file-sharing/README.md#deviations-from-the-stand-in-backend)). Pull only, provider data path only |
| Conformance | Local [TCK run](siglet-file-sharing/README.md#conformance-execution-and-evidence) of the unmodified Siglet image (`./tck/run-tck.sh`, shared [`tck`](../tck/README.md) setup): 9/28 passed, including all HTTP-profile pull scenarios. Covers Siglet only, not the file sharing app |

Notes:

- Siglet is built on the Rust SDK. It acts as a token service: on the provider side it issues signed JWT access
  tokens that the data infrastructure verifies; on the consumer side it caches and renews tokens. It requires
  HashiCorp Vault for signing and PostgreSQL for persistence.
- The data path only verifies Siglet-issued tokens and serves the data their claims select. Siglet sends no
  completion or error callbacks, so the data path cannot report transfer progress. See the example's
  [limitations](siglet-file-sharing/README.md#limitations-and-observations).
- The example contains no application code; only the TCK environment for the pinned Siglet image runs locally.
