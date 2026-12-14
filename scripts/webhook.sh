#!/usr/bin/env bash
# Sends a payment result to the backend exactly like mockpay does: same body, X-Timestamp and HMAC X-Signature.
#
#   scripts/webhook.sh mp_1a2b3c4d5e paid 350000              # a new event
#   scripts/webhook.sh mp_1a2b3c4d5e paid 350000 evt_demo1    # fixed event id: the second send changes nothing
#   scripts/webhook.sh mp_1a2b3c4d5e failed 350000
#   TIMESTAMP=$(( $(date +%s) - 600 )) scripts/webhook.sh mp_1a2b3c4d5e paid 350000    # too old: 401
#   SECRET=wrong-secret-wrong-secret-wrong-secret scripts/webhook.sh mp_1a2b3c4d5e paid 350000   # forged: 401
#
# The secret comes from SECRET, WEBHOOK_SECRET, or WEBHOOK_SECRET= in the repo's .env.
# WEBHOOK_URL changes the target (default http://localhost:8090/payment/webhook).
set -euo pipefail

usage="usage: webhook.sh PROVIDER_REF paid|failed AMOUNT [EVENT_ID]"
ref="${1:?$usage}"
result="${2:?$usage}"
amount="${3:?$usage}"
event_id="${4:-evt_script_$(openssl rand -hex 8)}"
url="${WEBHOOK_URL:-http://localhost:8090/payment/webhook}"

case "$result" in
  paid) type="payment.paid"; paid_at="\"$(date '+%Y-%m-%dT%H:%M:%S')\"" ;;
  failed) type="payment.failed"; paid_at="null" ;;
  *) echo "$usage" >&2; exit 1 ;;
esac

secret="${SECRET:-${WEBHOOK_SECRET:-}}"
if [ -z "$secret" ]; then
  env_file="$(cd "$(dirname "$0")/.." && pwd)/.env"
  if [ -f "$env_file" ]; then
    secret="$(sed -n 's/^WEBHOOK_SECRET=//p' "$env_file" | tail -n 1)"
  fi
fi
: "${secret:?set WEBHOOK_SECRET or add it to .env}"

timestamp="${TIMESTAMP:-$(date +%s)}"
body="{\"eventId\":\"$event_id\",\"type\":\"$type\",\"providerRef\":\"$ref\",\"amount\":$amount,\"paidAt\":$paid_at}"
signature="$(printf '%s.%s' "$timestamp" "$body" | openssl dgst -sha256 -hmac "$secret" -hex | sed 's/^.* //')"

echo "POST $url" >&2
echo "X-Timestamp: $timestamp" >&2
echo "X-Signature: $signature" >&2
echo "$body" >&2
curl -sS -X POST "$url" \
  -H "Content-Type: application/json" \
  -H "X-Timestamp: $timestamp" \
  -H "X-Signature: $signature" \
  --data-raw "$body" \
  -w '\nHTTP %{http_code}\n'
