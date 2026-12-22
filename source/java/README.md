# panchang, Java library

The Java port of [`panchang-ts`](../ts), a Hindu calendar (panchang) and Jyotish engine with its own
ephemeris. The TypeScript is canonical and this library reproduces its results byte for byte.

**Not finished and not published.** It has the arithmetic, the data tables, the types and the time zones so far, and no
public API. Use [`panchang-ts`](../ts) or the [Go module](../go) today.

Java 17 or newer. No runtime dependencies; the tests use JUnit.

```bash
mvn verify
```

Read [`docs/porting.md`](../../docs/porting.md) before changing any arithmetic.
