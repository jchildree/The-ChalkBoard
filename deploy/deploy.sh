#!/usr/bin/env bash
set -euo pipefail

COMPOSE="${COMPOSE:-docker compose}"
HEALTH_URL="${HEALTH_URL:-http://localhost:8080/healthz}"
RETRIES="${RETRIES:-30}"

$COMPOSE pull || true
$COMPOSE up --build -d

for _ in $(seq 1 "$RETRIES"); do
  if curl -fsS "$HEALTH_URL" >/dev/null 2>&1; then
    echo "deploy healthy: $HEALTH_URL"
    exit 0
  fi
  sleep 2
done

echo "health check failed after $RETRIES tries; recent api logs:" >&2
$COMPOSE logs --tail 50 api >&2 || true
# ponytail: no image-tag rollback; operator inspects and redeploys the prior
# commit. Add tagged images + `compose up <prev>` if zero-touch rollback matters.
exit 1
