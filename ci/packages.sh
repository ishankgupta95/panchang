#!/bin/bash
#   bash ci/packages.sh
# Each package as a user gets it: packed, looked into, and used from a folder outside the repository to print the
# panchang of a day. Publishes nothing and needs no network. Needs source/java/target from `bash ci/java.sh`.
set -euo pipefail
REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WANT="$REPO/testdata/examples/day.txt"
OUT="$(mktemp -d)"
trap 'chmod -R u+w "$OUT"; rm -rf "$OUT"' EXIT
VERSION="$(node -p 'require("'"$REPO"'/source/ts/package.json").version')"

size() { wc -c < "$1" | awk '{printf "%.0f KB", $1 / 1024}'; }
# only <package> <list of files> <pattern>...: every file has to match a pattern, and every pattern a file.
only() {
  local package="$1" list="$2" pattern all=''; shift 2
  for pattern in "$@"; do
    grep -qE "^($pattern)\$" "$list" || { echo "packages: $package has no $pattern" >&2; exit 1; }
    all="$all|$pattern"
  done
  if grep -vE "^(${all#|})\$" "$list"; then echo "packages: $package should not have the files above" >&2; exit 1; fi
}

npm_package() {
  mkdir -p "$OUT/npm/use"
  (cd "$REPO/source/ts" && npm run --silent build > /dev/null && npm pack --silent --pack-destination "$OUT/npm" > /dev/null)
  local file="$OUT/npm/panchang-ts-$VERSION.tgz"
  tar -tzf "$file" > "$OUT/npm/files"
  only npm "$OUT/npm/files" package/package.json package/README.md package/LICENSE 'package/dist/.*\.(js|cjs)' \
    'package/dist/.*\.d\.c?ts'
  cd "$OUT/npm/use"
  echo '{"private": true}' > package.json
  npm install --silent --offline --no-audit --no-fund "$file"
  local body='
const day = getDailyPanchang(new Date("2025-07-04T00:00:00Z"), { latitude: 18.52, longitude: 73.86 }, { timezone: "Asia/Kolkata" });
console.log(`sunrise ${day.sun.riseLocal}`);
for (const tithi of day.angas.tithis) console.log(`${tithi.name} until ${tithi.endTimeLocal ?? "-"}`);
console.log(`${day.calendar.chandramasa.name} month`);
for (const festival of day.festivals) console.log(`${festival.key}: ${festival.name}`);'
  echo "import { getDailyPanchang } from 'panchang-ts';$body" > day.mjs
  echo "const { getDailyPanchang } = require('panchang-ts');$body" > day.cjs
  node day.mjs | diff "$WANT" -
  node day.cjs | diff "$WANT" -
  echo "  ok    npm: panchang-ts $VERSION, $(size "$file"), as a module and with require"
}

# Go has no package to build: a user gets the folder at the tag. A repository of its own stands in for GitHub.
go_package() {
  mkdir -p "$OUT/go/origin" "$OUT/go/use"
  (cd "$REPO" && git ls-files --cached --others --exclude-standard source/go) > "$OUT/go/files"
  only go "$OUT/go/files" source/go/go.mod source/go/README.md source/go/LICENSE 'source/go/.*\.go'
  (cd "$REPO" && tar -cf - -T "$OUT/go/files") | tar -xf - -C "$OUT/go/origin"
  cmp "$REPO/LICENSE" "$OUT/go/origin/source/go/LICENSE"
  local module; module="$(sed -n 's/^module //p' "$REPO/source/go/go.mod")"
  (
    cd "$OUT/go/origin"
    git init --quiet
    git add --all
    git -c user.name=test -c user.email=test@example.com -c commit.gpgsign=false commit --quiet --message test
    git -c tag.gpgsign=false tag "source/go/v$VERSION"
  )
  cd "$OUT/go/use"
  cat > main.go <<GO
package main

import (
	"fmt"
	"time"

	"$module/panchang"
	"$module/types"
)

func main() {
	when := time.Date(2025, 7, 4, 0, 0, 0, 0, time.UTC)
	pune := types.GeoLocation{Latitude: 18.52, Longitude: 73.86}
	day, ok, err := panchang.New().GetDailyPanchang(when, pune, types.PanchangOptions{Timezone: panchang.Zone("Asia/Kolkata")})
	if err != nil || !ok {
		panic(err)
	}
	fmt.Println("sunrise", day.Sun.RiseLocal)
	for _, tithi := range day.Angas.Tithis {
		end := "-"
		if tithi.EndTimeLocal != nil {
			end = *tithi.EndTimeLocal
		}
		fmt.Println(tithi.Name, "until", end)
	}
	fmt.Println(day.Calendar.Chandramasa.Name, "month")
	for _, festival := range day.Festivals {
		fmt.Printf("%s: %s\n", festival.Key, festival.Name)
	}
}
GO
  export GIT_CONFIG_COUNT=1 GIT_CONFIG_KEY_0="url.file://$OUT/go/origin.insteadOf" \
    GIT_CONFIG_VALUE_0=https://github.com/ishankgupta95/panchang
  export GOMODCACHE="$OUT/go/cache" GOPROXY=direct GOSUMDB=off GOFLAGS=-mod=mod GOWORK=off
  go mod init example.com/use 2> /dev/null
  go get "$module@v$VERSION" 2> /dev/null
  go run . | diff "$WANT" -
  echo "  ok    go: $module v$VERSION, $(size "$OUT/go/cache/cache/download/github.com/ishankgupta95/panchang/source/go/v${VERSION%%.*}/@v/v$VERSION.zip")"
}

