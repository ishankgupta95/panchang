#!/bin/bash
# The Rust and Java data tables: still what the generator writes, and still what the TypeScript says.
#
#   bash ci/tables.sh           both checks; needs node, rustc and a JDK, 17 or later
#   bash ci/tables.sh files     only the first; needs node
set -euo pipefail
REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO"

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

bash generate/tables/tables.sh prove "$WORK"

# The tables sit among hand-written files, which this leaves out: it compares the files the generator
# writes and the files whose header says that it wrote them. main.rs and Main.java are the reading
# programs, not part of the output.
source generate/tables/lib.sh
failed=0
for language in rust java; do
  root="$(table_root "$language")"
  files_in "$WORK/$language" | grep -vxE 'main\.rs|Main\.java' > "$WORK/$language.want"
  generated_in "$root" > "$WORK/$language.have"
  if ! diff "$WORK/$language.want" "$WORK/$language.have" > "$WORK/$language.names"; then
    echo "tables: $root: < not there, or without its generated header; > no longer written by the generator" >&2
    grep '^[<>]' "$WORK/$language.names" >&2
    failed=1
  fi
  while IFS= read -r file; do
    if [ -f "$root/$file" ]; then diff -u "$root/$file" "$WORK/$language/$file" || failed=1; fi
  done < "$WORK/$language.want"
done
if [ "$failed" -ne 0 ]; then
  cat >&2 <<'MSG'

tables: FAILED. The committed Rust or Java tables are not what the TypeScript now produces.
Run `bash generate/tables/tables.sh` and commit the result with the change that caused it.
MSG
  exit 1
fi
echo "tables: OK: the committed files are what the generator writes"
[ "${1:-}" = files ] && exit 0

# The listing is made by walking the TypeScript's exports, so a table the generator dropped or
# changed is a missing or different line here.
compare() {
  LC_ALL=C sort "$WORK/$1.txt" > "$WORK/$1.sorted"
  if ! diff "$WORK/expected.sorted" "$WORK/$1.sorted" > "$WORK/$1.diff"; then
    echo "tables: FAILED: $1 reads back something other than the TypeScript ($(grep -c '^[<>]' "$WORK/$1.diff") lines):" >&2
    head -20 "$WORK/$1.diff" >&2
    return 1
  fi
  echo "tables: OK: $1 reads back all $(wc -l < "$WORK/expected.sorted" | tr -d ' ') values bit for bit"
}
LC_ALL=C sort "$WORK/expected.txt" > "$WORK/expected.sorted"

rustc --edition 2021 -o "$WORK/tables-rust" "$WORK/rust/main.rs"
"$WORK/tables-rust" > "$WORK/rust.txt"

mkdir "$WORK/classes"
find "$WORK/java" "$WORK/stand-in" -name '*.java' > "$WORK/sources"
javac --release 17 -encoding UTF-8 -d "$WORK/classes" "@$WORK/sources"
java -cp "$WORK/classes" Main > "$WORK/java.txt"

compare rust || failed=1
compare java || failed=1
exit "$failed"
