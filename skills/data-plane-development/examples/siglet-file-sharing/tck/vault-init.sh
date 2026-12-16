#!/bin/sh
# One-shot provisioning of the dev-mode Vault before Siglet starts: Siglet reads its access-token signing key
# (transit key "signing-siglet", Ed25519) during startup. Synthetic local fixture only.
set -eu
VAULT=http://vault:8200
TOKEN=synthetic-vault-root-token

i=0
until curl -sf -o /dev/null "$VAULT/v1/sys/health"; do
    i=$((i + 1))
    [ "$i" -lt 60 ] || { echo "Timed out waiting for Vault" >&2; exit 1; }
    sleep 1
done

curl -sSf -o /dev/null -X POST "$VAULT/v1/sys/mounts/transit" -H "X-Vault-Token: $TOKEN" -d '{"type":"transit"}'
curl -sSf -o /dev/null -X POST "$VAULT/v1/transit/keys/signing-siglet" -H "X-Vault-Token: $TOKEN" -d '{"type":"ed25519"}'
echo "Vault provisioned"
