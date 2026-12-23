#!/bin/bash
# The Java library: javac with every warning an error, then the tests, which also hold the source
# format and refuse the platform's math, then the examples, as a user would run them. Needs Maven and
# a JDK, 17 or later. The first run on a machine downloads the Maven plugins and JUnit.
set -euo pipefail
cd "$(cd "$(dirname "${BASH_SOURCE[0]}")/../source/java" && pwd)"
# Before the build, which a record that changed would stop.
(cd ../.. && java generate/java/RecordWriters.java --check)
if ! mvn --batch-mode --quiet clean verify; then
  # Quiet hides the warnings that -Werror stops at.
  mvn --batch-mode clean compile 2>&1 | grep '^\[WARNING\].*\.java' | sort -u >&2 || true
  exit 1
fi
for example in examples/*.java; do
  name="$(basename "$example" .java | tr '[:upper:]' '[:lower:]')"
  # JDK 17 goes by file.encoding, later ones by stdout.encoding.
  java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 --module-path target/classes \
    --add-modules io.github.ishankgupta95.panchang "$example" | diff "../../testdata/examples/$name.txt" -
done
echo "java: OK: $(java -version 2>&1 | head -1)"
