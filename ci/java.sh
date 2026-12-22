#!/bin/bash
# The Java library: javac with every warning an error, then the tests, which also hold the source
# format and refuse the platform's math. Needs Maven and a JDK, 17 or later. The first run on a
# machine downloads the Maven plugins and JUnit.
set -euo pipefail
cd "$(cd "$(dirname "${BASH_SOURCE[0]}")/../source/java" && pwd)"
mvn --batch-mode --quiet clean verify
echo "java: OK: $(java -version 2>&1 | head -1)"
