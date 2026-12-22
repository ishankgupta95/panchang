#!/bin/bash
# The Rust crate: format, lints, tests. Clippy runs twice, because `internals` changes what is public.
# It also refuses the platform's math and any library call newer than the crate's rust-version.
set -euo pipefail
cd "$(cd "$(dirname "${BASH_SOURCE[0]}")/../source/rust" && pwd)"
cargo fmt --all --check
cargo clippy --quiet --locked --all-targets -- -D warnings
cargo clippy --quiet --locked --workspace --all-targets --all-features -- -D warnings
cargo test --quiet --locked
echo "rust: OK: $(rustc --version)"
