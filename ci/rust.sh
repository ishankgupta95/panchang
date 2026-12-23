#!/bin/bash
# The Rust crate: format, lints, tests, docs and examples. Clippy runs twice, because `internals` changes what is public.
# It also refuses the platform's math and any library call newer than the crate's rust-version.
set -euo pipefail
cd "$(cd "$(dirname "${BASH_SOURCE[0]}")/../source/rust" && pwd)"
cargo fmt --all --check
cargo clippy --quiet --locked --all-targets -- -D warnings
cargo clippy --quiet --locked --workspace --all-targets --all-features -- -D warnings
cargo clippy --quiet --locked --lib --no-default-features -- -D warnings
cargo test --quiet --locked --package panchang --package panchang-replay --features panchang/serde
RUSTDOCFLAGS="-D warnings" cargo doc --quiet --locked --no-deps --features serde
for example in examples/*.rs; do
  name="$(basename "$example" .rs)"
  cargo run --quiet --locked --example "$name" | diff "../../testdata/examples/$name.txt" -
done
echo "rust: OK: $(rustc --version)"
