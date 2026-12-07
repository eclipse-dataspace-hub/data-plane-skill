# Stand-in HTTP backend

All examples in this repository use the same synthetic HTTP backend as a stand-in for a real transfer technology. It
exists only to exercise the integration with an SDK or component; the integration is what an example demonstrates. When
building a data plane for an actual transfer technology, replace the stand-in with that technology.

This document defines the stand-in so that examples are comparable and their tests interchangeable. It is a local
convention for development fixtures. It does not add protocol requirements; where it restates the
[HTTP Transfer Profile][http-profile] or the signaling specification, those sources are authoritative.

## Profile

The stand-in implements the [HTTP Transfer Profile][http-profile] at the
[baseline profiles commit](../AGENTS.md#shared-baseline):

| Direction | `profile` and `endpointType` value |
| --- | --- |
| Push | `https://w3id.org/dspace-sig/profile/http-push` |
| Pull | `https://w3id.org/dspace-sig/profile/http-pull` |

An example implements push, pull, or both:

- Examples built on an SDK SHOULD implement both directions in both roles (provider and consumer).
- An example MAY implement a single direction when its SDK or component supports only that direction (for example, a
  pull-only component). It MUST NOT advertise a `profile` value for a direction it does not implement.

Each example documents the directions and roles it implements.

## Signaling mode

Only synchronous preparation and startup are used:

- Consumer `/dataflows/prepare` finishes within the request and returns HTTP 200 with state PREPARED.
- Provider `/dataflows/start` finishes within the request and returns HTTP 200 with state STARTED.

No asynchronous HTTP 202 responses and no prepared/started callbacks are used. The data transfer itself still runs
after these responses, as described under [Transfer sequence](#transfer-sequence). Suspension and resumption are not
part of the stand-in.

## Endpoints

Each data plane exposes its stand-in endpoints relative to a configurable **transfer base URL**. The transfer base URL is
configured independently of the signaling base URL, although both MAY be served by the same server, and MUST be an
absolute URL reachable by the counterparty data plane. Paths below are fixed; they do not contain data-flow identifiers.

| Endpoint | Exposed by | Method and path | Request | Success response |
| --- | --- | --- | --- | --- |
| Pull source | Provider, pull | `GET <transfer-base>/transfer/pull` | Empty body | HTTP 200, `Content-Type: application/json`, the [pull response body](#pull-response-body) |
| Push sink | Consumer, push | `POST <transfer-base>/transfer/push` | The [pull response body](#pull-response-body) as `application/json` | HTTP 200 with an empty body |

Rules for both endpoints:

- Clients treat any 2xx response as success, and any other status or an I/O failure as a transfer error.
- If the DataAddress carries `authorization` with `authType` `bearer`, the client presents the token in the HTTP
  `Authorization` header. An example that issues such tokens MUST reject requests without a valid token (for example
  with HTTP 401) and documents how tokens are verified. Without `authorization`, the endpoints are unprotected; this is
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
  normative: tests compare parsed JSON, not raw bytes or checksums of differently formatted output.
- The response is complete and finite: one successful response is the entire transfer. There is no streaming,
  pagination, or partial content.
- The body is the same for every data flow and dataset. Dataset IDs do not select different data.
- Changes to this document increment `version` and must be applied to all examples.

## DataAddress

DataAddresses follow the [HTTP Transfer Profile][http-profile] and the referenced DSP DataAddress schema:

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

- Pull: the provider returns this address in its STARTED response to `/dataflows/start`, with `endpoint` set to its
  pull source URL.
- Push: the consumer returns this address in its PREPARED response to `/dataflows/prepare`, with `endpointType`
  `https://w3id.org/dspace-sig/profile/http-push` and `endpoint` set to its push sink URL.
- `authorization` and `authType` are optional and appear together.
- `endpoint` MUST use HTTPS, and a receiving data plane MUST reject a DataAddress whose `endpoint` does not. Plain HTTP
  on loopback addresses is a development-only deviation from the profile; an example that allows it must make it an
  explicit opt-in and document it as non-conformant.
- The stand-in requires no `metadata` and assigns no meaning to `labels`.

## Transfer sequence

| Direction | Provider data plane | Consumer data plane |
| --- | --- | --- |
| Push | On `/dataflows/start`, returns STARTED, then POSTs the body to the consumer's push sink. After a 2xx response, reports COMPLETED to its control plane; otherwise reports an error. | On `/dataflows/prepare`, returns PREPARED with its push sink address. Accepts the POST, then is notified of completion through `/dataflows/:id/completed`. |
| Pull | On `/dataflows/start`, returns STARTED with its pull source address. Serves GET requests, then is notified of completion through `/dataflows/:id/completed`. | On `/dataflows/prepare`, returns PREPARED without an address. On `/dataflows/:id/started`, GETs the body from the received address and reads it completely. Then reports COMPLETED to its control plane; otherwise reports an error. |

Completion and error reporting use the control-plane callbacks defined by the signaling specification. Where an SDK or
component does not report completion itself, the example documents which part does.

## Conformance of examples

Each example records in its README where it deviates from this document, and why. Deviations are limitations to fix,
not alternative conventions. Examples that only reference externally maintained code, such as the
[Siglet example](../examples/siglet-file-sharing/README.md), use that code's own backend; they record this as a
deviation too.

[http-profile]: https://github.com/eclipse-dataplane-signaling/profiles/blob/cec9098523cdb1e955d848aa299e6b0d26bb57bb/specifications/profiles/http.md
