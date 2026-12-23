#!/bin/bash
#   bash ci/java-bundle.sh              the zip that Maven Central takes, signed with your GPG key
#   bash ci/java-bundle.sh --unsigned   the same without signatures, to look at. Central refuses it
# It uploads nothing. Needs source/java/target from `bash ci/java.sh`.
set -euo pipefail
cd "$(cd "$(dirname "${BASH_SOURCE[0]}")/../source/java" && pwd)"
sign=1
case "${1:-}" in
  '') ;;
  --unsigned) sign=0 ;;
  *) echo "usage: java-bundle.sh [--unsigned]" >&2; exit 2 ;;
esac

version="$(sed -n 's|^  <version>\(.*\)</version>$|\1|p' pom.xml)"
name="panchang-$version"
[ -f "target/$name.jar" ] || { echo "java-bundle: no target/$name.jar; run ci/java.sh first" >&2; exit 1; }

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
into="$work/bundle/io/github/ishankgupta95/panchang/$version"
mkdir -p "$into" "$work/meta/META-INF"
cp LICENSE "$work/meta/META-INF/"

cp "target/$name.jar" "$into/"
cp pom.xml "$into/$name.pom"
jar --create --file "$into/$name-sources.jar" -C src/main/java . -C "$work/meta" .
javadoc -quiet -Xdoclint:all -Werror -encoding UTF-8 -docencoding UTF-8 -notimestamp \
  --release 17 --module-source-path "io.github.ishankgupta95.panchang=src/main/java" \
  --module io.github.ishankgupta95.panchang -d "$work/doc"
jar --create --file "$into/$name-javadoc.jar" -C "$work/doc" . -C "$work/meta" .

cd "$into"
for file in "$name"*; do
  if [ "$sign" = 1 ]; then gpg --armor --detach-sign "$file"; fi
  # Only the number: Central wants no file name beside it.
  openssl dgst -md5 -r "$file" | cut -d' ' -f1 > "$file.md5"
  openssl dgst -sha1 -r "$file" | cut -d' ' -f1 > "$file.sha1"
done
zip="$OLDPWD/target/$name-central$([ "$sign" = 1 ] || echo -unsigned).zip"
rm -f "$zip"
(cd "$work/bundle" && jar --create --no-manifest --file "$zip" io)
echo "java-bundle: OK: source/java/target/$(basename "$zip")"
