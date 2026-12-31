#!/usr/bin/env bash
# End-to-end smoke check against a running AmiLingo backend (default port 8080).
#
# It verifies three things that unit tests cannot:
#   1. Spring Boot serves the built React bundles (/career-app/, /contest-app/);
#   2. the login guard rejects an anonymous request to a protected API with 401;
#   3. optionally, a real EMAIL_PWD login issues the access_token cookie and
#      /api/v1/users/me then returns 200 with that cookie.
#
# Usage:
#   ./scripts/smoke-test.sh                       # backend already running
#   BASE_URL=http://host:8080 ./scripts/smoke-test.sh
#   SMOKE_EMAIL=a@b.com SMOKE_PASSWORD=secret ./scripts/smoke-test.sh
#
# Requires curl. A full login may be interrupted by the device-trust check:
# in that case the server returns a challengeId and no cookie, which is
# reported as SKIP rather than as a failure (it needs an e-mail code).
set -uo pipefail

BASE_URL="${BASE_URL:-http://127.0.0.1:8080}"
BASE_URL="${BASE_URL%/}"
COOKIE_JAR="$(mktemp)"
LOGIN_BODY="$(mktemp)"
BODY_TMP="$(mktemp)"
trap 'rm -f "$COOKIE_JAR" "$LOGIN_BODY" "$BODY_TMP"' EXIT

pass=0
fail=0
skip=0

report() {
  local label="$1" expected="$2" actual="$3"
  if [ "$actual" = "$expected" ]; then
    printf 'PASS  %-52s (HTTP %s)\n' "$label" "$actual"
    pass=$((pass + 1))
  else
    printf 'FAIL  %-52s (expected %s, got %s)\n' "$label" "$expected" "$actual"
    fail=$((fail + 1))
  fi
}

status_code() {
  # Write the body to a real temp file: Windows curl returns exit 23 with
  # -o /dev/null, which would otherwise mask a valid HTTP status code.
  local code
  code="$(curl -sS -o "$BODY_TMP" -w '%{http_code}' --max-time 10 "$@" 2>/dev/null)" || true
  printf '%s' "${code:-000}"
}

# Wait for the backend to accept connections using curl's own retry (no sleep
# dependency, so the script also works in minimal Git Bash / CI shells).
ready="$(curl -sS -o "$BODY_TMP" -w '%{http_code}' --max-time 10 \
  --retry 30 --retry-delay 2 --retry-connrefused \
  "$BASE_URL/career-app/" 2>/dev/null)" || true
ready="${ready:-000}"
if [ "$ready" = "000" ]; then
  echo "FAIL  backend did not become reachable at $BASE_URL"
  exit 1
fi

echo "Smoke target: $BASE_URL"
echo "---"

report "React bundle: /career-app/" 200 "$(status_code "$BASE_URL/career-app/")"
report "React bundle: /contest-app/" 200 "$(status_code "$BASE_URL/contest-app/")"
report "Anonymous /api/v1/users/me is rejected" 401 "$(status_code "$BASE_URL/api/v1/users/me")"

if [ -n "${SMOKE_EMAIL:-}" ] && [ -n "${SMOKE_PASSWORD:-}" ]; then
  # One request only: @RateLimit guards the login endpoint.
  login_code="$(curl -sS -o "$LOGIN_BODY" -w '%{http_code}' --max-time 10 \
    -c "$COOKIE_JAR" \
    -H 'Content-Type: application/json' \
    -X POST "$BASE_URL/api/v1/auth/portal/login" \
    -d "{\"loginType\":\"EMAIL_PWD\",\"credential\":{\"email\":\"$SMOKE_EMAIL\",\"password\":\"$SMOKE_PASSWORD\",\"deviceId\":\"smoke-device\"}}" \
    2>/dev/null || echo 000)"
  report "POST /api/v1/auth/portal/login" 200 "$login_code"

  if grep -q 'access_token' "$COOKIE_JAR" 2>/dev/null; then
    report "Authenticated /api/v1/users/me" 200 \
      "$(status_code -b "$COOKIE_JAR" "$BASE_URL/api/v1/users/me")"
  elif grep -q 'challengeId' "$LOGIN_BODY" 2>/dev/null; then
    printf 'SKIP  %-52s (device-trust challenge needs an e-mail code)\n' "Authenticated /api/v1/users/me"
    skip=$((skip + 1))
  else
    printf 'FAIL  %-52s (no access_token cookie and no challengeId)\n' "Login issued a session"
    fail=$((fail + 1))
  fi
else
  printf 'SKIP  %-52s (set SMOKE_EMAIL and SMOKE_PASSWORD)\n' "Full login + authenticated /me"
  skip=$((skip + 1))
fi

echo "---"
echo "PASS=$pass FAIL=$fail SKIP=$skip"
[ "$fail" -eq 0 ]
