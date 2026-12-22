#!/bin/bash
# Writes the three series files, or writes them into $SERIES_OUT (an absolute path) when that is set.
set -e
SP="${SP:-$(cd "$(dirname "$0")" && pwd)}"
REPO="$(cd "$SP/../.." && pwd)"
PKG="$REPO/source/ts"
# Must stay in tests/reference/: catalog.ts resolves the coefficient tables
# relative to its own import.meta.url.
OUT="$PKG/tests/reference/.ephemeris-generate.mjs"
npx --prefix "$PKG" esbuild "$SP/ephemeris-generate.src.ts" --bundle --platform=node --format=esm \
  --outfile="$OUT" --log-level=error
cd "$PKG"
pids=()
for part in elp vsop nutation; do
  node "$OUT" "$part" &
  pids+=($!)
done
failed=0
for pid in "${pids[@]}"; do wait "$pid" || failed=1; done
rm -f "$OUT"
[ "$failed" -eq 0 ] || { echo "ephemeris-generate: a part failed" >&2; exit 1; }
echo "wrote ${SERIES_OUT:-$PKG/src/astronomy/series}"
