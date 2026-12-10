# Stand-in HTTP backend

All examples in this repository use the same synthetic HTTP backend as a stand-in for a real transfer technology. It
exists only to exercise the integration with an SDK or component; the integration is what an example demonstrates. When
building a data plane for an actual transfer technology, replace the stand-in with that technology.

This document defines the stand-in so that examples are comparable. It is a local
convention for development fixtures and does not add protocol requirements. Protocol rules are referenced by their IDs
in the [requirements map](requirements-map.md); the map and the sources it cites are authoritative.

## Profile

The stand-in implements the [HTTP Transfer Profile][http-profile] at the
[baseline profiles commit](../AGENTS.md#shared-baseline), as mapped in
[section 8.1 of the requirements map](requirements-map.md#81-http-profile). It uses these `profile` and `endpointType`
values (DPS-HTTP-001, DPS-HTTP-002):

| Direction | `profile` and `endpointType` value |
| --- | --- |
| Push | `https://w3id.org/dspace-sig/profile/http-push` |
| Pull | `https://w3id.org/dspace-sig/profile/http-pull` |

An example implements push, pull, or both:

- Examples built on an SDK SHOULD implement both directions in both roles (provider and consumer).
- An example MAY implement a single direction when its SDK or component supports only that direction (for example, a
  pull-only component). It does not advertise a `profile` value for a direction it does not implement (DPS-HTTP-001).

Each example documents the directions and roles it implements.

The stand-in does not use the optional Token Renewal and Access Token Claims profiles
([sections 8.2 and 8.3](requirements-map.md#82-token-renewal)). An example that adds them follows those sections and
documents it. The pinned TCK's HTTP-profile scenarios require Token Renewal, so examples without it fail them; see
[known TCK issue 6](../tck/scenario-map.md#known-tck-issues).

## Signaling mode

Only synchronous preparation and startup are used (DPS-STM-013):

- Consumer `/dataflows/prepare` returns HTTP 200 with state PREPARED (DPS-API-003).
- Provider `/dataflows/start` returns HTTP 200 with state STARTED (DPS-API-006).

The optional asynchronous mode (DPS-STM-011), with HTTP 202 responses and prepared/started callbacks, is not used. The data transfer itself still runs
after these responses, as described under [Transfer sequence](#transfer-sequence). Suspension and resumption are not
part of the stand-in.

## Endpoints

Each data plane exposes its stand-in endpoints relative to a configurable **transfer base URL**. The transfer base URL is
configured independently of the signaling base URL, although both MAY be served by the same server, and MUST be an
absolute HTTPS URL (DPS-HTTP-003) reachable by the counterparty data plane. Paths below are fixed; they do not contain data-flow identifiers.

| Endpoint | Exposed by | Method and path | Request | Success response |
| --- | --- | --- | --- | --- |
| Pull source | Provider, pull | `GET <transfer-base>/transfer/pull` | Empty body | HTTP 200, `Content-Type: application/json`, the [pull response body](#pull-response-body) |
| Push sink | Consumer, push | `POST <transfer-base>/transfer/push` | The [pull response body](#pull-response-body) as `application/json` | HTTP 200 with an empty body |

Rules for both endpoints:

- Clients treat any 2xx response as success, and any other status or an I/O failure as a transfer error.
- If the DataAddress carries a token, the client presents it as described in DPS-HTTP-005. An example that issues
  tokens MUST reject requests without a valid token (for example with HTTP 401) and documents how tokens are verified. Without `authorization`, the endpoints are unprotected; this is
  acceptable only for development and must be documented as a limitation.
- The push sink accepts any well-formed request body; it MAY verify that the body equals the pull response body for
  testing purposes.

Because paths are static, the endpoints cannot distinguish data flows on their own. Per-flow control, if needed, relies
on the access token. Examples document this limitation.

## Pull response body

The pull source returns exactly this JSON document, and the push provider sends exactly this document:

```json
{
  "source": "dps-stand-in-backend",
  "version": 1,
  "payload": "Synthetic stand-in payload"
}
```

- The document is serialized as UTF-8 without a byte-order mark. Its content, not its byte representation, is
  normative: compare transferred payloads as parsed JSON, not as raw bytes or checksums of differently formatted
  output.
- The response is complete and finite: one successful response is the entire transfer. There is no streaming,
  pagination, or partial content.
- The body is the same for every data flow and dataset. Dataset IDs do not select different data.
- Changes to this document increment `version` and must be applied to all examples.

## DataAddress

DataAddresses follow the HTTP profile (DPS-HTTP-002 to DPS-HTTP-008) and the referenced DSP DataAddress schema
(DPS-EXT-002 to DPS-EXT-004). A pull address, for example:

```json
{
  "@type": "DataAddress",
  "endpointType": "https://w3id.org/dspace-sig/profile/http-pull",
  "endpoint": "https://provider.example.com/transfer/pull",
  "endpointProperties": [
    { "@type": "EndpointProperty", "name": "authorization", "value": "<token>" },
    { "@type": "EndpointProperty", "name": "authType", "value": "bearer" }
  ]
}
```

- Pull: the provider returns the address in its STARTED response to `/dataflows/start` (DPS-HTTP-007), with
  `endpoint` set to its pull source URL.
- Push: the consumer returns the address in its PREPARED response to `/dataflows/prepare` (DPS-HTTP-008), with
  `endpoint` set to its push sink URL.
- `authorization` and `authType` are optional, as described in DPS-HTTP-005. An address without properties omits
  `endpointProperties` rather than sending an empty list or `null` (DPS-EXT-003).
- `endpoint` uses HTTPS, and a receiving data plane rejects an address that does not (DPS-HTTP-003, DPS-HTTP-004). Plain
  HTTP on loopback addresses is a development-only deviation from the profile; an example that allows it must make it
  an explicit opt-in and document it as non-conformant.
- The stand-in requires no `metadata` (DPS-HTTP-009) and assigns no meaning to `labels`.

## Transfer sequence

| Direction | Provider data plane | Consumer data plane |
| --- | --- | --- |
| Push | On `/dataflows/start`, returns STARTED, then POSTs the body to the consumer's push sink. After a 2xx response, reports COMPLETED to its control plane; otherwise reports an error. | On `/dataflows/prepare`, returns PREPARED with its push sink address. Accepts the POST, then is notified of completion through `/dataflows/:id/completed`. |
| Pull | On `/dataflows/start`, returns STARTED with its pull source address. Serves GET requests, then is notified of completion through `/dataflows/:id/completed`. | On `/dataflows/prepare`, returns PREPARED without an address. On `/dataflows/:id/started`, GETs the body from the received address and reads it completely. Then reports COMPLETED to its control plane; otherwise reports an error. |

Completion is reported with the completed callback (DPS-CB-004) by the role described in DPS-SEQ-004, and received
through `/dataflows/:id/completed` (DPS-API-019). Errors are reported with the errored callback (DPS-CB-005). Where an
SDK or component does not report completion itself, the example documents which part does.

A data flow terminated through `/dataflows/:id/terminate` before its transfer finished stops the transfer where
possible and reports no result (DPS-CON-004, DPS-API-017). A COMPLETED or TERMINATED flow does not change its state
(DPS-STM-008).

## Conformance of examples

Each example records in its README where it deviates from this document, and why. Deviations are limitations to fix,
not alternative conventions. Examples that only reference externally maintained code, such as the
[Siglet example](../examples/siglet-file-sharing/README.md), use that code's own backend; they record this as a
deviation too.

[http-profile]: https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/profiles/http.md
