#!/bin/bash
# Every IANA zone as the Rust and Java ports read it here, against Node. Not in CI: a runner's zone data
# changes under it. Java must be compiled first (ci/java.sh).
set -euo pipefail
REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT="$REPO/parity/out"
mkdir -p "$OUT"
"$REPO/source/ts/node_modules/.bin/esbuild" "$REPO/parity/timezones-gate.src.ts" --bundle --platform=node \
  --format=esm --outfile="$OUT/.timezones-gate.mjs" --log-level=error
PARITY_REPO="$REPO" node "$OUT/.timezones-gate.mjs"
