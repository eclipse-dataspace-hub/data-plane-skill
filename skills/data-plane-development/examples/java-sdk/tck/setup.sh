#!/bin/sh
# One-shot setup for the TCK run of the Java SDK example: waits for the SUT and the mock OAuth server,
# registers the TCK as control plane, obtains the TCK's token and writes /etc/tck/config.properties.
# Runs inside the compose network; the OAuth server shares the SUT's network namespace (host "sut").
# Compose starts the TCK only if this script exits 0. Every step fails the script (set -e, curl -f), so a failed
# step shows up in build/reports/tck/setup.log instead of as failing scenarios.
set -eu

# Polls a URL once per second until it answers with 2xx; gives up after 90 attempts.

wait_for() {
    i=0
    until curl -sf -o /dev/null "$1"; do
        i=$((i + 1))
        [ "$i" -lt 90 ] || { echo "Timed out waiting for $1" >&2; exit 1; }
        sleep 1
    done
}

# Compose starts containers in dependency order but does not wait until they are ready. The OAuth server must
# answer before a token can be requested below, and the SUT needs its JWKS to verify the TCK's token.
wait_for http://sut:8080/default/jwks
# The example has no health endpoint. The unauthenticated stand-in pull endpoint shows that the SUT's HTTP server is
# up; it does not show OAuth readiness, which the registration and the TCK's first request then rely on.
wait_for http://sut:8888/api/transfer/pull

# Registers the TCK as control plane through the Java SDK's registration endpoint (not defined by the
# specification). The SDK accepts signaling only from registered control planes and keeps registrations in memory.
# - controlplaneId: must equal the sub of the TCK's token (see below).
# - endpoint: the TCK's callback server; the SDK sends callbacks to <endpoint>/transfers/...
# - authorization: the credentials the SUT uses to obtain tokens for its callbacks, with addresses as seen from the
#   SUT (loopback, because the OAuth server shares its network namespace). The mock server accepts any secret.
curl -sSf -o /dev/null -X PUT http://sut:8888/api/v1/controlplanes/ \
    -H 'Content-Type: application/json' -d '{
        "controlplaneId": "tck-control-plane",
        "endpoint": "http://tck:8083",
        "authorization": {
            "type": "oauth2_client_credentials",
            "tokenEndpoint": "http://localhost:8080/default/token",
            "clientId": "workshop-test-dataplane",
            "clientSecret": "synthetic-local-secret",
            "jwksUri": "http://localhost:8080/default/jwks"
        }
    }'

# Obtains the token the TCK sends: the TCK fetches no tokens itself, it sends the configured Authorization value
# unchanged on every signaling request. The SUT verifies the token against its JWKS and requires:
# - sub = the registered controlplaneId; the mock server sets sub to the requested client_id.
# - aud containing the data plane ID (DATAPLANE_ID); the mock server sets aud to the requested scope.
# - iss = DATAPLANE_OAUTH2_ISSUER; the mock server derives iss from the requested URL (http://sut:8080/default).
# The token is valid for one hour; a suite run takes about 30 seconds.
token=$(curl -sSf -X POST http://sut:8080/default/token \
    --data-urlencode grant_type=client_credentials \
    --data-urlencode client_id=tck-control-plane \
    --data-urlencode client_secret=synthetic \
    --data-urlencode scope=workshop-test-dataplane \
    | sed -n 's/.*"access_token" *: *"\([^"]*\)".*/\1/p')
[ -n "$token" ] || { echo "The OAuth server returned no access token" >&2; exit 1; }

# The TCK runs as UID 10100 and mounts the volume read-only, so the file must be world-readable.
# - dataplane.url: SUT host, DATAPLANE_API_PORT, DATAPLANE_API_PATH and /v1, where the SDK controllers are mounted;
#   the TCK appends /dataflows/...
# - dataplane.authorization: the complete Authorization header value.
# - provider.id and counterparty.id: sent as participantId and counterPartyId; the example does not check them.
# The shared compose file sets the test package, listener and callback address as environment variables, which
# take precedence over this file.
umask 022
cat > /etc/tck/config.properties <<PROPERTIES
dataspacetck.dps.dataplane.url=http://sut:8888/api/v1
dataspacetck.dps.dataplane.authorization=Bearer $token
dataspacetck.dps.dataplane.provider.id=workshop-test-dataplane
dataspacetck.dps.dataplane.counterparty.id=tck-counterparty
PROPERTIES

# The generic scenarios default to the profiles "http-pull" and "http-push"; the example accepts only the HTTP
# profile's URIs, which it advertises in its registration (known TCK issue 3 in tck/scenario-map.md).
for scenario in P_PULL_01_01 P_PULL_01_02 P_PULL_02_01 P_PULL_02_02 P_PULL_04_01 \
    C_PULL_01_01 C_PULL_01_02 C_PULL_02_01 C_PULL_02_02 C_PULL_03_01 C_PULL_04_01; do
    echo "DP_${scenario}_PROFILE=https://w3id.org/dspace-sig/profile/http-pull" >> /etc/tck/config.properties
done
for scenario in P_PUSH_01_01 P_PUSH_01_02 P_PUSH_02_01 P_PUSH_02_02 P_PUSH_03_01 P_PUSH_04_01 \
    C_PUSH_01_01 C_PUSH_01_02 C_PUSH_02_01 C_PUSH_02_02 C_PUSH_03_01 C_PUSH_04_01; do
    echo "DP_${scenario}_PROFILE=https://w3id.org/dspace-sig/profile/http-push" >> /etc/tck/config.properties
done
echo "TCK configuration written"
