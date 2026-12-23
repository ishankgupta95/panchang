#!/bin/bash
#   bash ci/release-check.sh [version]
# Read-only: it prints the tag and publish commands, never runs them.
set -uo pipefail
REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO"

VERSION="${1:-$(node -p 'require("./source/ts/package.json").version')}"
COMMIT="$(git rev-parse --short HEAD)"
MODULE="$(sed -n 's/^module //p' source/go/go.mod)"
MAJOR="${VERSION%%.*}"

fails=0
warns=0
ok()   { printf '  ok      %s\n' "$*"; }
warn() { printf '  WARN    %s\n' "$*"; warns=$((warns + 1)); }
fail() { printf '  FAIL    %s\n' "$*"; fails=$((fails + 1)); }

printf '\nrelease lockstep check: v%s at %s\n\n' "$VERSION" "$COMMIT"

dirty="$(git status --porcelain)"
if [ -z "$dirty" ]; then
  ok "working tree is clean"
else
  fail "working tree is not clean; a release names a commit, and $(printf '%s\n' "$dirty" | wc -l | tr -d ' ') path(s) are not in one:"
  printf '%s\n' "$dirty" | sed 's/^/            /' | head -30
fi

pkg="$(node -p 'require("./source/ts/package.json").version')"
if [ "$pkg" = "$VERSION" ]; then
  ok "source/ts/package.json says $pkg"
else
  fail "source/ts/package.json says $pkg, not $VERSION; bump it in the commit being released, not after"
fi

# The other packages, and the two lock files, which npm and cargo write.
says() {
  if [ "$2" = "$VERSION" ]; then ok "$1 says $2"; else fail "$1 says ${2:-nothing}, not $VERSION"; fi
}
says source/ts/package-lock.json "$(node -p 'const l = require("./source/ts/package-lock.json"); l.version === l.packages[""].version ? l.version : "two versions"')"
says source/rust/Cargo.toml "$(sed -n '/^\[package\]/,/^\[features\]/s/^version = "\(.*\)"$/\1/p' source/rust/Cargo.toml)"
says source/rust/Cargo.lock "$(grep -A1 '^name = "panchang"$' source/rust/Cargo.lock | sed -n 's/^version = "\(.*\)"$/\1/p')"
says source/java/pom.xml "$(sed -n 's|^  <version>\(.*\)</version>$|\1|p' source/java/pom.xml)"
if grep -q '^publish = false' source/rust/Cargo.toml; then fail "source/rust/Cargo.toml says publish = false"; fi

for tag in "v$VERSION" "source/go/v$VERSION"; do
  if [ -n "$(git tag -l "$tag")" ]; then
    at="$(git rev-parse --short "$tag^{commit}")"
    if [ "$at" = "$COMMIT" ]; then
      ok "$tag already exists and is this commit"
    else
      fail "$tag already exists at $at, which is not HEAD ($COMMIT)"
    fi
  else
    ok "$tag is free"
  fi
done

last="$(git tag -l 'v*' | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | sort -V | tail -1)"
if [ -n "$last" ]; then
  ok "the newest existing npm tag is $last"
  if [ "$last" != "v$VERSION" ]; then
    warn "versions between $last and v$VERSION have no tag; some were published untagged (as of 2026-08-24: 5.1.0 and 5.1.1 both were)"
  fi
fi

if [ "$MAJOR" -ge 2 ] && [[ "$MODULE" != */v"$MAJOR" ]]; then
  warn "go.mod says '$MODULE', which cannot be tagged source/go/v$VERSION: Go requires the module path to end in /v$MAJOR for major version $MAJOR."
  warn "  That only matters if the Go module is published as a library. docs/release.md option C (service-only, the current default) needs no Go tag at all,"
  warn "  and option B versions the Go module independently of npm. Decide before tagging, not after."
else
  ok "go.mod module path '$MODULE' is consistent with major version $MAJOR"
fi

cat <<'GATES'

  gates that must be green on this commit (run them, this script does not):
      bash ci/prerelease.sh

    That is all of them. Run nothing else meanwhile: the npm suite comes first and
    alone, because tests/perf/perf.test.ts makes ratio assertions and fails under
    contention. The rest runs side by side after it.
    Run it on darwin/arm64: the goldens and the generated series are pinned
    there and mean nothing on another architecture.
GATES

printf '\n  the commands, for you to run, in this order (docs/release.md, "The procedure"):\n\n'
cat <<CMDS
      # 1. Maven Central, up to its own check. Upload the zip at https://central.sonatype.com/publishing and wait for
      #    "Validated". Do not press Publish yet: until then it can be dropped.
      bash ci/java.sh && bash ci/java-bundle.sh
      # 2. The tags. The Go one is that package's release; its prefix is the module's directory.
      git tag -a v$VERSION $COMMIT -m "v$VERSION"
      git tag -a source/go/v$VERSION $COMMIT -m "go v$VERSION (panchang-ts v$VERSION)"
      git push origin v$VERSION source/go/v$VERSION
      # 3. The others. Each is permanent.
      (cd source/ts && npm publish --access public)
      (cd source/rust && cargo publish --package panchang)
      #    and press Publish for Maven Central.
CMDS

printf '\n'
if [ "$fails" -gt 0 ]; then
  printf 'release lockstep: NOT READY: %d blocking, %d warning(s)\n\n' "$fails" "$warns"
  exit 1
fi
printf 'release lockstep: preconditions OK: %d warning(s)\n\n' "$warns"
