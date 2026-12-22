#!/bin/bash
#   bash ci/parity.sh [stage...] [--lang go|all] [--allow-pin-drift]
# Stages: g2, g3, full, api. No stage means all of them, no --lang means every language.
# The document gate holds both documents at once and peaks near 2.5 GB.
set -euo pipefail
REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
exec node "$REPO/parity/run.mjs" "$@"