rust_package() {
  cd "$REPO/source/rust"
  cargo package --quiet --offline --locked --allow-dirty --package panchang
  local file="target/package/panchang-$VERSION.crate" in="panchang-$VERSION"
  tar -tzf "$file" > "$OUT/rust-files"
  only rust "$OUT/rust-files" "$in/Cargo.toml" "$in/Cargo.toml.orig" "$in/Cargo.lock" "$in/README.md" "$in/LICENSE" \
    "$in/examples/.*\.rs" "$in/src/.*\.rs" "$in/.cargo_vcs_info.json"
  local kb; kb="$(size "$file")"
  mkdir -p "$OUT/rust/use/src"
  tar -xzf "$file" -C "$OUT/rust"
  cmp "$REPO/LICENSE" "$OUT/rust/$in/LICENSE"
  cd "$OUT/rust/use"
  printf '[package]\nname = "use"\nversion = "0.0.0"\nedition = "2021"\n\n[dependencies]\npanchang = { path = "../%s" }\n' "$in" > Cargo.toml
  cp "$REPO/source/rust/examples/day.rs" src/main.rs
  cargo run --quiet --offline | diff "$WANT" -
  # What crates.io cannot do without.
  local field
  for field in description license repository readme keywords categories; do
    grep -q "^$field = " "../$in/Cargo.toml" || { echo "packages: the crate has no $field" >&2; exit 1; }
  done
  echo "  ok    rust: panchang $VERSION, $kb"
}

java_package() {
  bash "$REPO/ci/java-bundle.sh" --unsigned > /dev/null
  local folder="io/github/ishankgupta95/panchang/$VERSION" name="panchang-$VERSION"
  mkdir -p "$OUT/java"
  cd "$OUT/java"
  unzip -q "$REPO/source/java/target/$name-central-unsigned.zip"
  find io -type f > files
  local base="$folder/$name" files=() kind sum
  for kind in .jar .pom -sources.jar -javadoc.jar; do
    for sum in '' .md5 .sha1; do files+=("$base$kind$sum"); done
  done
  only 'the Maven Central zip' files "${files[@]}"
  local classes='io/github/ishankgupta95/panchang/.*'
  unzip -Z1 "$base.jar" | grep -v '/$' > jar
  only java jar "$classes\.class" module-info.class META-INF/LICENSE META-INF/MANIFEST.MF 'META-INF/maven/.*'
  unzip -Z1 "$base-sources.jar" | grep -v '/$' > sources
  only 'java sources' sources "$classes\.java" module-info.java META-INF/LICENSE META-INF/MANIFEST.MF
  unzip -Z1 "$base-javadoc.jar" > javadoc
  grep -q '/Session.html$' javadoc || { echo "packages: the javadoc has no Session" >&2; exit 1; }
  # Everything Maven Central asks of a pom.
  local field
  for field in name description url licenses developers scm; do
    grep -q "^  <$field>" "$base.pom" || { echo "packages: the pom has no $field" >&2; exit 1; }
  done
  cp "$REPO/source/java/examples/Day.java" .
  javac -d classes -cp "$base.jar" Day.java
  java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "classes:$base.jar" Day | diff "$WANT" -
  java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -p "$base.jar" --add-modules io.github.ishankgupta95.panchang Day.java | diff "$WANT" -
  echo "  ok    java: panchang $VERSION, $(size "$base.jar"), on the class path and as a module"
}

printf 'packages, used from outside the repository:\n'
packages=(npm_package go_package rust_package java_package)
pids=()
for package in "${packages[@]}"; do
  ( "$package" ) > "$OUT/$package.log" 2>&1 &
  pids+=($!)
done
failed=0
for i in "${!packages[@]}"; do
  wait "${pids[$i]}" || { failed=1; echo "  FAIL  ${packages[$i]}"; }
  cat "$OUT/${packages[$i]}.log"
done
[ "$failed" -eq 0 ] || exit 1
echo "packages: OK"
