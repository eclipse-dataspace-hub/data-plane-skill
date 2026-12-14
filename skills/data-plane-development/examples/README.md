# Examples

This index lists the example data planes, the integration approach each one demonstrates, the versions it was built
and tested with, and its status. The integration approaches and how to choose one are described in
[SKILL.md](../SKILL.md#choosing-an-integration-approach). Every example must meet the obligations in the
[requirements map](../references/requirements-map.md) against the [shared baseline](../SKILL.md#shared-baseline).

Each example demonstrates the integration around a data path, not the data path itself: the SDK-based example
uses a synthetic stand-in backend, and the Siglet example references an existing application. Replace the data path
with the actual transfer technology. Each example documents the directions and roles it implements.

The examples only demonstrate the integration approaches and help agents get started. They are not finished
implementations and not conformant; do not deliver or extend one as is. See
[Role of the examples](../SKILL.md#role-of-the-examples).

## Examples

Versions listed below are the ones each example was built and tested with. They are guidance for a new data plane; the
person instructing the agent decides which versions it uses (see the [shared baseline](../SKILL.md#shared-baseline)).

### Java SDK

| Aspect | Value |
| --- | --- |
| Approach | SDK-based |
| Location | Local: [`java-sdk`](java-sdk/README.md); ledger: [`java-sdk/docs/requirements-ledger.md`](java-sdk/docs/requirements-ledger.md) |
| SDK | [dataplane-sdk-java](https://github.com/eclipse-dataplane-core/dataplane-sdk-java), `v1.3.0` |
| Toolchain | Java 21 or higher (tested with Eclipse Temurin 25), Gradle wrapper 9.9.2; see [versions](java-sdk/README.md#2-versions-and-prerequisites) |
| Signaling authorization | [`oauth2_client_credentials`](https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/authorization-profiles.md#oauth-2-client-credentials-grant) profile, chosen as a commonly used profile; mapped in the [requirements map](../references/requirements-map.md#74-authorization-profile-oauth-2-client-credentials) |
| Data path | [Stand-in HTTP backend](java-sdk/README.md#stand-in-backend): HTTP push and pull, both roles; HTTPS is optional and off by default (development-only deviation) |
| Conformance | `./tck/run-tck.sh` with the [shared TCK setup](../tck/README.md); 8 of 28 scenarios pass ([gaps](java-sdk/README.md#recorded-tck-result)); not conformant ([missing requirements](java-sdk/docs/requirements-ledger.md#conformance)) |

Notes:

- The example uses synchronous preparation/startup only, SDK default in-memory stores, and does not implement
  suspension/resumption backend behavior. See its README for all limitations.
- The SDK `v1.3.0` performs incomplete OAuth JWT claim enforcement, which the example inherits (`iat` and `exp` not
  required, `jti` replay detection, a SHOULD, not implemented). Do not treat this as profile conformance, and e.g.
  add a separate claim-validation framework for your implementation.

### Siglet

| Aspect | Value |
| --- | --- |
| Approach | Pre-built signaling component; implement the data path only |
| Location | Local documentation: [`siglet-file-sharing`](siglet-file-sharing/README.md); ledger: [`siglet-file-sharing/docs/requirements-ledger.md`](siglet-file-sharing/docs/requirements-ledger.md). Code is external: [file-sharing-app](https://github.com/eclipse-dataspace-hub/file-sharing-app) at commit `ba11496c99b84f1afa7e8e38b6fa8a833621c551`, deployed with [JAD (fork)](https://github.com/FraunhoferISST/dataspace-hub-jad/tree/feat/file-sharing-integration) at commit `6b52f184ea0d685d831a84efd29f600567b6226c` |
| Component | [siglet](https://github.com/eclipse-dataplane-core/siglet), `v0.1.7` (Rust SDK `0.1.3`), image `ghcr.io/eclipse-dataplane-core/siglet:0.1.7` |
| Toolchain | Siglet: published container images; file sharing app: Java 25, Spring Boot 4.1.1; deployment: Kubernetes (JAD) |
| Signaling authorization | Siglet's own JWT scheme, close to the receiver side of the `oauth2_token_exchange` profile; not `oauth2_client_credentials` ([details](siglet-file-sharing/README.md#signaling-authorization)) |
| Data path | The file sharing app serves stored files from its own endpoint ([scope](siglet-file-sharing/README.md#data-path-scope)). Pull only, provider data path only |
| Conformance | Local [TCK run](siglet-file-sharing/README.md#conformance-execution-and-evidence) of the unmodified Siglet image (`./tck/run-tck.sh`, shared [`tck`](../tck/README.md) setup): 9/28 passed, including all HTTP-profile pull scenarios. Covers Siglet only, not the file sharing app. Not conformant ([missing requirements](siglet-file-sharing/docs/requirements-ledger.md#conformance)) |

Notes:

- Siglet is built on the Rust SDK. It acts as a token service: on the provider side it issues signed JWT access
  tokens that the data infrastructure verifies; on the consumer side it caches and renews tokens. It requires
  HashiCorp Vault for signing and PostgreSQL for persistence.
- The data path only verifies Siglet-issued tokens and serves the data their claims select. Siglet sends no
  completion or error callbacks, so the data path cannot report transfer progress. See the example's
  [limitations](siglet-file-sharing/README.md#limitations-and-observations).
- The example contains no application code; only the TCK environment for the pinned Siglet image runs locally.
