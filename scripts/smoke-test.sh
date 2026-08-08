#!/usr/bin/env sh
# Smoke-test Spring Actuator health endpoints.
# Usage:
#   BASE_URL=http://localhost:8080 TIMEOUT_SECONDS=120 ./scripts/smoke-test.sh

set -eu

BASE_URL="${BASE_URL:-http://localhost:8080}"
TIMEOUT_SECONDS="${TIMEOUT_SECONDS:-90}"
INTERVAL_SECONDS="${INTERVAL_SECONDS:-3}"

elapsed=0
echo "Waiting for readiness at ${BASE_URL} (timeout ${TIMEOUT_SECONDS}s)..."

while [ "$elapsed" -lt "$TIMEOUT_SECONDS" ]; do
  if curl -sf "${BASE_URL}/actuator/health/readiness" >/dev/null 2>&1 \
    || wget -qO- "${BASE_URL}/actuator/health/readiness" >/dev/null 2>&1; then
    echo "Readiness OK"
    break
  fi
  sleep "$INTERVAL_SECONDS"
  elapsed=$((elapsed + INTERVAL_SECONDS))
done

if [ "$elapsed" -ge "$TIMEOUT_SECONDS" ]; then
  echo "ERROR: readiness not healthy within ${TIMEOUT_SECONDS}s" >&2
  exit 1
fi

failed=0
for path in /actuator/health /actuator/health/liveness /actuator/health/readiness; do
  url="${BASE_URL}${path}"
  echo "GET ${url}"
  if curl -sf "$url" >/dev/null 2>&1 || wget -qO- "$url" >/dev/null 2>&1; then
    echo "  OK ${path}"
  else
    echo "  FAIL ${path}" >&2
    failed=1
  fi
done

if [ "$failed" -ne 0 ]; then
  echo "Smoke tests failed" >&2
  exit 1
fi

echo "Smoke tests passed"
exit 0
