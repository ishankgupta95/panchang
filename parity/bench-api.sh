#!/bin/bash
#   bash parity/bench-api.sh [ts|go|rust|java...]
# The speed of the public API, the same cases in each language, median in microseconds. Run it alone:
# anything else on the machine shows up in the numbers. It checks nothing.
set -euo pipefail
REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT="$REPO/parity/out/bench"
mkdir -p "$OUT"
[ $# -gt 0 ] || set -- ts go rust java
for lang in "$@"; do
  case "$lang" in
    ts) "$REPO/source/ts/node_modules/.bin/esbuild" "$REPO/parity/bench-api.src.ts" --bundle --platform=node \
          --format=esm --outfile="$OUT/ts.mjs" --log-level=error ;;
    go) (cd "$REPO/source/go" && go build -o "$OUT/go" ./internal/cmd/benchapi) ;;
    rust) (cd "$REPO/source/rust" && cargo build --quiet --locked --release --package panchang-replay --bin bench) ;;
    java) [ -d "$REPO/source/java/target/classes" ] || { echo "first: bash ci/java.sh" >&2; exit 1; } ;;
    *) echo "no such language: $lang" >&2; exit 1 ;;
  esac
done
for lang in "$@"; do
  case "$lang" in
    ts) node "$OUT/ts.mjs" ;;
    go) "$OUT/go" ;;
    rust) "$REPO/source/rust/target/release/bench" ;;
    java) java --module-path "$REPO/source/java/target/classes" --add-modules io.github.ishankgupta95.panchang \
            "$REPO/source/java/src/test/java/io/github/ishankgupta95/panchang/replay/ApiBench.java" ;;
  esac > "$OUT/$lang.txt"
done
awk 'FNR == 1 { n = split(FILENAME, path, "/"); sub(/\.txt$/, "", path[n]); head = head sprintf("%12s", path[n]) }
     !($1 in row) { order[++rows] = $1 }
     { row[$1] = row[$1] sprintf("%12s", $2) }
     END { printf "%-16s%s\n", "microseconds", head; for (i = 1; i <= rows; i++) printf "%-16s%s\n", order[i], row[order[i]] }' \
  $(for lang in "$@"; do echo "$OUT/$lang.txt"; done)
