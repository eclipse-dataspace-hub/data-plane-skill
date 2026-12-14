#!/bin/sh
# One-shot setup for the TCK run against Siglet: waits for Siglet and the mock OAuth server, obtains the TCK's
# token and writes /etc/tck/config.properties. Siglet sends no callbacks, so no control-plane registration exists.
set -eu

PARTICIPANT=tck-participant

wait_for() {
    i=0
    until curl -sf -o /dev/null "$1"; do
        i=$((i + 1))
        [ "$i" -lt 90 ] || { echo "Timed out waiting for $1" >&2; exit 1; }
        sleep 1
    done
}

wait_for http://oauth:8080/default/jwks
wait_for http://sut:8080/health

# The mock OAuth server maps this client to sub = participant context id, aud = siglet, scope = dplane-signaling.
token=$(curl -sSf -X POST http://oauth:8080/default/token \
    --data-urlencode grant_type=client_credentials \
    --data-urlencode client_id="$PARTICIPANT" \
    --data-urlencode client_secret=synthetic \
    --data-urlencode scope=dplane-signaling \
    | sed -n 's/.*"access_token" *: *"\([^"]*\)".*/\1/p')
[ -n "$token" ] || { echo "The OAuth server returned no access token" >&2; exit 1; }

umask 022
# The TCK acts as token-renewal data client with the DID did:web:tck%3A8083, derived from its callback address
# http://tck:8083. Siglet binds the refresh token to the flow's counterparty, so the counterparty id must equal it.
# Siglet serves the multi-participant routes of the Rust SDK: /api/v1/{participant_context_id}/dataflows/...
cat > /etc/tck/config.properties <<PROPERTIES
dataspacetck.dps.dataplane.url=http://sut:8081/api/v1/$PARTICIPANT
dataspacetck.dps.dataplane.authorization=Bearer $token
dataspacetck.dps.dataplane.provider.id=tck-provider
dataspacetck.dps.dataplane.counterparty.id=did:web:tck%3A8083
PROPERTIES

# The generic pull scenarios default to transferType "http-pull"; Siglet is configured with the HTTP profile's
# transfer type. Push scenarios keep their defaults because Siglet supports pull only.
for scenario in P_PULL_01_01 P_PULL_01_02 P_PULL_02_01 P_PULL_02_02 P_PULL_04_01 \
    C_PULL_01_01 C_PULL_01_02 C_PULL_02_01 C_PULL_02_02 C_PULL_03_01 C_PULL_04_01; do
    echo "DP_${scenario}_PROFILE=https://w3id.org/dspace-sig/profile/http-pull" >> /etc/tck/config.properties
done
echo "TCK configuration written"
