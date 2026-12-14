#!/usr/bin/env bash
# Prints a JWT for testing the backend, signed exactly like the frontend signs it.
#
#   scripts/token.sh ADMIN
#   scripts/token.sh CUSTOMER 1      # customerId 1
#   scripts/token.sh COACH 3         # coachId 3
#   scripts/token.sh PUBLIC
#
# The secret comes from JWT_SECRET, or from JWT_SECRET= in the repo's .env.
set -euo pipefail

role="${1:?usage: token.sh ADMIN|COACH|CUSTOMER|PUBLIC|SYSTEM [id] [minutes]}"
id="${2:-}"
minutes="${3:-5}"

if [ -z "${JWT_SECRET:-}" ]; then
  env_file="$(cd "$(dirname "$0")/.." && pwd)/.env"
  if [ -f "$env_file" ]; then
    JWT_SECRET="$(sed -n 's/^JWT_SECRET=//p' "$env_file" | tail -n 1)"
  fi
fi
: "${JWT_SECRET:?set JWT_SECRET or add it to .env}"

if [ "$minutes" -gt 10 ]; then
  echo "token.sh: the backend rejects tokens living longer than 10 minutes" >&2
  exit 1
fi

b64url() { openssl base64 -A | tr '+/' '-_' | tr -d '='; }

now="$(date +%s)"
exp=$((now + minutes * 60))
extra=""
case "$role" in
  CUSTOMER) [ -n "$id" ] && extra=",\"customerId\":$id" ;;
  COACH) [ -n "$id" ] && extra=",\"coachId\":$id" ;;
esac

header='{"alg":"HS256","typ":"JWT"}'
payload="{\"iss\":\"coachbook-frontend\",\"aud\":\"coachbook-backend\",\"sub\":\"script:$role${id:+:$id}\",\"role\":\"$role\"$extra,\"iat\":$now,\"exp\":$exp}"

unsigned="$(printf '%s' "$header" | b64url).$(printf '%s' "$payload" | b64url)"
signature="$(printf '%s' "$unsigned" | openssl dgst -sha256 -hmac "$JWT_SECRET" -binary | b64url)"
printf '%s.%s\n' "$unsigned" "$signature"
