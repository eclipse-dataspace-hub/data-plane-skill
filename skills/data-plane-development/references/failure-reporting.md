# Failure reporting

Exit codes, diagnostic labels and log formats depend on the deployment and may have to follow existing application
or organizational policies. Follow any such conventions given in your instructions. Without them, apply these
defaults:

- **Clear, concise messages:** state what failed and why, with the relevant identifier (configuration key, data flow
  ID, URL), for example `TLS requires dataplane.tls.keystore.password when dataplane.tls.keystore.path is set`.
- **Propagate, do not hide:** invalid configuration fails startup instead of falling back to a guessed default, and
  invalid requests are rejected with the protocol-defined error response instead of a success response. Scripts
  exit nonzero when a step they run fails.
- **Log what cannot be returned:** failures in background work, such as transfers or callbacks, have no caller to
  report to. Log them with the data flow ID and the cause. Where the protocol defines a way to report them, such as
  an errored callback or a terminated flow, use it as well.
- **No sensitive data:** never include credentials, tokens or transfer payloads in messages or logs.
