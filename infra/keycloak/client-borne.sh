#!/usr/bin/env bash
# =============================================================================
# Use case 1 - Keycloak identity of the entrance scanners.
#
# Creates in the realm (idempotent, can be run again):
#   - the realm role "borne";
#   - the confidential client "borne" (client credentials only, service account on);
#   - the role "borne" given to the service account of that client.
# Then prints the client secret, to give to whoever runs the scanner
# (scanner/: export GYMFLOW_BORNE_SECRET=...). Never commit it. qrcode does not need it:
# it only checks the tokens with the realm public keys.
#
# Usage (from a machine that reaches Keycloak, e.g. the school network or vm-devops):
#   ./client-borne.sh https://172.31.252.177/auth        (self-signed certificate: INSECURE=1)
#   ./client-borne.sh http://localhost:8180/auth         (local Keycloak of the demo)
# The admin password is asked (or read from $KEYCLOAK_ADMIN_PASSWORD), never passed as an argument.
# Optional variables: REALM (default gymflow), CLIENT_ID (default borne), ROLE (default borne).
# Needs curl and python3 (or python).
# =============================================================================
set -euo pipefail

KC_URL="${1:?usage: $0 <keycloak URL, e.g. https://172.31.252.177/auth>}"
KC_URL="${KC_URL%/}"
REALM="${REALM:-gymflow}"
CLIENT_ID="${CLIENT_ID:-borne}"
ROLE="${ROLE:-borne}"
CURL=(curl -sS --fail-with-body)
[ "${INSECURE:-0}" = "1" ] && CURL+=(-k)
# First interpreter that really runs (on Windows "python3" can be a Microsoft Store shortcut)
PY=""
for candidat in python3 python; do
  if "$candidat" -c "pass" >/dev/null 2>&1; then PY="$candidat"; break; fi
done
[ -n "$PY" ] || { echo "python3 is required" >&2; exit 1; }

if [ -z "${KEYCLOAK_ADMIN_PASSWORD:-}" ]; then
  read -r -s -p "Keycloak admin password: " KEYCLOAK_ADMIN_PASSWORD; echo
fi

json() { "$PY" -c "import sys,json; d=json.load(sys.stdin); print($1)"; }

# Admin token (master realm, admin-cli). The password goes through stdin, not the command line.
TOKEN=$(printf 'grant_type=password&client_id=admin-cli&username=%s&password=%s' \
          "${KEYCLOAK_ADMIN_USER:-admin}" "$KEYCLOAK_ADMIN_PASSWORD" \
        | "${CURL[@]}" -X POST "$KC_URL/realms/master/protocol/openid-connect/token" --data-binary @- \
        | json "d['access_token']")
API="$KC_URL/admin/realms/$REALM"
AUTH=(-H "Authorization: Bearer $TOKEN")
JSON=(-H "Content-Type: application/json")

# 1. Realm role
if "${CURL[@]}" -o /dev/null "${AUTH[@]}" "$API/roles/$ROLE" 2>/dev/null; then
  echo "role '$ROLE': already there"
else
  "${CURL[@]}" "${AUTH[@]}" "${JSON[@]}" -X POST "$API/roles" \
    -d "{\"name\":\"$ROLE\",\"description\":\"Entrance scanner (use case 1)\"}"
  echo "role '$ROLE': created"
fi

# 2. Confidential client with a service account (client credentials grant only)
ID=$("${CURL[@]}" "${AUTH[@]}" "$API/clients?clientId=$CLIENT_ID" | json "d[0]['id'] if d else ''")
if [ -n "$ID" ]; then
  echo "client '$CLIENT_ID': already there"
else
  "${CURL[@]}" "${AUTH[@]}" "${JSON[@]}" -X POST "$API/clients" -d "{
      \"clientId\": \"$CLIENT_ID\",
      \"name\": \"Entrance scanners (use case 1)\",
      \"publicClient\": false,
      \"serviceAccountsEnabled\": true,
      \"standardFlowEnabled\": false,
      \"directAccessGrantsEnabled\": false,
      \"implicitFlowEnabled\": false
    }"
  ID=$("${CURL[@]}" "${AUTH[@]}" "$API/clients?clientId=$CLIENT_ID" | json "d[0]['id']")
  echo "client '$CLIENT_ID': created"
fi

# 3. Role given to the service account (adding it twice changes nothing)
USER_ID=$("${CURL[@]}" "${AUTH[@]}" "$API/clients/$ID/service-account-user" | json "d['id']")
ROLE_JSON=$("${CURL[@]}" "${AUTH[@]}" "$API/roles/$ROLE")
"${CURL[@]}" "${AUTH[@]}" "${JSON[@]}" -X POST "$API/users/$USER_ID/role-mappings/realm" -d "[$ROLE_JSON]"
echo "role '$ROLE' given to service-account-$CLIENT_ID"

# 4. Secret for the scanner
SECRET=$("${CURL[@]}" "${AUTH[@]}" "$API/clients/$ID/client-secret" | json "d['value']")
echo
echo "Client secret of '$CLIENT_ID' (for the scanner only, do not commit it):"
echo "  export GYMFLOW_BORNE_SECRET=$SECRET"
