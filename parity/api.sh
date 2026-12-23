#!/bin/bash
#   bash parity/api.sh <out>         replay the committed calls, one JSON line per call, into <out>
#   bash parity/api.sh --generate    rewrite testdata/goldens/api/api-golden.json
set -euo pipefail

TARGET="${1:?usage: api.sh <out> | --generate}"
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$HERE/.." && pwd)"
# A folder of its own: the goldens and a parity stage may both be here at once.
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT

"$REPO/source/ts/node_modules/.bin/esbuild" "$HERE/api.src.ts" --bundle --platform=node --format=esm \
  --outfile="$OUT/api.mjs" --log-level=error

PARITY_REPO="$REPO" node "$OUT/api.mjs" "$TARGET"
