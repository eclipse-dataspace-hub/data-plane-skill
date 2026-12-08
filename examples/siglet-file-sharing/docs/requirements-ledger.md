# Siglet example: requirements ledger

This ledger records how the [Siglet file sharing example](../README.md) addresses the generic
[requirements map](../../../docs/requirements-map.md). Requirement IDs, obligations, and sources are defined there;
this file only tracks component support, the data path's share, and evidence.

Baseline: signaling `v1.0-RC4`, TCK `v1.3.3`, profiles commit `cec9098523cdb1e955d848aa299e6b0d26bb57bb` (see the
[shared baseline](../../../AGENTS.md#shared-baseline)). Signaling authorization uses Siglet's own scheme, not an
authorization profile (see [Authorization profiles](#authorization-profiles)). Pinned sources: Siglet
`v0.1.7` (Rust SDK `dataplane-sdk` `0.1.3`) and file-sharing-app commit `ba11496c99b84f1afa7e8e38b6fa8a833621c551`
(see the [examples index](../../README.md#siglet)). Entries are based on reading these sources and on the
[TCK run](#tck-run) of the unmodified Siglet image, mapped to requirement IDs through the shared
[scenario map](../../../tck/scenario-map.md). No entry is verified.

## Ledger

Requirements in the map without a row below inherit these defaults:

| Field          | Current value                                                                                    |
|----------------|--------------------------------------------------------------------------------------------------|
| Component support | **Unresolved**: inspect the pinned Siglet and Rust SDK sources and cite them.                 |
| Data path      | **Not mapped**: no data-path share has been recorded.                                            |
| Evidence       | **Unmapped**: no TCK scenario, test, or result has been linked.                                  |
| Status         | **Unresolved**: neither implementation nor verification has been established.                  |

Siglet performs no control-plane registration: the operator registers it with the control plane, which is not part
of this example. The DPS-REG-* requirements therefore have no rows and keep the defaults.

Abbreviations for pinned references:
[handler](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/siglet/src/handler/signaling/mod.rs) is
Siglet's signaling handler, [SDK handler](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust/blob/dataplane-sdk-v0.1.3/crates/sdk/src/core/handler.rs)
is the Rust SDK's handler trait, [router](https://github.com/eclipse-dataplane-core/dataplane-sdk-rust/blob/dataplane-sdk-v0.1.3/crates/sdk-axum/src/router.rs)
is the Rust SDK's HTTP routes, and [Siglet docs](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md)
is Siglet's runtime reference.

| Requirement ID | Component support and pinned reference | Data path (file sharing app) | Evidence | Status |
|----------------|----------------------------------------|------------------------------|----------|--------|
| DPS-CON-001 | Partial: pull only. Handler `handle_flow` returns the configured provider endpoint with token properties on `/start` (`tokenSource = provider`). With `tokenSource = client`, `on_prepare` issues the token on the consumer side for a consumer-supplied endpoint instead, but Siglet moves no data, so push needs another component. | Provides the pull endpoint `GET /api/dataplane/files`. | TCK run: `DP_P_PULL` 01-01 and all `DP_P_HTTP_PULL`/`DP_C_HTTP_PULL` scenarios passed; all push scenarios fail (HTTP 500). | Unresolved |
| DPS-CON-002 | Not handled: Siglet has no notion of transfer end and sends no completion. | Serves one file per request; does not track or report the end of a transfer. | None. | Unresolved |
| DPS-API-003 | Handled for synchronous preparation: handler `on_prepare` returns PREPARED; the SDK returns it synchronously. Status code mapping not inspected. | None. | TCK: see [TCK evidence](#tck-evidence-by-requirement). | Unresolved |
| DPS-API-006 | Handled for synchronous startup: handler `on_start` returns STARTED with the DataAddress. Status code mapping not inspected. | None. | TCK: see [TCK evidence](#tck-evidence-by-requirement). | Unresolved |
| DPS-API-010 | Partial: router exposes `/started`; handler `on_started` stores the provider token for the consumer application when a DataAddress is present and accepts a notification without one. | None. | TCK: see [TCK evidence](#tck-evidence-by-requirement). | Unresolved |
| DPS-API-013 | Partial: router exposes `/suspend`; handler `on_suspend` revokes the flow's token and fails with HTTP 500 if no token is stored. | None; locally verified tokens stay valid until expiry. | TCK run: `DP_P_PULL` 02-01 passed; `DP_C_PULL` 02-01 and 02-02 failed (HTTP 500, token not found). | Unresolved |
| DPS-API-015 | Partial: router exposes `/resume`; Siglet uses the SDK handler's default `on_resume`, which returns STARTED without issuing a new token. | None. | TCK: see [TCK evidence](#tck-evidence-by-requirement). | Unresolved |
| DPS-API-017 | Partial: router exposes `/terminate`; handler `on_terminate` revokes the token and fails with HTTP 500 if no token is stored. | None; locally verified tokens stay valid until expiry. | TCK run: `DP_P_PULL` 01-02 passed; `DP_P_PULL` 02-02 and `DP_C_PULL` 01-02 failed (HTTP 500, token not found). | Unresolved |
| DPS-API-019 | Partial: router exposes `/completed`; Siglet uses the SDK handler's default `on_completed` (no action). | None. | TCK: see [TCK evidence](#tck-evidence-by-requirement). | Unresolved |
| DPS-CB-004 | Not handled: Siglet does not call the SDK's callback functions (`notify_*`), so it never signals COMPLETED. | None. | TCK run: `DP_C_PULL` 03-01 failed (no COMPLETED callback). | Not implemented |

Use component support values `Handled`, `Partial`, `Application-owned`, `Not handled`, `Conflict`, or `Unresolved`.
Use status values `Unresolved`, `Not implemented`, `Implemented but unverified`, or `Verified against the pinned
baseline`.

## Authorization profiles

The DPS-OAUTH-* entries of the requirements map apply only to implementations that select the
`oauth2_client_credentials` profile. Siglet does not: authorization profiles are optional, and Siglet uses its own
JWT scheme, close to the receiver side of the `oauth2_token_exchange` profile but without claiming it; see
[Signaling authorization](../README.md#signaling-authorization). The `oauth2_token_exchange` profile is not mapped in
the requirements map, so no entries track it here. Observations for Siglet's scheme:

- Signaling JWTs are verified against a statically configured JWKS; `aud` must equal the configured audience, `scope`
  must contain `dplane-signaling`, `sub` must equal the participant context ID in the path, and `iss` is checked only
  if configured ([Siglet docs](https://github.com/eclipse-dataplane-core/siglet/blob/v0.1.7/docs/siglet.md#signaling-api-authentication)).
- Siglet rejects expired signaling tokens (Siglet docs). The file sharing app rejects expired Siglet access tokens on
  the data path (`SecurityConfigurationIntegrationTest.expiredSigletToken_shouldBeRejected`); data-path tokens are
  outside the signaling authorization profiles.
- The TCK run enables signaling authorization, but the pinned TCK has no authorization scenarios.

## HTTP transfer profile

Obligations are defined in section 8 of the [requirements map](../../../docs/requirements-map.md). Siglet issues and
receives HTTP-profile DataAddresses with Token Renewal; it does not move data. Token generation, renewal and the
refresh client are in Siglet's dependency [facet](https://docs.rs/crate/dsdk-facet-core/0.1.1/source/src/)
(`dsdk-facet-core` `0.1.1`, pinned by Siglet's `Cargo.lock`). The file sharing app is the receiving application for
pull and verifies Siglet's tokens itself (`SigletJwtDecoder`). Rows describe Siglet's default renewal mode; in
`tx_renewal_support` mode, Siglet uses Tractus-X/EDC property names instead, which neither profile schema allows.

| Requirement ID | Component support and pinned reference | Data path (file sharing app) | Evidence | Status |
|----------------|----------------------------------------|------------------------------|----------|--------|
| DPS-HTTP-001 | Application-owned: Siglet does not register with the control plane, so the operator registers it and chooses the advertised `profiles`. Because Siglet moves no data, the operator should advertise only `http-pull` unless another component provides push (DPS-CON-001). The handler selects the transfer type by `flow.profile`. | None. | None. | Not implemented |
| DPS-HTTP-002 | Partial: the issued `endpointType` is copied from configuration and only checked to be nonempty; the example configures `http-pull`. | None. | `DP_P_HTTP_PULL` 01-01 passed. | Implemented but unverified |
| DPS-HTTP-003 | Conflict: the issued `endpoint` is configuration and its scheme is not checked; the example's TCK configuration uses `http://`. | Serves `GET /api/dataplane/files`; TLS depends on the deployment. | None. | Not implemented |
| DPS-HTTP-004 | Not handled: handler `on_started` does not check the scheme of the received `endpoint`. Facet only restricts `refreshEndpoint` to HTTPS, unless `allow_http` is set, as in the example. | None. | None. | Not implemented |
| DPS-HTTP-005 | Handled for issuing: issued addresses carry `authorization` with `authType` `bearer`. Presenting the token on the consumer side is up to the consumer application. | Accepts the bearer token through Spring's resource server. | `DP_P_HTTP_PULL` 01-01 passed. | Implemented but unverified |
| DPS-HTTP-006 | Handled: the Rust SDK reads endpoint properties by name and ignores others. | None. | `DP_C_HTTP_PULL` 01-01 passed. | Implemented but unverified |
| DPS-HTTP-007 | Partial: handler `on_start` returns the configured endpoint and a token at STARTED; HTTPS is not enforced (DPS-HTTP-003). | Provides the pull endpoint. | `DP_P_HTTP_PULL` 01-01 passed. | Not implemented |
| DPS-HTTP-008 | Partial: with `tokenSource = client`, handler `on_prepare` returns a consumer address with a token, but Siglet moves no data (DPS-CON-001). | None. | Push scenarios failed (HTTP 500). | Not implemented |
| DPS-HTTP-009 | Handled: `metadata` is only used for optional endpoint mappings; when mappings are configured and none matches, the flow fails. | None. | TCK scenarios run without `metadata`. | Implemented but unverified |
| DPS-HTTP-010 | Conflict: issued addresses contain Token Renewal properties outside the HTTP schema's property names (Q-08) and may use `http://`. | None. | None. | Not implemented |
| DPS-TR-001 | Partial: issued addresses always carry `refreshToken`, `expiresIn` and `refreshEndpoint`. Conflict on receipt: handler `read_renewal_properties` rejects a started notification without `authorization`, `refreshToken`, `refreshEndpoint` or `expiresIn`, instead of treating them as optional. | None. | `DP_P_HTTP_PULL` 01-01 and `DP_C_HTTP_PULL` 01-01 passed; `DP_C_HTTP_PULL` 02-01 passed because of the rejection ([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)). | Not implemented |
| DPS-TR-002 | Handled: `expiresIn` and `exp` both derive from the configured token duration, computed in separate calls. | None. | None. | Implemented but unverified |
| DPS-TR-003 | Handled: Siglet's refresh handler accepts only the `refresh_token` grant. | None. | `DP_P_HTTP_PULL` 01-01 passed. | Implemented but unverified |
| DPS-TR-004 | Partial: the refresh token is bound to the flow's `counterPartyId`, a DID only if the control plane uses DIDs (Q-10). | None. | None. | Implemented but unverified |
| DPS-TR-005 | Handled: the consumer stores the token; facet's token client refreshes it before expiry. | Retrieves the current token from Siglet. | None. | Implemented but unverified |
| DPS-TR-006 | Partial: facet's client sends refresh requests over HTTPS only unless `allow_http` is set; Siglet's own refresh endpoint URL is not checked. The example uses `http://` with `allow_http`. | None. | None. | Not implemented |
| DPS-TR-007 | Handled: facet's client signs a JWT with `kid`, `iss` and `sub` set to the participant ID, `aud` set to the counterparty ID, and a `token` claim; these are DIDs only if the participant IDs are (Q-10). | None. | `DP_P_HTTP_PULL` 02-02 passed (provider validation). | Implemented but unverified |
| DPS-TR-008 | Handled: facet's client uses a rotated refresh token and coordinates concurrent refreshes with a lock; the provider always rotates. | None. | None. | Implemented but unverified |
| DPS-TR-009 | Handled: facet's verifier requires `kid`, resolves the key from `iss` through did:web, checks `aud`, and compares `iss`, `sub` and `token` with the bound refresh token. | None. | `DP_P_HTTP_PULL` 02-01 and 02-02 passed. | Implemented but unverified |
| DPS-TR-010 | Handled: the refresh response carries `access_token`, `refresh_token`, `token_type` and `expires_in`. | None. | `DP_P_HTTP_PULL` 01-01 passed. | Implemented but unverified |
| DPS-TR-011 | Partial: `refreshToken` is nonempty and `expiresIn` is a digit string, but `endpoint` and `refreshEndpoint` may use `http://` (DPS-TR-006, DPS-HTTP-003) and the property names conflict with the HTTP schema (Q-08). | None. | `DP_P_HTTP_PULL` 01-01 passed. | Not implemented |
| DPS-ATC-001 | Handled: the consumer stores the received token as an opaque string. | None. | None. | Implemented but unverified |
| DPS-ATC-002 | Conflict: tokens carry `iss`, `sub`, `aud`, `iat`, `exp`, `jti`, and, for `tokenSource = provider`, `agreementId` and `datasetId`, but no `dataFlowId`. | None. | None. | Not implemented |
| DPS-ATC-003 | Partial: `sub`, `agreementId` and `datasetId` match the flow; `aud` is the provider participant ID rather than the receiving application. | None. | None. | Not implemented |
| DPS-ATC-004 | Application-owned. | Conflict: `SigletJwtDecoder` checks the signature, issuer and expiry, but not `aud`. | None. | Not implemented |
| DPS-ATC-005 | Application-owned. | Handled: `SigletJwtDecoder` ignores unknown claims and rejects tokens it cannot verify. | None. | Implemented but unverified |
| DPS-ATC-006 | Unresolved: additional claims come from operator-configured claim mappings over the flow; whether the signaling `claims` object can be propagated unaltered was not determined. | None. | None. | Unresolved |
| DPS-ATC-007 | Handled: issued addresses carry no binding indicator. | None. | None. | Implemented but unverified |
| DPS-ATC-008 | Partial: tokens are JWS-signed with EdDSA and a `kid`, and keys are published at `/keys`, but they do not follow RFC 9068 (`typ` is not `at+jwt`, no `client_id`). | Partial: validates signature, issuer and expiry, not `aud`. | None. | Not implemented |
| DPS-ATC-009 | Not applicable: Siglet issues JWTs; its `/tokens/verify` endpoint is not RFC 7662 introspection. | None. | None. | Not implemented |
| DPS-ATC-010 | Not applicable: Siglet issues no CWTs. | None. | None. | Not implemented |
| DPS-ATC-011 | Partial: renewed tokens keep the claim set and issue new `iat`, `exp` and `jti`, but lack `dataFlowId` (DPS-ATC-002). | None. | None. | Not implemented |

## TCK run

The [TCK environment](../README.md#conformance-execution-and-evidence) runs the pinned TCK `v1.3.3` against
`ghcr.io/eclipse-dataplane-core/siglet:0.1.7` with signaling authorization, a dev-mode Vault and a mock OAuth server.
All 28 scenarios run; the generic pull scenarios get the HTTP-pull profile URI through their `_PROFILE` parameters.

TCK run (2026-12-07, synthetic data): **9/28 passed** (`DP_P_PULL` 01-01, 01-02, 02-01; `DP_C_PULL` 01-01;
`DP_P_HTTP_PULL` 01-01, 02-01, 02-02; `DP_C_HTTP_PULL` 01-01, 02-01). Failure causes are listed in the
[example README](../README.md#recorded-tck-result): HTTP 500 on terminate/suspend without a stored token
(DPS-API-013/017), no COMPLETED callback (DPS-CB-004), no asynchronous prepare/start (DPS-API-002/005), and no push.
The run exercises Siglet only, not the file sharing app's data path.
Raw reports are written to `examples/siglet-file-sharing/build/reports/tck/` and are not committed.

## TCK evidence by requirement

Derived from the 2026-12-07 run through the [scenario map](../../../tck/scenario-map.md). A failed scenario is listed
under every requirement it maps to, although it usually fails at one step; the
[recorded result](../README.md#recorded-tck-result) gives the cause. Every scenario additionally depends on
DPS-API-020 and DPS-MSG-018 (status polling) and on accepting the TCK's message fields. Requirements not listed have
no TCK evidence. No status is promoted: Siglet's status codes were not inspected, and the passed scenarios do not
check them. `DP_C_HTTP_PULL` 02-01 maps to no requirement
([known TCK issue 6](../../../tck/scenario-map.md#known-tck-issues)).

| Requirement ID | Passed | Failed |
| --- | --- | --- |
| DPS-STM-002 | `DP_C_PULL` 01-01 | – |
| DPS-STM-003 | `DP_C_PULL` 01-01 | – |
| DPS-STM-004 | `DP_P_PULL` 01-01 | – |
| DPS-STM-005 | `DP_P_PULL` 02-01 | `DP_P_PULL` 02-02; `DP_C_PULL` 02-01, 02-02; `DP_P_PUSH` 02-01, 02-02; `DP_C_PUSH` 02-01, 02-02 |
| DPS-STM-006 | `DP_P_PULL` 01-01 | `DP_C_PUSH` 03-01 |
| DPS-STM-007 | `DP_P_PULL` 01-02 | `DP_P_PULL` 02-02; `DP_C_PULL` 01-02, 02-02; `DP_P_PUSH` 01-02, 02-02; `DP_C_PUSH` 01-02, 02-02 |
| DPS-STM-011 | – | `DP_P_PULL` 04-01; `DP_C_PULL` 04-01; `DP_P_PUSH` 04-01; `DP_C_PUSH` 04-01 |
| DPS-STM-013 | `DP_P_PULL` 01-01; `DP_C_PULL` 01-01 | – |
| DPS-SEQ-001 | – | `DP_C_PUSH` 01-01 |
| DPS-SEQ-002 | – | `DP_P_PUSH` 01-01 |
| DPS-SEQ-003 | `DP_P_PULL` 01-01; `DP_P_HTTP_PULL` 01-01; `DP_C_HTTP_PULL` 01-01 | – |
| DPS-SEQ-004 | – | `DP_C_PULL` 03-01; `DP_P_PUSH` 03-01 |
| DPS-API-001 | `DP_C_PULL` 01-01; `DP_C_HTTP_PULL` 01-01 | `DP_C_PULL` 01-02; `DP_C_PUSH` 01-01 |
| DPS-API-002 | – | `DP_C_PULL` 04-01; `DP_C_PUSH` 04-01 |
| DPS-API-003 | `DP_C_PULL` 01-01; `DP_C_HTTP_PULL` 01-01 | `DP_C_PUSH` 01-01 |
| DPS-API-004 | `DP_P_PULL` 01-01, 01-02; `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 | `DP_P_PUSH` 01-01 |
| DPS-API-005 | – | `DP_P_PULL` 04-01; `DP_P_PUSH` 04-01 |
| DPS-API-006 | `DP_P_PULL` 01-01, 01-02; `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 | `DP_P_PUSH` 01-01 |
| DPS-API-008 | – | `DP_P_PUSH` 01-01 |
| DPS-API-010 | `DP_C_PULL` 01-01; `DP_C_HTTP_PULL` 01-01, 02-01 | `DP_C_PULL` 01-02, 02-01, 02-02; `DP_C_PUSH` 01-01 |
| DPS-API-013 | `DP_P_PULL` 02-01 | `DP_P_PULL` 02-02; `DP_C_PULL` 02-01, 02-02; `DP_P_PUSH` 02-01, 02-02; `DP_C_PUSH` 02-01, 02-02 |
| DPS-API-015 | `DP_P_PULL` 02-01 | `DP_C_PULL` 02-01; `DP_P_PUSH` 02-01; `DP_C_PUSH` 02-01 |
| DPS-API-017 | `DP_P_PULL` 01-02 | `DP_P_PULL` 02-02; `DP_C_PULL` 01-02, 02-02; `DP_P_PUSH` 01-02, 02-02; `DP_C_PUSH` 01-02, 02-02 |
| DPS-API-019 | `DP_P_PULL` 01-01 | `DP_C_PUSH` 03-01 |
| DPS-CB-002 | – | `DP_C_PULL` 04-01; `DP_C_PUSH` 04-01 |
| DPS-CB-003 | – | `DP_P_PULL` 04-01; `DP_P_PUSH` 04-01 |
| DPS-CB-004 | – | `DP_C_PULL` 03-01; `DP_P_PUSH` 03-01 |
| DPS-HTTP-002 | `DP_P_HTTP_PULL` 01-01 | – |
| DPS-HTTP-005 | `DP_P_HTTP_PULL` 01-01 | – |
| DPS-HTTP-007 | `DP_P_HTTP_PULL` 01-01 | – |
| DPS-TR-001 | `DP_P_HTTP_PULL` 01-01; `DP_C_HTTP_PULL` 01-01 | – |
| DPS-TR-003 | `DP_P_HTTP_PULL` 01-01 | – |
| DPS-TR-007 | `DP_P_HTTP_PULL` 02-02 | – |
| DPS-TR-009 | `DP_P_HTTP_PULL` 02-01, 02-02 | – |
| DPS-TR-010 | `DP_P_HTTP_PULL` 01-01 | – |
| DPS-TR-011 | `DP_P_HTTP_PULL` 01-01 | – |
| DPS-EXT-003 | `DP_P_HTTP_PULL` 01-01 | – |

## Open questions

- Whether Siglet `v0.1.7` with Rust SDK `0.1.3` targets signaling `v1.0-RC4`; check before relying on it.
- How Siglet maps handler errors to HTTP status codes in general. The TCK run shows HTTP 500 for an unsupported
  transfer type, a missing token on terminate/suspend, and a started notification with an invalid DataAddress.
- How the control plane sets `metadata.fileId` in the start message; not part of the pinned sources.
