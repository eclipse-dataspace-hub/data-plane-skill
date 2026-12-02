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
- **Security model.** The selected authorization profile for signaling, and how access to the data path is
  authorized.
- **Operational dependencies.** Persistence, key management, and other infrastructure the approach requires.
- **Coverage and evidence.** Which requirement-map obligations the SDK or component handles, which remain
  application-owned, and whether a TCK setup exists. Check the pinned source; do not infer support from names.

Do not treat an example's scope as the limit of an approach: an example may cover a subset of what its SDK or
component supports.

## Examples

### Java SDK

| Aspect | Value |
| --- | --- |
| Approach | SDK-based |
| Location | Local: [`java-sdk`](java-sdk/README.md); ledger: [`java-sdk/docs/requirements-ledger.md`](java-sdk/docs/requirements-ledger.md) |
| SDK | [dataplane-sdk-java](https://github.com/eclipse-dataplane-core/dataplane-sdk-java), `v1.2.1` |
| Toolchain | Java 21 or higher, Eclipse Temurin distribution, Gradle 9.5.1 or higher (wrapper included) |
| Stand-in backend | HTTP push and pull, both roles; follows the shared definition except HTTPS ([development-only deviation](java-sdk/README.md#deviations-from-the-stand-in-backend)) |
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
| Location | External: [siglet](https://github.com/eclipse-dataplane-core/siglet) |
| Component | [siglet](https://github.com/eclipse-dataplane-core/siglet), [TODO: pin a version compatible with the shared baseline] |
| Toolchain | [TODO]; published container images are available |
| Stand-in backend | Pull only. [TODO: assess how the stand-in pull source verifies Siglet-issued tokens] |
| Conformance | [TODO: the repository contains a `siglet-tck` crate; assess against the pinned TCK] |

Notes:

- Siglet is built on the Rust SDK. It acts as a token service: on the provider side it issues signed JWT access
  tokens that the data infrastructure verifies; on the consumer side it caches and renews tokens. It requires
  HashiCorp Vault for signing and PostgreSQL for persistence.
- [TODO]: Assess which signaling obligations Siglet handles, which remain with the data path (for example completion
  and error reporting), and which transfer types it supports.
