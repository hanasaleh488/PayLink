#!/usr/bin/env bash
# Deploys one version locally and goes back to the previous one if the health check fails.
# Usage: scripts/deploy.sh <image tag>
set -euo pipefail
cd "$(dirname "$0")/.."

NEW="${1:?Usage: scripts/deploy.sh <image tag>}"
STATE="${PAYLINK_STATE_DIR:-$HOME/.paylink}"
mkdir -p "$STATE"
OLD="$(cat "$STATE/current" 2>/dev/null || true)"

start() { TAG="$1" docker compose up -d --no-build --remove-orphans --wait --wait-timeout 240; }

echo "Deploying $NEW (running now: ${OLD:-nothing})"
if start "$NEW" && curl -fsS http://localhost:8080/actuator/health; then
    if [ -n "$OLD" ] && [ "$OLD" != "$NEW" ]; then echo "$OLD" > "$STATE/previous"; fi
    echo "$NEW" > "$STATE/current"
    echo; echo "Version $NEW is running."
    exit 0
fi

echo "Version $NEW is not healthy." >&2
TAG="$NEW" docker compose logs --tail 50 app >&2 || true
if [ -n "$OLD" ]; then
    echo "Going back to $OLD" >&2
    start "$OLD"
fi
exit 1
