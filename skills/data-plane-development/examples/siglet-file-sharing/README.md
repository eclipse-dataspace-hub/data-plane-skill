# Siglet example: file sharing app (external)

This example shows the **pre-built signaling component** approach (see the
[integration approaches](../../SKILL.md#choosing-an-integration-approach)).
[Siglet](https://github.com/eclipse-dataplane-core/siglet) implements Data Plane Signaling and issues access tokens.
The application implements only the data path: an HTTP endpoint that verifies Siglet-issued tokens and serves data.
The reference application is the [file sharing app](https://github.com/eclipse-dataspace-hub/file-sharing-app), deployed
together with Siglet in [JAD](https://github.com/FraunhoferISST/dataspace-hub-jad/tree/feat/file-sharing-integration).

**This directory contains no application code.** The code is maintained in the remote repositories below and is not
copied here. The only local artifact is a [TCK environment](#conformance-execution-and-evidence) that runs the pinned,
unmodified Siglet image; the file sharing app cannot be built or run from here. Read the linked sources at the pinned
commits; do not assume behavior of later versions.

| Source | Pinned version | Role |
| --- | --- | --- |
| [Siglet](https://github.com/eclipse-dataplane-core/siglet/tree/v0.1.7) | `v0.1.7` (Rust SDK `dataplane-sdk` `0.1.3`) | Signaling endpoints, token issuance, consumer-side token cache and renewal. |
| [file-sharing-app](https://github.com/eclipse-dataspace-hub/file-sharing-app/tree/ba11496c99b84f1afa7e8e38b6fa8a833621c551) | Commit `ba11496c99b84f1afa7e8e38b6fa8a833621c551` (no tags exist) | Provider data path: serves a file to the holder of a valid Siglet token. Java 25, Spring Boot 4.1.1. |
| [JAD fork](https://github.com/FraunhoferISST/dataspace-hub-jad/tree/6b52f184ea0d685d831a84efd29f600567b6226c), branch `feat/file-sharing-integration` | Commit `6b52f184ea0d685d831a84efd29f600567b6226c` | Kubernetes deployment; configures Siglet's transfer type for the app. To be replaced by the upstream [JAD](https://github.com/eclipse-dataspace-hub/jad) once contributed. |

At the pinned commit, the JAD fork differs from upstream JAD only in Siglet's transfer-type configuration in
[`platform-override-values.yaml`](https://github.com/FraunhoferISST/dataspace-hub-jad/blob/6b52f184ea0d685d831a84efd29f600567b6226c/platform-override-values.yaml#L46-L65).
JAD deploys Siglet through the [Core Platform Distribution](https://github.com/eclipse-cfm/core-platform-distribution)
Helm chart, whose release determines the deployed components and versions. Upstream JAD's `main` branch (checked at
commit `026a40802b49fe4ca66f35af9447a7d7a477ffdb`, 2026-12-04) installs release `0.0.45`
([e2e workflow](https://github.com/eclipse-dataspace-hub/jad/blob/026a40802b49fe4ca66f35af9447a7d7a477ffdb/.github/workflows/e2e-tests.yaml#L85-L94)).
That release deploys Siglet image `ghcr.io/eclipse-dataplane-core/siglet:0.1.7`
([`values.yaml`](https://github.com/eclipse-cfm/core-platform-distribution/blob/v0.0.45/values.yaml#L1006-L1008)),
which matches the `v0.1.7` pin. Its default `transferTypes` points at a placeholder endpoint with no claim mappings;
the JAD fork's override replaces it. The fork itself is based on an older JAD that used release `0.0.31`, and will
be updated to JAD `main`.

## When to choose this approach

Choose Siglet when access to an HTTP endpoint protected by a bearer token is enough for the transfer: the consumer
pulls the data actively, and the data plane does not need to move, transform, or track data itself. In return, the
data path needs no signaling code. Choose an SDK-based approach (see the [Java SDK example](../java-sdk/README.md))
when the data plane must push data, run its own transfer logic, or report transfer progress such as completion.
Evaluate against the criteria in [SKILL.md](../../SKILL.md#choosing-an-integration-approach) and record the decision.

## Architecture

```
Provider                                            Consumer

Control plane --DPS--> Siglet (:8081)               Control plane --DPS--> Siglet (:8081)
                         | issues token,                                     | stores the token from
                         | returns DataAddress                               | the started notification
                         v                                                   v
                       Siglet JWKS (:8080/keys)     Consumer application --> Siglet token API (:8080)
                         ^                                 |                 GET /tokens/{ctx}/{flowId}
                         | verifies signature              |
File sharing app <--------------- GET /api/dataplane/files, Authorization: <token>
(data path)
```

Sequence for one pull transfer, following the
[Siglet signaling handler](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/siglet/src/handler/signaling/mod.rs#L326-L441):

1. The provider control plane sends `/start` to its Siglet. Siglet resolves the transfer type from the flow's
   `profile`, generates a token pair, and returns HTTP 200 with state STARTED and a DataAddress: the configured
   `endpoint` and `endpointType`, plus the endpoint properties `authorization` (the access token), `authType`
   (`bearer`), `refreshToken`, `expiresIn`, and `refreshEndpoint`.
2. The consumer control plane forwards the DataAddress in a `/started` notification to its own Siglet, which stores
   the token for the flow.
3. The consumer application fetches the token from its Siglet with
   `GET /tokens/{participant_context_id}/{flow_id}`. Siglet renews it from the provider when it is about to expire.
4. The consumer application calls the provider endpoint with the token. The file sharing app verifies it against
   the provider Siglet's JWKS and returns the file selected by the token's claims.
5. `/terminate` and `/suspend` make Siglet revoke the token. Only data paths that verify tokens through Siglet's
   verification endpoint notice the revocation; local JWKS verification accepts the token until it expires (see
   [Token Verification](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md#token-verification)).

## Responsibilities

| Concern | Siglet | Data path (file sharing app) |
| --- | --- | --- |
| Signaling endpoints, state machine, persistence | Provided through the Rust SDK; multi-participant routes `/api/v1/{participant_context_id}/dataflows/...` | None |
| Signaling authorization | Own JWT scheme (see [Signaling authorization](#signaling-authorization)) | None |
| DataAddress for pull | Static or metadata-selected endpoint from the transfer-type configuration, plus token properties | Provides the endpoint |
| Access token | Issues, renews, and revokes it; publishes the JWKS | Verifies signature, issuer, and expiry |
| Selecting the data | Copies configured flow values into token claims | Serves only the data the claims identify |
| Transfer execution, completion, errors | None: Siglet sends no callbacks to the control plane | None in this example |

## Signaling authorization

Authorization profiles are optional, and Siglet does not use the `oauth2_client_credentials` profile that the
[Java SDK example](../java-sdk/README.md) uses. It is not expected to satisfy that profile as well; a control plane
working with Siglet uses Siglet's scheme.

Siglet verifies each signaling request's bearer JWT against a statically configured JWKS. The JWT's `aud` must equal
the configured audience, its `scope` must contain `dplane-signaling`, and its `sub` must equal the participant context
ID in the request path; `iss` is checked only if configured. See
[Signaling API Authentication](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md#signaling-api-authentication).
Siglet sends no signaling requests itself, so it never obtains tokens for signaling.

This is close to the receiver side of the
[`oauth2_token_exchange`](https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/authorization-profiles.md#oauth-2-token-exchange)
authorization profile, in which a broker mints scoped JWTs that receivers verify by signature, `iss`, `aud`, `exp` and
`scope`. In the Core Platform Distribution `0.0.45` deployed by JAD, Siglet's signaling JWKS is that of jwtlet
([`siglet-config.yaml`](https://github.com/eclipse-cfm/core-platform-distribution/blob/v0.0.45/templates/edc/siglet-config.yaml#L76-L79)),
which the distribution wires as an RFC 8693 token-exchange service
([`values.yaml`](https://github.com/eclipse-cfm/core-platform-distribution/blob/v0.0.45/values.yaml#L72-L76)) and seeds
with a mapping to the `dplane-signaling` scope
([`jwtlet-seed-job.yaml`](https://github.com/eclipse-cfm/core-platform-distribution/blob/v0.0.45/templates/hooks/jwtlet-seed-job.yaml#L279-L284)).
Siglet `v0.1.7` does not, however, claim to implement that profile, and it differs from the profile's receiver
validation: keys and issuer come from static configuration rather than a registered `authorization` object, the
issuer check is optional, and requests are associated with `sub` as the participant context rather than with
`client_id`. Neither profile has scenarios in the pinned TCK, which sends one configured `Authorization` header.

## Integration guide

To build a data path for Siglet, adapt these steps to the transfer technology at hand.

### 1. Configure the transfer type in Siglet

Map each supported `profile` to a transfer type that names the data path's endpoint, the `endpointType`,
`tokenSource` `provider` for pull, and any claim mappings (step 2). Configure it statically in Siglet's configuration
file or per participant context through Siglet's management API; see
[Transfer Type Resolution](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md#transfer-type-resolution)
and the [configuration reference](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md#complete-configuration-reference).
Use the [HTTP profile](https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/profiles/http.md)
URIs for the transfer type and `endpointType`.

**File sharing app:** the JAD fork configures one `http-pull` transfer type with the app's
`/api/dataplane/files` endpoint and two claim mappings in
[`platform-override-values.yaml`](https://github.com/FraunhoferISST/dataspace-hub-jad/blob/6b52f184ea0d685d831a84efd29f600567b6226c/platform-override-values.yaml#L46-L65).
The endpoint uses plain HTTP because JAD runs locally; the specification requires HTTPS.

### 2. Carry the data selection in token claims

The data path receives nothing from signaling except the token, so everything it needs to select data must be in
the token. Siglet already adds the flow's context to provider tokens, such as `datasetId` and `agreementId`; see
[Custom Claims](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md#custom-claims-data-flow-context).
If these are enough to select the data, no further configuration is needed. Anything else, such as flow metadata,
reaches the token only through explicit
[claim mappings](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md#claim-mapping)
on the transfer type. If claim mappings use values the control plane must supply, such as flow metadata, verify that
the control plane implementation used can send them.

**File sharing app:** the app needs `participantContextId`, the owner of the file, and `fileId`, mapped from
`flow.participantContextId` and `flow.metadata.fileId`. The control plane must therefore put `fileId` into the start
message's `metadata`; how it does so is not shown in the pinned sources.
The `fileId` mapping is optional, so a flow without it still starts, but its token selects no file.

### 3. Verify tokens in the data path

Follow Siglet's
[token verification guidance](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md#token-verification):
verify tokens locally against Siglet's public JWKS, or use Siglet's verification endpoint if revoked tokens must be rejected before they expire.

**File sharing app:**
[`SigletJwtDecoder`](https://github.com/eclipse-dataspace-hub/file-sharing-app/blob/ba11496c99b84f1afa7e8e38b6fa8a833621c551/src/main/java/org/eclipse/dataspace/filesharing/token/SigletJwtDecoder.java)
verifies locally with Nimbus, because Spring Security does not support Siglet's EdDSA keys. It checks the signature,
`iss`, and the timestamps.
[`SecurityConfig`](https://github.com/eclipse-dataspace-hub/file-sharing-app/blob/ba11496c99b84f1afa7e8e38b6fa8a833621c551/src/main/java/org/eclipse/dataspace/filesharing/config/SecurityConfig.java)
applies this decoder only to `/api/dataplane/files`; the app's own file management API uses Keycloak tokens. Keep the
two trust domains separate in the same way.

### 4. Serve data selected only by the token

The data path uses the claims of the verified token to identify the data to serve, for example `datasetId`. The
request itself should select nothing, such as through path or query parameters, so that a token cannot be used to
read other data. Which claims identify the data depends on the application and the use case.

**File sharing app:**
[`FileSharingController`](https://github.com/eclipse-dataspace-hub/file-sharing-app/blob/ba11496c99b84f1afa7e8e38b6fa8a833621c551/src/main/java/org/eclipse/dataspace/filesharing/api/FileSharingController.java)
serves `GET /api/dataplane/files` without path or query parameters. It selects the file by the custom claims
`participantContextId` and `fileId` and returns it with its content type, or HTTP 404 if no file matches. This
selection is specific to the app and cannot be generalized.
[`FileSharingApiIntegrationTest`](https://github.com/eclipse-dataspace-hub/file-sharing-app/blob/ba11496c99b84f1afa7e8e38b6fa8a833621c551/src/test/java/org/eclipse/dataspace/filesharing/FileSharingApiIntegrationTest.java)
covers the claim-based selection with mocked tokens, and
[`SecurityConfigurationIntegrationTest`](https://github.com/eclipse-dataspace-hub/file-sharing-app/blob/ba11496c99b84f1afa7e8e38b6fa8a833621c551/src/test/java/org/eclipse/dataspace/filesharing/SecurityConfigurationIntegrationTest.java)
the token checks with locally generated keys.

### 5. Consume on the other side

A consumer application obtains the current token from its own Siglet with
`GET /tokens/{participant_context_id}/{flow_id}`, which is protected by the token API's authorization. It sends the
token in the `Authorization` header to the endpoint from the DataAddress. It should reuse the token and fetch it
again only when the endpoint answers HTTP 401; see
[Consumer-Side Token Caching](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md#consumer-side-token-caching).
**File sharing app:** the pinned sources contain no dedicated consumer application.

## Building and running

Follow the pinned remote documentation:

- The file sharing app's
  [README](https://github.com/eclipse-dataspace-hub/file-sharing-app/blob/ba11496c99b84f1afa7e8e38b6fa8a833621c551/README.md)
  for building the image and deploying it with `kubectl apply -k k8s/`. The app requires MongoDB, Keycloak, and Siglet.
- The [JAD README](https://github.com/FraunhoferISST/dataspace-hub-jad/blob/6b52f184ea0d685d831a84efd29f600567b6226c/README.md)
  for the Kubernetes environment with control plane and Siglet.
- Siglet's [README](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/README.md) and
  [runtime reference](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md). In production,
  Siglet requires HashiCorp Vault for signing and PostgreSQL for persistence.

## Conformance execution and evidence

The `tck/` directory runs the pinned [DPS TCK `v1.3.3`](https://github.com/eclipse-dataspacetck/dps-tck/tree/v1.3.3)
data-plane suite against the image `ghcr.io/eclipse-dataplane-core/siglet:0.1.7`, using the shared
[TCK setup](../../tck/README.md). It is a reference run of the component as configured here: it shows which signaling
obligations Siglet meets under this skill's baseline, not that the file sharing app or a JAD deployment conforms.
The TCK acts as control plane and data client; no data is fetched from the transfer endpoint.

Requirements: Linux or macOS with Bash, and Docker with the Compose plugin. Run from this directory:

```bash
./tck/run-tck.sh
```

The script pulls the images and starts the Compose project `dps-tck-siglet`, runs all 28 scenarios without exclusions,
stores redacted logs and `summary.txt` in `build/reports/tck`, and removes the environment. It exits 0 only if every
scenario passes, so it fails: scenarios for behavior Siglet does not support fail as
[expected](../../tck/README.md#full-suite-and-expected-failures). `KEEP_TCK_ENV=1`, `TCK_WAIT` and `TCK_DEBUG` behave as described in the
[shared runner](../../tck/README.md#runner-behavior); `SIGLET_LOG` sets Siglet's `RUST_LOG` (default `info`).

| File | Purpose |
| --- | --- |
| [`tck/compose.yaml`](tck/compose.yaml) | Includes the shared TCK service; adds Siglet (`sut`), a dev-mode Vault, a Vault provisioning job, a mock OAuth server and `setup`. |
| [`tck/siglet.toml`](tck/siglet.toml) | Siglet configuration for the run. |
| [`tck/vault-init.sh`](tck/vault-init.sh) | Enables Vault's transit engine and creates Siglet's signing key `signing-siglet` before Siglet starts. |
| [`tck/setup.sh`](tck/setup.sh) | Obtains the TCK's signaling token and writes the TCK properties. |

The environment is a local, synthetic fixture: plain HTTP, in-memory storage, dev-mode Vault (`hashicorp/vault:2.2.2`)
with a synthetic root token, and `ghcr.io/navikt/mock-oauth2-server:7.0.2`. Configuration choices, each needed by Siglet
rather than by the TCK alone:

- **Signaling authorization enabled.** The mock OAuth server issues the TCK a token with `sub = tck-participant`,
  `aud = siglet` and `scope = dplane-signaling`, as Siglet requires. The signaling base URL is
  `http://sut:8081/api/v1/tck-participant`, because Siglet serves the Rust SDK's multi-participant routes. No
  control-plane registration takes place; Siglet has none and sends no callbacks.
- **Transfer type.** One transfer type, `https://w3id.org/dspace-sig/profile/http-pull`, with a placeholder endpoint
  and `tokenSource = provider`, as in JAD. The generic `DP_P_PULL` and `DP_C_PULL` scenarios default to the
  transferType `http-pull`, so `setup.sh` sets their documented `DP_<class>_<NN>_<NN>_PROFILE` parameters to the
  profile URI. Push scenarios keep their defaults.
- **Token renewal.** Siglet's refresh endpoint `http://sut:8082/token` is advertised in the DataAddress.
  `use_http_resolution` lets Siglet resolve the TCK's `did:web` client identifier over HTTP, and the TCK's
  counterparty ID is set to that identifier, `did:web:tck%3A8083`, because Siglet binds the refresh token to the
  flow's counterparty.
- **Token and management APIs** have authorization disabled. They are not part of the signaling specification and
  the TCK does not call them.

### Recorded TCK result

| Field | Value |
| --- | --- |
| Date | 2026-12-07 |
| Platform | Linux x86_64, Docker with Compose |
| Versions | Siglet `ghcr.io/eclipse-dataplane-core/siglet:0.1.7`, TCK image `eclipsedataspacetck/dps-tck-runtime:1.3.3`, `hashicorp/vault:2.2.2`, `ghcr.io/navikt/mock-oauth2-server:7.0.2` |
| Execution | `./tck/run-tck.sh` |
| Non-default TCK parameters | `DP_*_PULL_*_PROFILE` = `https://w3id.org/dspace-sig/profile/http-pull` for the 11 base pull scenarios, because Siglet only knows the configured profile URI; see [known TCK issue 3](../../tck/scenario-map.md#known-tck-issues). `counterparty.id` = the TCK's client DID, so that token renewal accepts the TCK as the flow's counterparty. |
| Result | **9 of 28** passed |

Classifications follow
[conformance-and-evidence.md](../../references/conformance-and-evidence.md#recording-conformance-results).

| Scenarios | Result | Classification | Cause |
| --- | --- | --- | --- |
| `DP_P_HTTP_PULL` 01-01, 02-01, 02-02; `DP_C_HTTP_PULL` 01-01, 02-01 | Passed | | HTTP-profile DataAddress, token renewal and rejection of invalid renewals and addresses. |
| `DP_P_PULL` 01-01, 01-02, 02-01; `DP_C_PULL` 01-01 | Passed | | Synchronous start, prepare, started notification, completion, termination, suspension and resumption. |
| `DP_P_PULL` 02-02 | Failed | SDK or component limitation | HTTP 500 on `/terminate` of a suspended flow: suspend already revoked the token, and terminate fails when it finds none (`Failed to remove token: Token not found`). |
| `DP_C_PULL` 01-02, 02-01, 02-02 | Failed | TCK/specification conflict | The started notification carries no DataAddress ([known TCK issue 2](../../tck/scenario-map.md#known-tck-issues)), so no token is stored, and the following `/suspend` or `/terminate` fails with HTTP 500. `DP_C_PULL` 02-02 would fail at the terminate of the suspended flow even with a stored token. |
| `DP_C_PULL` 03-01 | Failed | Unsupported optional feature | Expects the consumer to report completion of finite data with a COMPLETED callback; Siglet supports non-finite data only and sends no callbacks. |
| `DP_P_PULL` 04-01; `DP_C_PULL` 04-01 | Failed | Unsupported optional feature | Expect asynchronous start or prepare (HTTP 202 and a callback); Siglet completes them synchronously. |
| `DP_P_PUSH` (6), `DP_C_PUSH` (6) | Failed | Unsupported optional feature | HTTP 500 `Data flow handler cannot handle this flow`: Siglet supports no push transfer type. |

Unsupported transfer types and the missing-token failures are reported as HTTP 500 rather than 4xx. Without the
`_PROFILE` parameters, the run passes 5/28: the generic pull scenarios fail with the same HTTP 500 as push.

Siglet's own [TCK test](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/siglet-tck/tests/tck_tests.rs)
differs from this run: it uses TCK `1.3.0`, runs only the `dataplane.http.pull` package, and disables signaling
authorization.

## Data path scope

The data path is the externally maintained file sharing app with its own endpoint and data:

- It implements pull only, on the provider side. The consumer side is Siglet's token cache plus an application that
  is not part of the pinned sources.
- The pull endpoint is `/api/dataplane/files` and returns the stored file that the token's claims select.
- Access is protected by Siglet-issued bearer tokens.

## Limitations and observations

These findings come from reading the pinned sources and, where noted, from the
[recorded TCK result](#recorded-tck-result).

- **No transfer reporting.** Siglet does not call the control plane's callback endpoints (confirmed by
  `DP_C_PULL` 03-01). The data path cannot report completion or errors, so a flow stays STARTED until a control plane
  terminates it. Siglet therefore supports non-finite data only, such as ongoing API access whose end the consumer
  decides by terminating the flow through its control plane.
- **Own signaling authorization scheme.** Siglet uses its own JWT scheme rather than one of the authorization
  profiles; see [Signaling authorization](#signaling-authorization). The TCK run passes with signaling authorization
  enabled, but the TCK does not test authorization.
- **Suspension and resumption.** `/suspend` revokes the token. `/resume` uses the Rust SDK's default handler, which
  returns STARTED without a new DataAddress, so the consumer appears to have no valid token afterwards. Any
  `/terminate` or `/suspend` while no token is stored fails with HTTP 500, so terminating a suspended flow always
  fails (TCK run).
- **Received endpoints not checked.** Rejecting a received `endpoint` that does not use HTTPS (DPS-HTTP-004) is the
  consumer application's task: Siglet does not claim support for the HTTP profile and passes the DataAddress on
  unchecked, checking only `refreshEndpoint` unless `allow_http` is set. The example contains no consumer
  application, so this requirement is not met; an application built on Siglet must implement the check.
- **HTTPS left to the deployment.** Siglet serves its signaling API and refresh endpoint over plain HTTP and issues
  the configured endpoint URLs without checking their scheme; the example's TCK and JAD setups use plain HTTP. A
  deployment must terminate TLS, for example at an ingress, for Siglet and the data path, configure the public
  `https://` URLs as the transfer type's endpoint and refresh endpoint, register the `https://` signaling URL, and
  leave `allow_http` unset.
- **Audience not checked.** The file sharing app does not check `aud`, which Siglet's guidance recommends. It also
  loads the JWKS on every request instead of caching it.
- **Revoked tokens accepted.** The file sharing app verifies tokens locally, so a token that Siglet revoked on
  suspend or terminate stays usable until it expires. Data paths that must stop access immediately verify tokens
  through Siglet's verification endpoint.
- **No Access Token Claims profile.** Siglet's tokens use their own claim set rather than the optional Access Token
  Claims profile: they lack `dataFlowId`, name the provider as `aud`, and do not follow RFC 9068. Claim mappings can
  add claims such as `dataFlowId`.
- **Missing `fileId`.** The `fileId` claim mapping is optional. Without the metadata entry, `/start` succeeds, but
  the endpoint returns HTTP 404.
- **Baseline compatibility.** Against the pinned TCK `v1.3.3`, Siglet passes 9 of 28 scenarios, including all
  HTTP-profile pull scenarios; see the [recorded TCK result](#recorded-tck-result).

See the [requirements ledger](docs/requirements-ledger.md) for the mapping to the requirements map.
