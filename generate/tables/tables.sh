#!/bin/bash
#   bash generate/tables/tables.sh                   rewrite the tables inside source/rust and source/java
#   bash generate/tables/tables.sh write|prove <dir> write into <dir>, which must not hold older output
#
# The tables sit beside hand-written code, so this touches a file only when its header says that
# this generator wrote it.
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$HERE/../.." && pwd)"
source "$HERE/lib.sh"
MODE="${1:-write}"
BUILD="$(mktemp -d)"
trap 'rm -rf "$BUILD"' EXIT

"$REPO/source/ts/node_modules/.bin/esbuild" "$HERE/tables.src.ts" --bundle --platform=node --format=esm \
  --outfile="$BUILD/tables.mjs" --log-level=error

if [ $# -ge 2 ]; then
  TABLES_REPO="$REPO" node "$BUILD/tables.mjs" "$MODE" "$2"
  exit
fi

# Into the build folder first, so a failure leaves the committed files alone.
TABLES_REPO="$REPO" node "$BUILD/tables.mjs" write "$BUILD/out"
for language in rust java; do
  into="$REPO/$(table_root "$language")"
  while IFS= read -r file; do
    if [ -e "$into/$file" ] && ! is_generated "$into/$file"; then
      echo "tables: $into/$file is hand-written, and the generator wants to write there" >&2
      exit 1
    fi
  done < <(files_in "$BUILD/out/$language")
done
for language in rust java; do
  into="$REPO/$(table_root "$language")"
  while IFS= read -r file; do rm "$into/$file"; done < <(generated_in "$into")
  while IFS= read -r file; do
    mkdir -p "$(dirname "$into/$file")"
    cp "$BUILD/out/$language/$file" "$into/$file"
  done < <(files_in "$BUILD/out/$language")
done
