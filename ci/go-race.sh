#!/bin/bash
# The race detector over everything that starts a goroutine or runs in parallel. The library itself starts none, so
# the rest cannot have a race to find; ci/hygiene.sh fails when a goroutine or a parallel test appears elsewhere.
set -euo pipefail
cd "$(cd "$(dirname "${BASH_SOURCE[0]}")/../source/go" && pwd)"
go test -race -count=1 ./internal/store/... ./internal/core/... ./internal/astronomy/...
go test -race -count=1 ./internal/gen/ -run '^TestTruncate'
go test -race -count=1 ./internal/calendar/ -run '^TestOnceAYearFestivalsFallOnce$'
