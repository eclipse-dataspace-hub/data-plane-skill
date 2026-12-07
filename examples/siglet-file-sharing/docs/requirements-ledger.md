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
| DPS-API-007 | Handled for synchronous startup: handler `on_start` returns STARTED with the DataAddress. Status code mapping not inspected. | None. | TCK: see [TCK evidence](#tck-evidence-by-requirement). | Unresolved |
| DPS-API-011 | Partial: router exposes `/started`; handler `on_started` stores the provider token for the consumer application when a DataAddress is present and accepts a notification without one. | None. | TCK: see [TCK evidence](#tck-evidence-by-requirement). | Unresolved |
| DPS-API-016 | Partial: router exposes `/suspend`; handler `on_suspend` revokes the flow's token and fails with HTTP 500 if no token is stored. | None; locally verified tokens stay valid until expiry. | TCK run: `DP_P_PULL` 02-01 passed; `DP_C_PULL` 02-01 and 02-02 failed (HTTP 500, token not found). | Unresolved |
| DPS-API-018 | Partial: router exposes `/resume`; Siglet uses the SDK handler's default `on_resume`, which returns STARTED without issuing a new token. | None. | TCK: see [TCK evidence](#tck-evidence-by-requirement). | Unresolved |
| DPS-API-020 | Partial: router exposes `/terminate`; handler `on_terminate` revokes the token and fails with HTTP 500 if no token is stored. | None; locally verified tokens stay valid until expiry. | TCK run: `DP_P_PULL` 01-02 passed; `DP_P_PULL` 02-02 and `DP_C_PULL` 01-02 failed (HTTP 500, token not found). | Unresolved |
| DPS-API-022 | Partial: router exposes `/completed`; Siglet uses the SDK handler's default `on_completed` (no action). | None. | TCK: see [TCK evidence](#tck-evidence-by-requirement). | Unresolved |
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

## TCK run

The [TCK environment](../README.md#conformance-execution-and-evidence) runs the pinned TCK `v1.3.3` against
`ghcr.io/eclipse-dataplane-core/siglet:0.1.7` with signaling authorization, a dev-mode Vault and a mock OAuth server.
All 28 scenarios run; the generic pull scenarios get the HTTP-pull profile URI through their `_PROFILE` parameters.

TCK run (2026-12-07, synthetic data): **9/28 passed** (`DP_P_PULL` 01-01, 01-02, 02-01; `DP_C_PULL` 01-01;
`DP_P_HTTP_PULL` 01-01, 02-01, 02-02; `DP_C_HTTP_PULL` 01-01, 02-01). Failure causes are listed in the
[example README](../README.md#recorded-tck-result): HTTP 500 on terminate/suspend without a stored token
(DPS-API-016/020), no COMPLETED callback (DPS-CB-004), no asynchronous prepare/start (DPS-API-002/006), and no push.
The run exercises Siglet only, not the file sharing app's data path.
Raw reports are written to `examples/siglet-file-sharing/build/reports/tck/` and are not committed.

## TCK evidence by requirement

Derived from the 2026-12-07 run through the [scenario map](../../../tck/scenario-map.md). A failed scenario is listed
under every requirement it maps to, although it usually fails at one step; the
[recorded result](../README.md#recorded-tck-result) gives the cause. Every scenario additionally depends on
DPS-API-024 and DPS-MSG-019 (status polling) and on accepting the TCK's message fields. Requirements not listed have
no TCK evidence. No status is promoted: Siglet's status codes were not inspected, and the passed scenarios do not
check them. The passed `DP_P_HTTP_PULL` and `DP_C_HTTP_PULL` scenarios are also evidence for the HTTP and Token
Renewal profiles, which the requirements map does not map.

| Requirement ID | Passed | Failed |
| --- | --- | --- |
| DPS-STM-002 | `DP_C_PULL` 01-01 | – |
| DPS-STM-003 | `DP_P_PULL` 01-01 | – |
| DPS-STM-004 | `DP_P_PULL` 02-01 | `DP_P_PULL` 02-02; `DP_C_PULL` 02-01, 02-02; `DP_P_PUSH` 02-01, 02-02; `DP_C_PUSH` 02-01, 02-02 |
| DPS-STM-005 | `DP_P_PULL` 01-01 | `DP_C_PUSH` 03-01 |
| DPS-STM-006 | `DP_P_PULL` 01-02 | `DP_P_PULL` 02-02; `DP_C_PULL` 01-02, 02-02; `DP_P_PUSH` 01-02, 02-02; `DP_C_PUSH` 01-02, 02-02 |
| DPS-STM-010 | – | `DP_P_PULL` 04-01; `DP_C_PULL` 04-01; `DP_P_PUSH` 04-01; `DP_C_PUSH` 04-01 |
| DPS-STM-012 | `DP_P_PULL` 01-01; `DP_C_PULL` 01-01 | – |
| DPS-SEQ-002 | – | `DP_C_PUSH` 01-01 |
| DPS-SEQ-003 | – | `DP_P_PUSH` 01-01 |
| DPS-SEQ-004 | `DP_P_PULL` 01-01; `DP_P_HTTP_PULL` 01-01; `DP_C_HTTP_PULL` 01-01 | – |
| DPS-SEQ-005 | – | `DP_C_PULL` 03-01; `DP_P_PUSH` 03-01 |
| DPS-SEQ-006 | – | `DP_P_PULL` 04-01; `DP_C_PULL` 04-01; `DP_P_PUSH` 04-01; `DP_C_PUSH` 04-01 |
| DPS-SEQ-007 | `DP_P_PULL` 02-01 | `DP_C_PULL` 02-01; `DP_P_PUSH` 02-01; `DP_C_PUSH` 02-01 |
| DPS-API-001 | `DP_C_PULL` 01-01; `DP_C_HTTP_PULL` 01-01 | `DP_C_PULL` 01-02; `DP_C_PUSH` 01-01 |
| DPS-API-002 | – | `DP_C_PULL` 04-01; `DP_C_PUSH` 04-01 |
| DPS-API-003 | `DP_C_PULL` 01-01; `DP_C_HTTP_PULL` 01-01 | `DP_C_PUSH` 01-01 |
| DPS-API-005 | `DP_P_PULL` 01-01, 01-02; `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 | `DP_P_PUSH` 01-01 |
| DPS-API-006 | – | `DP_P_PULL` 04-01; `DP_P_PUSH` 04-01 |
| DPS-API-007 | `DP_P_PULL` 01-01, 01-02; `DP_P_HTTP_PULL` 01-01, 02-01, 02-02 | `DP_P_PUSH` 01-01 |
| DPS-API-009 | – | `DP_P_PUSH` 01-01 |
| DPS-API-011 | `DP_C_PULL` 01-01; `DP_C_HTTP_PULL` 01-01, 02-01 | `DP_C_PULL` 01-02, 02-01, 02-02; `DP_C_PUSH` 01-01 |
| DPS-API-014 | – | `DP_C_PUSH` 01-01 |
| DPS-API-016 | `DP_P_PULL` 02-01 | `DP_P_PULL` 02-02; `DP_C_PULL` 02-01, 02-02; `DP_P_PUSH` 02-01, 02-02; `DP_C_PUSH` 02-01, 02-02 |
| DPS-API-018 | `DP_P_PULL` 02-01 | `DP_C_PULL` 02-01; `DP_P_PUSH` 02-01; `DP_C_PUSH` 02-01 |
| DPS-API-020 | `DP_P_PULL` 01-02 | `DP_P_PULL` 02-02; `DP_C_PULL` 01-02, 02-02; `DP_P_PUSH` 01-02, 02-02; `DP_C_PUSH` 01-02, 02-02 |
| DPS-API-022 | `DP_P_PULL` 01-01 | `DP_C_PUSH` 03-01 |
| DPS-API-023 | `DP_P_PULL` 01-01 | `DP_C_PUSH` 03-01 |
| DPS-CB-002 | – | `DP_C_PULL` 04-01; `DP_C_PUSH` 04-01 |
| DPS-CB-003 | – | `DP_P_PULL` 04-01; `DP_P_PUSH` 04-01 |
| DPS-CB-004 | – | `DP_C_PULL` 03-01; `DP_P_PUSH` 03-01 |
| DPS-EXT-003 | `DP_P_HTTP_PULL` 01-01 | – |

## Open questions

- Whether Siglet `v0.1.7` with Rust SDK `0.1.3` targets signaling `v1.0-RC4`; check before relying on it.
- How Siglet maps handler errors to HTTP status codes in general. The TCK run shows HTTP 500 for an unsupported
  transfer type, a missing token on terminate/suspend, and a started notification with an invalid DataAddress.
- Control-plane registration (DPS-REG-*): not inspected.
- How the control plane sets `metadata.fileId` in the start message; not part of the pinned sources.
