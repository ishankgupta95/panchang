#!/bin/bash
# Every gate, including the ones CI cannot run: the goldens and the generated series compare
# bytes that V8's Math pinned on this machine, so they only mean anything on darwin/arm64.
#
# Run nothing else meanwhile: the tests with a time limit fail when something else uses the CPU.
set -euo pipefail
REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO"

step() { printf '\n\033[1m== %s\033[0m\n' "$1"; }

if [ "$(uname -s)/$(uname -m)" != "Darwin/arm64" ]; then
  echo "warning: goldens and the generators are pinned on darwin/arm64." >&2
  echo "         On $(uname -s)/$(uname -m) they will report differences that are not regressions." >&2
fi

step "hygiene"
bash ci/hygiene.sh

step "tree correspondence"
bash ci/tree.sh

# Nothing else may run now: these tests measure time.
TIMED=(tests/perf/perf.test.ts tests/unit/sections.test.ts)
step "typescript: the tests with a time limit"
npm --prefix source/ts run test:run -- "${TIMED[@]}"

# Nothing below measures time, so it runs side by side: under coverage the tests with a time limit skip
# themselves. No chain writes a file that another one reads.
LOGS="$(mktemp -d)"
trap 'rm -rf "$LOGS"' EXIT

typescript() {
  step "typescript: typecheck, lint, the rest of the suite"
  npm --prefix source/ts run typecheck
  npm --prefix source/ts run lint
  npm --prefix source/ts run test:run -- "${TIMED[@]/#/--exclude=}"
  step "typescript: coverage"
  npm --prefix source/ts run test:coverage
  # The generators come last in their chains: they alone can use every core that is free by then.
  step "the generator still reproduces the TypeScript series"
  SERIES_OUT="$LOGS/series" bash generate/notes/ephemeris-generate.sh
  diff -r source/ts/src/astronomy/series "$LOGS/series"
}
goldens() {
  step "goldens: the TypeScript still produces the pinned answers"
  bash ci/goldens.sh
}
rust() {
  step "rust: fmt, clippy, tests"
  bash ci/rust.sh
  step "tables: the Rust and Java data still says what the TypeScript says"
  bash ci/tables.sh
}
java() {
  step "java: compile, lint, tests"
  bash ci/java.sh
}
zones() {
  step "time zones: every zone as Rust and Java read it here, against Node"
  bash ci/timezones.sh
}
packages() {
  step "packages: what each language publishes, used from outside the repository"
  bash ci/packages.sh
}
parity() {
  step "parity: all stages"
  node --test parity/gate.test.mjs
  bash ci/parity.sh
}
golang() {
  step "go: fmt, vet, full suite, race"
  local unformatted; unformatted="$(gofmt -l source/go)"
  if [ -n "$unformatted" ]; then printf 'gofmt -l:\n%s\n' "$unformatted"; return 1; fi
  # -count=1: Go's test cache does not see testdata/, which is outside the module, so without it a
  # changed golden still reports ok.
  (cd source/go && go vet ./... && go test ./... -count=1)
  bash ci/go-race.sh
  step "festivals: each once-a-year festival falls once, 1900 to 2100"
  (cd source/go && FESTIVALS_FULL=1 go test ./internal/calendar/ -run TestOnceAYearFestivalsFallOnce -count=1)
  step "the generator still reproduces the Go series"
  (cd source/go && GEN_FULL=1 go test ./internal/gen/ -run TestGeneratorReproducesCommittedSeries -count=1)
}

# Runs the named steps at the same time and prints each whole when it is done, then fails if one did.
side_by_side() {
  local name pids=() failed=() i=0 status
  for name in "$@"; do
    # A plain subshell keeps `set -e`; one tested by `if` or `||` would not.
    ( "$name"; printf '\n%s: done after %d s\n' "$name" "$SECONDS" ) > "$LOGS/$name.log" 2>&1 &
    pids+=($!)
  done
  for name in "$@"; do
    status=0
    wait "${pids[$i]}" || status=$?
    i=$((i + 1))
    cat "$LOGS/$name.log"
    [ "$status" -eq 0 ] || failed+=("$name")
  done
  [ "${#failed[@]}" -eq 0 ] || { printf '\nprerelease: FAILED in: %s\n' "${failed[*]}" >&2; return 1; }
}
# The second three use what the first two built.
ports() {
  side_by_side rust java
  side_by_side zones packages parity
}

step "side by side, each printed when it is done"
side_by_side typescript goldens golang ports

step "release lockstep"
bash ci/release-check.sh

printf '\n\033[1mprerelease: every gate passed.\033[0m\n'
