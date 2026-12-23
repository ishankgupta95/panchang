#!/bin/bash
# Rewrites testdata/goldens/, or writes the goldens into $GOLDENS_OUT (an absolute path) when that is set.
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$HERE/.." && pwd)"
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT

"$REPO/source/ts/node_modules/.bin/esbuild" "$HERE/goldens.src.ts" --bundle --platform=node --format=esm \
  --outfile="$OUT/goldens.mjs" --log-level=error

pids=()
for part in ephemeris edges rest; do
  PARITY_REPO="$REPO" node --max-old-space-size=4000 "$OUT/goldens.mjs" "$part" &
  pids+=($!)
done
failed=0
for pid in "${pids[@]}"; do wait "$pid" || failed=1; done
[ "$failed" -eq 0 ] || { echo "goldens: a part failed" >&2; exit 1; }

bash "$HERE/api.sh" --generate
