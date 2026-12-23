#!/bin/bash
set -euo pipefail
REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO"

# Into a folder of its own, so whatever reads the committed ones can run at the same time.
new="$(mktemp -d)"
trap 'rm -rf "$new"' EXIT

count=$(find testdata/goldens -name '*-golden.json' | wc -l | tr -d ' ')
if [ "$count" -eq 0 ]; then
  echo "goldens: found no *-golden.json under testdata/goldens/; the check would pass vacuously" >&2
  exit 2
fi

GOLDENS_OUT="$new" bash parity/goldens.sh

# Also fails for a golden that is no longer written, and for a new one that is not committed.
if diff -rq testdata/goldens "$new"; then
  echo "goldens: OK: $count goldens byte-identical after regeneration"
  exit 0
fi
cat >&2 <<'MSG'

goldens: FAILED. Regenerating from the TypeScript tree changed a golden.

That means `src/` moved and the pinned answer did not. It is a review event:
work out *why* the value moved and predict the delta before touching the file,
then run `bash parity/goldens.sh`, which writes over the committed ones, and
land the regenerated golden together with whatever the Go side needs, and
record the delta with it. Never re-pin to make a test green.
MSG
exit 1
