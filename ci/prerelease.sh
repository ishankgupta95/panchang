#!/bin/bash
# Every gate, including the ones CI cannot run: the goldens and the generated series compare
# bytes that V8's Math pinned on this machine, so they only mean anything on darwin/arm64.
#
# Nothing here may overlap the npm suite: tests/perf/perf.test.ts makes ratio assertions that fail
# under CPU contention. What follows it runs side by side.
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

step "typescript: typecheck, lint, suite"
npm --prefix source/ts run typecheck
npm --prefix source/ts run lint
npm --prefix source/ts run test:run

# Nothing below measures time, so it runs side by side: the tests with a time limit skip themselves
# under coverage. No chain writes a file that another one reads. Java comes before parity because
# both build into source/java/target.
LOGS="$(mktemp -d)"
trap 'rm -rf "$LOGS"' EXIT

coverage() {
  step "typescript: coverage"
  # A few files take most of the time, so more workers would only slow the other chains.
  npm --prefix source/ts run test:coverage -- --maxWorkers=5
}
goldens() {
  step "goldens: the TypeScript still produces the pinned answers"
  bash ci/goldens.sh
}
ports() {
  step "rust: fmt, clippy, tests"
  bash ci/rust.sh
  step "java: compile, lint, tests"
  bash ci/java.sh
  step "time zones: every zone as Rust and Java read it here, against Node"
  bash ci/timezones.sh
  step "packages: what each language publishes, used from outside the repository"
  bash ci/packages.sh
  step "parity: all stages"
  node --test parity/gate.test.mjs
  bash ci/parity.sh
  step "tables: the Rust and Java data still says what the TypeScript says"
  bash ci/tables.sh
}
go_suite() {
  step "go: fmt, vet, full suite, full race"
  local unformatted; unformatted="$(gofmt -l source/go)"
  if [ -n "$unformatted" ]; then printf 'gofmt -l:\n%s\n' "$unformatted"; return 1; fi
  # -count=1: Go's test cache does not see testdata/, which is outside the module, so without it a
  # changed golden still reports ok.
  # Fewer packages at once than there are cores, which the other chains need too.
  (cd source/go && go vet ./... && go test ./... -count=1 && go test ./... -race -count=1 -p 6)
  step "festivals: each once-a-year festival falls once, 1900 to 2100"
  (cd source/go && FESTIVALS_FULL=1 go test ./internal/calendar/ -run TestOnceAYearFestivalsFallOnce -count=1)
}
go_series() {
  step "the generator still reproduces the Go series"
  (cd source/go && GEN_FULL=1 go test ./internal/gen/ -run TestGeneratorReproducesCommittedSeries -count=1)
}
ts_series() {
  step "the generator still reproduces the TypeScript series"
  SERIES_OUT="$LOGS/series" bash generate/notes/ephemeris-generate.sh
  diff -r source/ts/src/astronomy/series "$LOGS/series"
}

chains=(coverage goldens ports go_suite go_series ts_series)
step "side by side, each printed when it is done: ${chains[*]}"
began=$SECONDS
pids=()
for chain in "${chains[@]}"; do
  # A plain subshell keeps `set -e`; one tested by `if` or `||` would not.
  ( "$chain"; printf '\n%s: %d s\n' "$chain" "$((SECONDS - began))" ) > "$LOGS/$chain.log" 2>&1 &
  pids+=($!)
done
failed=()
for i in "${!chains[@]}"; do
  status=0
  wait "${pids[$i]}" || status=$?
  cat "$LOGS/${chains[$i]}.log"
  [ "$status" -eq 0 ] || failed+=("${chains[$i]}")
done
if [ "${#failed[@]}" -gt 0 ]; then
  printf '\nprerelease: FAILED in: %s\n' "${failed[*]}" >&2
  exit 1
fi

step "release lockstep"
bash ci/release-check.sh

printf '\n\033[1mprerelease: every gate passed.\033[0m\n'
