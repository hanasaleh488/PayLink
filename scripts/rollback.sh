#!/usr/bin/env bash
# Goes back to the version that ran before the last successful deployment.
set -euo pipefail
STATE="${PAYLINK_STATE_DIR:-$HOME/.paylink}"
PREVIOUS="$(cat "$STATE/previous" 2>/dev/null || true)"
if [ -z "$PREVIOUS" ]; then
    echo "There is no previous version." >&2
    exit 1
fi
exec "$(dirname "$0")/deploy.sh" "$PREVIOUS"
