#!/bin/bash
#   bash generate/tables/tables.sh                   rewrite generate/tables/rust and generate/tables/java
#   bash generate/tables/tables.sh write|prove <dir> write into <dir>, which must not hold older output
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$HERE/../.." && pwd)"
MODE="${1:-write}"
BUILD="$(mktemp -d)"
trap 'rm -rf "$BUILD"' EXIT

"$REPO/source/ts/node_modules/.bin/esbuild" "$HERE/tables.src.ts" --bundle --platform=node --format=esm \
  --outfile="$BUILD/tables.mjs" --log-level=error

if [ $# -lt 2 ]; then
  # Into the build folder first, so a failure leaves the committed files alone.
  TABLES_REPO="$REPO" node "$BUILD/tables.mjs" write "$BUILD/out"
  rm -rf "$HERE/rust" "$HERE/java"
  mv "$BUILD/out/rust" "$BUILD/out/java" "$HERE/"
else
  TABLES_REPO="$REPO" node "$BUILD/tables.mjs" "$MODE" "$2"
fi
