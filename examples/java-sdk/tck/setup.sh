#!/bin/sh
# One-shot setup for the TCK run of the Java SDK example: waits for the SUT and the mock OAuth server,
# registers the TCK as control plane, obtains the TCK's token and writes /etc/tck/config.properties.
# Runs inside the compose network; the OAuth server shares the SUT's network namespace (host "sut").
set -eu

wait_for() {
    i=0
    until curl -sf -o /dev/null "$1"; do
        i=$((i + 1))
        [ "$i" -lt 90 ] || { echo "Timed out waiting for $1" >&2; exit 1; }
        sleep 1
    done
}

wait_for http://sut:8080/default/jwks
wait_for http://sut:8888/api/transfer/pull

# Java SDK registration endpoint (not defined by the specification). The SDK routes callbacks to
# <endpoint>/transfers/... and obtains their tokens from tokenEndpoint, as seen from the SUT.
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

# The token's sub (= client_id) must equal the registered controlplaneId. The mock server sets aud to the requested
# scope, which must be the data plane ID, and iss to the issuer URL as requested (http://sut:8080/default).
token=$(curl -sSf -X POST http://sut:8080/default/token \
    --data-urlencode grant_type=client_credentials \
    --data-urlencode client_id=tck-control-plane \
    --data-urlencode client_secret=synthetic \
    --data-urlencode scope=workshop-test-dataplane \
    | sed -n 's/.*"access_token" *: *"\([^"]*\)".*/\1/p')
[ -n "$token" ] || { echo "The OAuth server returned no access token" >&2; exit 1; }

umask 022
cat > /etc/tck/config.properties <<PROPERTIES
dataspacetck.dps.dataplane.url=http://sut:8888/api/v1
dataspacetck.dps.dataplane.authorization=Bearer $token
dataspacetck.dps.dataplane.provider.id=workshop-test-dataplane
dataspacetck.dps.dataplane.counterparty.id=tck-counterparty
PROPERTIES

# The generic scenarios default to the profiles "http-pull" and "http-push"; the example accepts only the HTTP
# profile's URIs, which it advertises in its registration.
for scenario in P_PULL_01_01 P_PULL_01_02 P_PULL_02_01 P_PULL_02_02 P_PULL_04_01 \
    C_PULL_01_01 C_PULL_01_02 C_PULL_02_01 C_PULL_02_02 C_PULL_03_01 C_PULL_04_01; do
    echo "DP_${scenario}_PROFILE=https://w3id.org/dspace-sig/profile/http-pull" >> /etc/tck/config.properties
done
for scenario in P_PUSH_01_01 P_PUSH_01_02 P_PUSH_02_01 P_PUSH_02_02 P_PUSH_03_01 P_PUSH_04_01 \
    C_PUSH_01_01 C_PUSH_01_02 C_PUSH_02_01 C_PUSH_02_02 C_PUSH_03_01 C_PUSH_04_01; do
    echo "DP_${scenario}_PROFILE=https://w3id.org/dspace-sig/profile/http-push" >> /etc/tck/config.properties
done
echo "TCK configuration written"
