# TCK scenario map

This map relates the 28 data-plane scenarios of the pinned
[DPS TCK `v1.3.3`](https://github.com/eclipse-dataspacetck/dps-tck/tree/v1.3.3) to the requirement IDs of the
[requirements map](../docs/requirements-map.md). Use it to interpret the results of your own TCK run: which
obligations a passed scenario gives evidence for, what a failure can mean, and which obligations need other evidence.
It is derived from the TCK source only and applies to every implementation. Update it together with an approved TCK
baseline upgrade.

A scenario gives evidence only for what the TCK actually asserts. The [mechanics](#how-the-tck-exercises-a-data-plane)
below apply to all scenarios; the per-scenario tables list only the obligations each scenario adds. Obligations listed
under [Not exercised](#not-exercised) need local tests or must be recorded as gaps.

Source abbreviations, all at tag `v1.3.3`:
[pipeline](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/system/pipeline/DataPlaneSignalingPipeline.java)
(test steps and assertions),
[client](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/system/client/http/HttpDataPlaneClient.java)
(HTTP requests to the data plane), and
[launcher](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/system/DpsSystemLauncher.java)
(configuration).

## How the TCK exercises a data plane

- **Role.** The TCK acts as the data plane's control plane, and in the HTTP-profile scenarios also as the data client.
  It sends signaling requests to `dataspacetck.dps.dataplane.url` + `/dataflows/...` (DPS-MSG-002).
- **Messages.** Prepare and start messages carry `messageId`, `participantId`, `counterPartyId`, `dataspaceContext`,
  `dataFlowId`, `agreementId`, `datasetId`, `profile` and an empty `claims` object; other messages carry a
  `messageId` ([client](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/system/client/http/HttpDataPlaneClient.java#L62-L103)).
  Accepting them is evidence for DPS-MSG-003 to DPS-MSG-011 and DPS-API-012/017/021, but the TCK sends no
  invalid messages.
- **Responses.** Any 2xx status is accepted; non-2xx fails the scenario
  ([client `post`](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/system/client/http/HttpDataPlaneClient.java#L271-L283)).
  For prepare, start and resume, the TCK asserts `dataFlowId` and the `state` in the response body. It does not
  distinguish HTTP 200 from 202 and does not check the `Location` header.
- **State.** The TCK polls `GET /dataflows/{id}/status` until the expected state is reached
  ([pipeline](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/system/pipeline/DataPlaneSignalingPipeline.java#L448-L455)),
  so every scenario depends on DPS-API-024 and DPS-MSG-019.
- **Callbacks.** The TCK accepts callbacks at `/transfers/{id}/dataflow/prepared`, `.../started` and
  `.../completed` on its callback address, validates the body against the DataFlowStatusMessage schema (DPS-MSG-014
  to DPS-MSG-016), and answers HTTP 200
  ([pipeline](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/system/pipeline/DataPlaneSignalingPipeline.java#L274-L291)).
  It does not check that the path ID equals the flow's `dataFlowId` (DPS-CB-001), nor the callback's authorization.
  Other callback paths, such as `errored`, get HTTP 404. How the data plane learns the callback address
  (registration) is implementation-specific and not tested.
- **Synchronous and asynchronous variants.** The request is identical in both
  ([client](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/system/client/http/HttpDataPlaneClient.java#L62-L103)):
  only the expected response state differs (PREPARED/STARTED versus PREPARING/STARTING). A data plane passes both
  only if something in the request, such as the `profile`, selects the behavior.
- **Authorization.** Every request carries the configured `dataspacetck.dps.dataplane.authorization` header
  unchanged. No authorization profile is tested.
- **Parameters.** Each scenario has `AGREEMENTID`, `DATASETID` and `PROFILE` parameters, keyed by the test method,
  for example `DP_P_PULL_01_01_PROFILE`. Defaults: random UUIDs, and profile `http-pull` or `http-push` for the base
  scenarios and `https://w3id.org/dspace-sig/profile/http-pull` for the HTTP-profile scenarios. Setting a profile that
  the data plane supports is configuration, not weakening; record it with the result.

## Scenarios

The "Requirements" column lists obligations the scenario asserts in addition to the mechanics above. "Notes" lists
TCK behavior that commonly explains failures; see also [Known TCK issues](#known-tck-issues).

### `DP_P_PULL`: provider, pull ([source](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/verification/dataplane/pull/DataPlaneProviderSignalingPullTest.java))

| Scenario | Steps | Requirements | Notes |
| --- | --- | --- | --- |
| 01-01 | start (no DataAddress), expect STARTED with a non-null DataAddress; send completed; expect COMPLETED | DPS-API-005, DPS-API-007, DPS-STM-003, DPS-STM-012, DPS-SEQ-004 (address present, content not checked), DPS-API-022, DPS-API-023, DPS-STM-005 | Profile defaults to `http-pull`. |
| 01-02 | start; terminate; expect TERMINATED | DPS-API-005, DPS-API-007, DPS-API-020, DPS-STM-006 | |
| 02-01 | start; suspend, expect SUSPENDED; resume, expect STARTED in the response and status | DPS-API-016, DPS-API-018, DPS-STM-004, DPS-SEQ-007 | No data access is checked while suspended. |
| 02-02 | start; suspend; terminate; expect TERMINATED | DPS-API-016, DPS-API-020, DPS-STM-004, DPS-STM-006 | Terminate follows a suspension. |
| 04-01 | start, expect STARTING; expect a `started` callback; expect STARTED | DPS-API-006 (state only), DPS-STM-010, DPS-SEQ-006, DPS-CB-003 | Requires asynchronous startup for the configured profile. |

### `DP_C_PULL`: consumer, pull ([source](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/verification/dataplane/pull/DataPlaneConsumerSignalingPullTest.java))

| Scenario | Steps | Requirements | Notes |
| --- | --- | --- | --- |
| 01-01 | prepare, expect PREPARED without DataAddress; started notification without DataAddress; expect STARTED | DPS-API-001, DPS-API-003, DPS-STM-002, DPS-STM-012, DPS-API-011 | The started notification carries no pull source; see [issue 2](#known-tck-issues). |
| 01-02 | prepare; started (no DataAddress); terminate; expect TERMINATED | DPS-API-001, DPS-API-011, DPS-API-020, DPS-STM-006 | |
| 02-01 | prepare; started (no DataAddress); suspend; resume, expect STARTED | DPS-API-011, DPS-API-016, DPS-API-018, DPS-STM-004, DPS-SEQ-007 | |
| 02-02 | prepare; started (no DataAddress); suspend; terminate | DPS-API-011, DPS-API-016, DPS-API-020, DPS-STM-004, DPS-STM-006 | |
| 03-01 | prepare; started (no DataAddress); expect a `completed` callback | DPS-CB-004, DPS-SEQ-005 | The consumer must complete on its own, without a source address; see [issue 2](#known-tck-issues). |
| 04-01 | prepare, expect PREPARING; expect a `prepared` callback; expect PREPARED | DPS-API-002 (state only), DPS-STM-010, DPS-SEQ-006, DPS-CB-002 | Requires asynchronous preparation for the configured profile. |

### `DP_P_PUSH`: provider, push ([source](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/verification/dataplane/push/DataPlaneProviderSignalingPushTest.java))

All start messages carry the TCK's fixed destination DataAddress; see [issue 1](#known-tck-issues).

| Scenario | Steps | Requirements | Notes |
| --- | --- | --- | --- |
| 01-01 | start with DataAddress, expect STARTED without DataAddress | DPS-API-005, DPS-API-007, DPS-API-009, DPS-SEQ-003 | Data actually sent to the destination is not checked. |
| 01-02 | start with DataAddress; terminate; expect TERMINATED | DPS-API-020, DPS-STM-006 | |
| 02-01 | start with DataAddress; suspend; resume, expect STARTED | DPS-API-016, DPS-API-018, DPS-STM-004, DPS-SEQ-007 | |
| 02-02 | start with DataAddress; suspend; terminate | DPS-API-016, DPS-API-020, DPS-STM-004, DPS-STM-006 | |
| 03-01 | start with DataAddress; expect a `completed` callback | DPS-CB-004, DPS-SEQ-005 | The data plane must complete the push on its own; the TCK does not trigger it. |
| 04-01 | start with DataAddress, expect STARTING; expect a `started` callback | DPS-API-006 (state only), DPS-STM-010, DPS-SEQ-006, DPS-CB-003 | Requires asynchronous startup. |

### `DP_C_PUSH`: consumer, push ([source](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/verification/dataplane/push/DataPlaneConsumerSignalingPushTest.java))

| Scenario | Steps | Requirements | Notes |
| --- | --- | --- | --- |
| 01-01 | prepare, expect PREPARED with a non-null DataAddress; started notification (no DataAddress); expect STARTED | DPS-API-001, DPS-API-003, DPS-SEQ-002 (address present, content not checked), DPS-API-011, DPS-API-014 | No data is pushed by the TCK. |
| 01-02 | prepare; started; terminate; expect TERMINATED | DPS-API-020, DPS-STM-006 | |
| 02-01 | prepare; started; suspend; resume, expect STARTED | DPS-API-016, DPS-API-018, DPS-STM-004, DPS-SEQ-007 | |
| 02-02 | prepare; started; suspend; terminate | DPS-API-016, DPS-API-020, DPS-STM-004, DPS-STM-006 | |
| 03-01 | prepare; started; completed notification; expect COMPLETED | DPS-API-022, DPS-API-023, DPS-STM-005 | |
| 04-01 | prepare, expect PREPARING; expect a `prepared` callback; expect PREPARED | DPS-API-002 (state only), DPS-STM-010, DPS-SEQ-006, DPS-CB-002 | The callback's DataAddress is not checked. |

### `DP_P_HTTP_PULL`: provider, HTTP profile pull ([source](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/verification/dataplane/http/pull/DataPlaneProviderSignalingHttpPullTest.java))

These scenarios check rules of the HTTP and Token Renewal profiles, which the requirements map does not map. Record
them in a ledger as profile evidence, alongside the signaling obligations listed here.

| Scenario | Steps | Requirements | Notes |
| --- | --- | --- | --- |
| 01-01 | start; expect a DataAddress with endpointType `https://w3id.org/dspace-sig/profile/http-pull`, an `http(s)` endpoint, `authType=bearer`, `authorization`, `refreshToken`, numeric `expiresIn` and an `http(s)` `refreshEndpoint`; renew the token at `refreshEndpoint` and expect a new access token | DPS-API-005, DPS-API-007, DPS-SEQ-004, DPS-EXT-003 | HTTP profile; Token Renewal profile. The TCK authenticates the renewal as `did:web` of its callback address; see [issue 4](#known-tck-issues). |
| 02-01 | start; renew with an unknown refresh token, expect rejection (any non-2xx) | DPS-API-005, DPS-API-007 | Token Renewal profile. |
| 02-02 | start; renew with a client token for the wrong audience, expect rejection (any non-2xx) | DPS-API-005, DPS-API-007 | Token Renewal profile. |

### `DP_C_HTTP_PULL`: consumer, HTTP profile pull ([source](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/verification/dataplane/http/pull/DataPlaneConsumerSignalingHttpPullTest.java))

| Scenario | Steps | Requirements | Notes |
| --- | --- | --- | --- |
| 01-01 | prepare; started notification with a renewable http-pull DataAddress; expect STARTED | DPS-API-001, DPS-API-003, DPS-API-011, DPS-SEQ-004 | HTTP and Token Renewal profiles. |
| 02-01 | prepare; started notification with an http-pull DataAddress without renewal properties, expect rejection (any non-2xx) | DPS-API-011 | Token Renewal profile. The expected status code is not checked. |

## Known TCK issues

These behaviors of TCK `v1.3.3` commonly cause failures that are not, or not only, implementation defects. Classify
such a failure as a TCK/specification conflict in your recorded result and explain it; do not add behavior only to
pass the scenario.

1. **Provider push destination.** `DP_P_PUSH` sends the DataAddress `{"endpointType":
   "https://w3id.org/idsa/v4.1/HTTP", "endpoint": <TCK callback address>}`, hardcoded
   ([pipeline](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/system/pipeline/DataPlaneSignalingPipeline.java#L249-L252)).
   It has no `@type` (DPS-EXT-002) and does not use the HTTP profile's endpoint type
   `https://w3id.org/dspace-sig/profile/http-push`. Only the `profile` is configurable. HTTP push scenarios do not
   exist; see [dps-tck#51](https://github.com/eclipse-dataspacetck/dps-tck/issues/51).
2. **Pull without source address.** The base `DP_C_PULL` scenarios send the started notification without a
   DataAddress, although DPS-SEQ-004 has the consumer receive the provider's address there. `DP_C_PULL` 03-01 then
   expects the consumer to complete the transfer. What a consumer transfers without a source is undefined.
3. **Short profile names.** The base scenarios default to profile `http-pull` and `http-push`, not the HTTP profile's
   URIs. A data plane that only knows profile URIs rejects them; set the scenarios' `PROFILE` parameters to a profile
   the data plane supports.
4. **Token renewal identity.** The TCK signs renewal requests as `did:web` derived from its callback address (for
   `http://tck:8083`: `did:web:tck%3A8083`) and publishes the DID document over plain HTTP
   ([launcher](https://github.com/eclipse-dataspacetck/dps-tck/blob/v1.3.3/dps-tck/src/main/java/org/eclipse/dataspacetck/dps/system/DpsSystemLauncher.java#L145-L158)).
   A data plane that binds the refresh token to the flow's counterparty needs
   `dataspacetck.dps.dataplane.counterparty.id` set to that DID, and must be able to resolve it over HTTP.
5. **Lenient checks.** The TCK sends `http://` callback addresses and accepts `http://` endpoints, and accepts any
   non-2xx status as a rejection. Passing therefore says nothing about HTTPS (DPS-MSG-001) or specific error codes.

## Not exercised

No scenario gives evidence for these obligations; cover them with local tests or record them as gaps:

- Error handling: duplicate `dataFlowId` (DPS-API-008), DataAddress on pull start (DPS-API-010), DataAddress on a push
  started notification (DPS-API-013, rejection side), invalid messages, unknown flows, and specific 4xx codes.
- HTTP status codes and headers: 200 versus 202 and `Location` (DPS-API-002/003/006/007), HTTPS (DPS-MSG-001).
- Terminal states: no transitions after COMPLETED or TERMINATED (DPS-STM-007); synchronous other transitions
  (DPS-STM-011).
- Callbacks: path ID (DPS-CB-001), `errored` (DPS-CB-005 to DPS-CB-007), agreement retrieval (DPS-CB-009/010).
- Suspension semantics: no data while SUSPENDED and resumption order (DPS-SEQ-008 to DPS-SEQ-011).
- Optional message fields `labels` and `metadata` (DPS-MSG-012/013), and the uniqueness of `messageId`.
- DataAddress serialization (DPS-EXT-001/002/004), and DataAddress content beyond presence in the base scenarios.
- Registration (DPS-REG-*) and authorization profiles (DPS-OAUTH-*).
- Actual data transfer: the TCK never reads pulled data or receives pushed data.
