# panchang, Rust crate

The Rust port of [`panchang-ts`](../ts), a Hindu calendar (panchang) and Jyotish engine with its own
ephemeris. The TypeScript is canonical and this crate reproduces its results byte for byte.

**Not finished and not published.** It has the arithmetic, the data tables, the types and the time zones so far, and no
public API. Use [`panchang-ts`](../ts) or the [Go module](../go) today.

Rust 1.75 or newer. No dependencies. Time zones by name, such as `Asia/Kolkata`, come from the system's
zone files through the default feature `tz`; without them only a UTC offset can be given.

```bash
cargo fmt --all --check
cargo clippy --workspace --all-targets -- -D warnings
cargo test --workspace
```

Read [`docs/porting.md`](../../docs/porting.md) before changing any arithmetic.
