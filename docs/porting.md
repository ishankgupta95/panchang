# Porting rules

Each language lives under `source/<language>/`. The TypeScript in `source/ts/` is canonical: a port
is right when it gives the same bytes, not when it gives a better approximation. Part 1 holds for
every language. Part 2 is about Go, Part 3 about Rust and Part 4 about Java: what is peculiar to
each.

[`docs/ci.md`](ci.md) says which check runs where, and [`docs/parity.md`](parity.md) what the
parity document holds.

# Part 1: every language

## The arithmetic

Write each expression in the order the TypeScript has it, on 64-bit doubles, with every operation
rounded on its own. Most of these mistakes give no error, only another number.

| the TypeScript has | what goes wrong elsewhere |
|---|---|
| `a + b * c` | a compiler may fuse it into one operation with one rounding. Forbid that, or check the compiled code |
| `const X = 695700 / 149597870.7` | a compiler may fold constants at a higher precision. Force each literal to a double |
| `1 + 1/85` | integer division gives 1. Write `1.0 / 85` |
| `i < 10950 / 7` | the bound is a fraction, so the loop runs once more than an integer bound would |
| `Math.sin`, `Math.hypot` and the rest | every platform rounds these differently. The TypeScript uses its own in `src/utils/math.ts`: port that file line by line, constants included |
| `x ** n` | three platforms, three answers. The TypeScript does not use it |
| `Math.round(x)` | rounds a tie towards positive infinity, also below zero |
| `x % y` | keeps the sign of `x` |
| `Math.floor(a / b)` on integers | integer division truncates towards zero, so it differs below zero |
| `new Date(t)` | truncates a fraction towards zero. NaN and anything past 8.64e15 is an invalid date, not 0 |
| `x.toFixed(n)` | an exact tie goes to the larger magnitude, not to even |
| `Math.max(a, b)`, `Math.min(a, b)` | NaN if either is NaN. Some platforms give the other one |
| `for (const term of series) sum += …` | the order of a sum is part of the answer: add in the order of the table, one after the other |
| `d.getTime() - J2000_MS` | near the ends of a 64-bit integer the difference overflows. Subtract as doubles |
| `String(x)` | the shortest text that reads back as `x`: a plain decimal from 1e-6 up to 1e21, an exponent outside |

Instants are whole milliseconds since 1970 in UTC. A search between two instants stays in doubles
until the TypeScript builds the `Date`: a search bracket can carry a fraction, and the boundary solver
compares its next step with `Math.floor(lo)`, not with `lo`.

`Date.UTC` reads a year from 0 to 99 as 1900 to 1999. `getLocalMidnightUtc` has that, and `utcDateMs`
exists to avoid it: keep both. A year far out of range gives an invalid date in JavaScript, so a port
must not overflow on it either.

## Missing, null and unions

- A key that is `undefined` in TypeScript is left out of the JSON, and one that is `null` is written.
  Both occur, so each field follows its own type: there is no rule for all. In Rust `"key"? field` in
  `json_object!` marks the first kind, in Java `@OmittedWhenNull`.
- A union of strings is one enum, in the file of the type it belongs to. A generated table that uses
  it borrows it (`borrowed` in `generate/tables/spec.ts`) and does not declare another.
- A `RangeError` has no code in TypeScript. The ports give `INVALID_INPUT`.
- TypeScript falls back to English for a language it does not know. With an enum there is none.

## Time zones

TypeScript asks `Intl`. The ports have a `Zones` object instead, given to each function that takes a
zone and owned by the session, so there are no globals. It takes any source of offsets, which is how
the goldens test the functions without the machine's zone data.

- **Zone data is not part of the library**, and two machines can disagree on a date because one is
  older. `bash ci/timezones.sh` compares them ([`docs/ci.md`](ci.md)).
- A name is an IANA name in any letter case, or an offset as ECMA-402 spells it: `+05`, `+0530`,
  `+05:30`. V8 takes U+2212 for the minus too. `Z`, `UTC+5`, `IST` and `Local` are refused.
- An offset with seconds, such as Monrovia's -0:44:30 before 1972, is cut to whole minutes towards
  zero.
- `EST`, `MST` and `HST` are links to Panama, Phoenix and Honolulu, not fixed offsets.
- A date can be missing: Apia had no 30 December 2011. A clock can change by half an hour: Lord Howe.

## Caches

The TypeScript keeps its caches in module-level variables. A port has no globals: they belong to the
session, in `Ephemeris` in Rust and Java, which every function of `astronomy/` takes first.

| lives as long as | what |
|---|---|
| a `Session`, shared by threads | `Ephemeris` with all its stores, also the new moon each year's samvat starts at; and `Zones` |
| one day or one instant | `LongitudeCache`, and what the festival rules remember |
| one day only | `NewMoonCache`. An instant has none and searches each time, as in the TypeScript |

A function of `core/` takes `Ephemeris` and `Zones` only when it, or something it calls, needs them.

- The value must be a function of the key and of nothing else, and the key the exact input. Two starts
  a millisecond apart can end a millisecond apart, so a rounded key makes an answer depend on what was
  asked before.
- Keep the TypeScript's limits, but not because they matter: emptying a cache changes no answer.
- Threads can share a session. Calculate a value outside the lock; two threads may then calculate it
  twice, and get the same bits. Never change a value that is kept.
- A key of rise and set takes -0 for 0, as the TypeScript's text key does. The key of a solar eclipse
  keeps them apart.
- Many threads that ask one session for the same days wait for the same locks. For different days they
  do not.
- **`NewMoonCache` is the exception.** It answers by containment, so it can move a new moon by up to
  2 ms. It lives as long as one call of the TypeScript's and never in a session. `LongitudeCache` is
  per call too, because its counters are.
- Searches near the ends of the range of `Date` work with instants outside it. The TypeScript gets an
  Invalid Date there and then NaN; a port gives NaN for a longitude and "none" for a result.

## Days and festivals

- **Some results have no day, and that is no error.** `getDailyPanchang` gives `null` when there is no
  sunrise, and only the codes `NO_SUNRISE` and `NO_SUNSET` mean that. Any other error goes on to the
  caller. `dayFestivals.ts` also has places that swallow every error: keep the two kinds apart.
- **The order of checks is part of the answer.** A bad `janmaRashi` on a day with no sunrise gives
  `null` and not an error, because the day is looked at first.
- **0 is a value.** `janmaRashi: 0` is Mesha and `janmaNakshatra: 0` is Ashwini. Missing needs a value of
  its own. `sections` missing means all, and an empty list means none.
- **Work the TypeScript puts off must stay put off.** The next day's month, the lost month and the
  samples of the days around are functions there, called by a few rules. A port that calls them early
  asks `NewMoonCache` in another order, and pays for searches no rule needs.
- **The solar month of Nepal is one ahead** of the Sun's rashi, for the weekday vows only.
- Festival rules run in the order of their list, and a day's eclipse comes before all of them.
- `getDailyLabels` must give what the whole day gives. Share its code with `getDailyPanchang` up to
  the festivals, as the TypeScript does.
- **A day has about 200 local times in text.** A general number format made them half the time of a day
  already calculated. `formatInZone` writes its digits itself.

## Charts and dashas

- **The clock is an input.** The dasha functions and Sade Sati read "now" when `asOfDate` is missing. Inside a
  port they always take the instant, and only the public entry point may read the clock.
- **A running total is cut in some places and not in others.** A mahadasha starts at the published end
  of the one before, a whole millisecond. The searches for a solar return and a tithi-pravesha keep
  the fraction in their total and cut it only for the instant they sample. A Gulika segment is cut
  before the next step uses it. The cut is towards zero, so a birth before 1970 shows a port that
  rounds down.
- **A limit in days may not be whole steps.** The forward scan of Sade Sati runs while the days are at
  most 30 × 365, in steps of 7: that is one step more than the whole number division gives.
- **One sunrise search serves the special lagnas, shadbala and the upagrahas.** It starts 30 hours back and goes on
  to the last sunrise before the birth.
- **Keys that are whole numbers come first and in rising order** in a JavaScript object, whatever the
  order they were put in. `byHouse` of the KP significators is one.
- **A sort by degree keeps the order of ties**, and has no place for NaN. Refuse NaN before sorting.
- **Shadbala wants the rashi of a varga, not the whole chart** of it. Building the chart costs many times
  the rest.
- **Defaults differ by caller.** Prashna and the KP cusps default to Krishnamurti and Placidus, all
  others to Lahiri and whole signs, so the options must keep "not given" apart from the default.
- **Two tables of exaltation are both right.** The variable Narayan dasha has Rahu in Gemini, `dignity.ts`
  has it in Taurus.
- **A chart can come from the caller**, without a planet, or with an index that does not exist. Give what the
  TypeScript gives, also for a negative index, where a remainder is negative and the result may still
  be good. Where it crashes, or leaves a hole in the value, give `INVALID_INPUT`, and never crash.
  `goldens/jyotish/edges-golden.json` has these charts, polar places and the ends of the years.

## Listings, tables and muhurta

- **A year may lie outside the supported ones and still give an answer.** Ekadashi and sankranti check only
  that the days are JavaScript dates, so the year 1001 has a list and the year 300000 an empty one.
- **A sum can pass 2^53.** `(lo + hi) / 2` of two instants near the end of JavaScript's dates is rounded
  before it is halved. Add as whole numbers, turn the sum into a double, then halve and round down.
- **A listing belongs to the local year, its search does not.** The scan for a sankranti begins a day early and ends a
  day late, and a sankranti after the middle of the night of 31 December is on the day of the next year.
- **A search for eclipses that starts during one can miss it.** That is why the range looks a second time, from a day
  before its start, and then has to drop an eclipse it already has.
- **A dictionary of a table is filled in the order of the search**, not of the written days. The muhurta
  builder scores a year best day first and sorts by date afterwards, so its first factors are those of the best day.
- **Sorts keep the order of ties.** The best days of a table are sorted by score and then by date text.
- `occasionName` comes last in the `_meta` of a muhurta file, and only if the rule has a name. An empty name is one.
- **The readers of a port look, the TypeScript's cast.** A table file that is not one gives `INVALID_INPUT` with the place
  in it, such as `years.2025[0].date`. `null` counts as missing, unknown keys are passed over, and an index
  outside the dictionary is left out, as in the TypeScript.
- **A long listing can be stopped.** A port asks its caller before each civil day and each eclipse, and then gives
  the error `CANCELLED`, a code the TypeScript does not have. No part of the answer comes with it.
- **A `Set` is `{}` in JSON.** The parity document has two of them.
- The three old region names (`tamil`, `bengal`, `north-india`) exist only in the TypeScript. The dump
  of a port maps them itself.

## The published JSON

- Keys come in the order the TypeScript inserts them, which is the order of the object it returns
  and not of its interface.
- An empty list is `[]` and never `null`.
- `-0` is written as `0`.
- An instant is an ISO 8601 string in UTC with three decimals.
- An error carries a code from `PanchangErrorCode`. The code is part of the contract and its
  message is not.

## The public API

- **Leave the clock out.** Where the TypeScript takes "now" when a date is missing, a port asks for the date.
  At most one function may read the clock, by name.
- **A result that is missing is not an error**: no sunrise, no moonrise, no such year in a table. Rust has `None`,
  Java `null`, Go a second result.
- **An option can choose another function.** `scheme`, `durationSystem`, `returnCusps` and `includeTrikonargala`
  change the type or the rule in the TypeScript. A port has a function or an option for each, and the coverage test
  asks for it by looking for overloads.
- **A default is part of the public layer**, and so is the order in which arguments are checked. No golden of the
  internal functions sees either: only the `api` stage does. Its first runs found an optional pair of functions in Java
  that could not be left out, and a result type in Rust that had no JSON.
- **Every option has to change an answer somewhere.** Four calls were added to the golden because an ayanamsa that got
  lost in the Hindu new year, in a muhurta score and in the good days of a year showed nowhere, in Go's replay either.
- **What only the ports have needs tests of its own**: stopping, the clock, indented JSON, a null argument. No golden
  shows them, and breaking them on purpose at first broke no test.
- **The order of calls must not show in a result**, nor a second thread. Both ports replay the golden backwards, shuffled
  and from several threads on one session.
- Write the examples as a user would, early. They showed that Rust had no way to make an instant with a time of day.

## Files and names

One file for each TypeScript file, with the same functions in the same order. How a TypeScript path
becomes a path in the port, and every exception with its reason, is data:
`parity/languages/<language>.json`. The checks read that file and nothing else. Add the entry in the
same change that adds the file.

| key | what it holds |
|---|---|
| `stages` | the parity stages the port has reached |
| `dump`, `api` | the commands that write the parity document and the public API results to stdout |
| `build` | optional: a command that runs once before them |
| `files.basename` | how a file name changes: `lowercase` in Go, `snake` in Rust, `pascal` in Java |
| `files.directories` | where each TypeScript directory goes; the first match wins |
| `files.renamed` | single files that go by another name than the rule gives |
| `files.toPort` | TypeScript files that still have no counterpart. Empty once `full` is reached |
| `files.noTypeScript` | files of the port with no TypeScript counterpart |
| `files.noCounterpart` | TypeScript files the port does not have |
| `symbols.noCounterpart` | exported TypeScript names the port does not have |

An entry that matches nothing fails the check, so a reason cannot outlive its file. Interfaces and
type aliases are not checked by name. In Go a name may be declared anywhere in the package; in Rust
and Java it has to be in the file itself.

## Data tables

Do not type a table again. `bash generate/tables/tables.sh` writes them for Rust and Java, one file
for each TypeScript file and right among the hand-written ones, and `bash ci/tables.sh` checks them.
A file it wrote says so in its first line, and it replaces no file without that line. Go's were typed by hand, before there
was a generator, and its series files have one of their own in `internal/gen`.

| the TypeScript has | Rust | Java |
|---|---|---|
| a list of numbers with a fixed length | `[f64; N]` or `[i32; N]` | `double[]` or `int[]` |
| any other list, or a `Set` | `&[T]` | `List<T>` |
| a `Map`, or a record whose keys are data | `&[(K, V)]` | `Map<K, V>` over a `LinkedHashMap` |
| a record with one entry per member of a union | an array in the enum's order | the same |
| a union of strings | an enum with `as_str()` | an enum with `value()` |
| a field that may be missing | `Option<T>` | `null` |

- Integers are `i32` and `int`. A table with one fraction in it is doubles throughout.
- Never `HashMap`, `Map.of` or `Set.of` for these: their order is not fixed.
- Java allows 64 KB of code in one class initializer and VSOP87 needs 106 KB, so each number table
  of a series sits in a nested class of its own.
- Do not write a big Java map as nested `Map.entry(...)` arguments. The 123 festival names kept
  `javac` busy for more than two minutes. One `put` a line compiles at once.
- `short` is a Java keyword, so that field of `VaraName` is `shortName`. Its JSON key stays `short`.
- `StockMuhurtaRule` belongs to the data. The engine's public rule converts from it.

## Checking a port

1. **Astronomy against outside sources.** Read the files under `testdata/reference/`. This shows
   that the numbers are right. Every language has the same bounds and the same row counts.
2. **Everything against the TypeScript.** The digests and values in `testdata/goldens/`, compared
   for equality. This shows that they are the same numbers.
3. **The whole document.** `bash ci/parity.sh --lang <language>` compares one TypeScript dump with
   the port's. It sees what a golden does not: key order, types, missing fields.
4. **The public API.** The `api` stage replays the calls in `testdata/goldens/api/api-golden.json`.
   The replay may import only what a user of the package can.

Predict a bound or a difference in writing before measuring it
([`docs/validation-tiers.md`](validation-tiers.md)). When a check fails, first run the TypeScript on
the same input: the cause is sometimes a behaviour of the library that both languages have.

## Adding a language

1. Write `parity/languages/<language>.json`.
2. Port `utils/math` and `astronomy/` first, then follow `types, utils, i18n, astronomy, core,
   {jyotish, calendar, muhurta}`.
3. Write the dump. `parity/dump.src.ts` defines the document. Stage `meta` is its header alone and
   needs only the numbers, the text and the JSON writer; `g2` leaves out the festivals and `g3` adds
   the charts, so each can pass before the next part exists. Add a stage to `stages` once it passes.
4. Write the replay of the public API. The argument forms are described in `parity/api.src.ts`.
5. Add the language to `parity/bands.json` with the pins the gate prints. Do not copy another
   language's pins.
6. Add a job to `.github/workflows/ci.yml` and a step to `ci/prerelease.sh`.

# Part 2: Go

`source/go/` is one module. Its path carries the npm major
(`github.com/ishankgupta95/panchang/source/go/v5`), and `panchang/` and `types/` are the only
packages outside `internal/`. Every rule below cost a red test to learn.

## 1. The arithmetic must be the TypeScript's, not merely close to it

TS is canonical (D1). "Accurate" for this port means **agrees with the validated
reference implementation**, not "is the best available approximation". Those come
apart in eight places, and Go's instinct is wrong in all eight. §1.6 is the
other half: where it does *not* come apart, and how to know in advance.

### 1.1 Fused multiply-add: barrier every product that feeds an addition

The Go spec lets an implementation contract `a + b*c` into one fused operation,
and gc does it on arm64. JavaScript never does: ECMAScript requires every
operator to round its own result. Same expression, different double.

```go
sum += s[i] * Sin(phase)            // may fuse: DIVERGES from TS
sum += float64(s[i] * Sin(phase))   // rounds first: matches TS
```

The `float64(...)` generates no code; it forbids an optimisation. The spec:
*"An explicit floating-point type conversion rounds to the precision of the
target type, preventing fusion that would discard that rounding."*

Measured on `trig.go`: **18,725 of 200,000** arguments give a different double
with fusion on. On the lunar series it moved longitude by 3.75e-07 arcsec,
only 9.6× inside the 1e-9 deg parity band.

Cost, measured: **+19.5%** on `Sin`, **+9.3%** on `MoonElpLongitude`, **+3.4%**
on `EvaluateVsop`. Paid deliberately; see §5.

Watch for these shapes, which all fuse:

- Horner polynomials: `c0 + t*(c1 + t*(c2 + …))`
- accumulations: `sum += value * scale`
- sums of squares: `x*x + y*y + z*z` (this one bit `planet.go`)
- a product assigned to a local and added later: contraction crosses statements
- `a + b/c` does **not** fuse; division is never contracted

That fourth bullet is the one that gets read past, and it cost G3.3 a red test.
Six of the seven varga transforms end

```go
degInTargetRashi := (degInSeg / span) * 30           // a product, in a local
return Normalize360(float64(targetRashi*30) + degInTargetRashi)
```

The *first* product was barriered and the second was not; gc fused it across the
statement boundary and D3, D7 and D30 diverged on ~4% of boundary longitudes at
up to 5.684e-14 deg. **Barrier the expression whose result is added, not only the
one written inside the addition.** The seventh transform, `navamsaLongitude`, was
immune and says why: its outermost operation is a *division*, which is never
contracted, so when auditing, ask what the LAST operation before the add is, not
whether a multiplication appears anywhere.

Keep an unbarriered twin in the test file and assert it *does* diverge
(`TestFMABarriersAreLoadBearing`). If it ever stops, either a barrier was lost
from the shipped code or the toolchain stopped contracting. Either way, be told.

Two sites hid from reading the source, and only the compiler's listing showed them:

- **An inlined function fuses its caller's product.** `jsnum.Round(x * 100)` inlines to
  `x*100 - floor(x*100)`, so `Round` has to barrier its own parameter: `float64(x) - f`. Without
  that, a product that rounds up to a tie published a percentage 0.01 low.
- **`2 * p` becomes `p + p`**, which fuses when `p` is itself a product.

`TestNoNewFusedMultiplyAdd` in `internal/jsnum` reads that listing for arm64 and amd64 v3 and fails
on any fused instruction outside its list of exact ones. A product is exact when it cannot need
rounding: half a whole number, or a small integer times 30. Barrier anything else.

### 1.2 Constant expressions: any expression over two literals needs a typed operand

Go folds **untyped** constant expressions at arbitrary precision and rounds once.
JavaScript rounds each literal to a double and then operates.

```go
const a = 23.863801       // untyped
const b = -0.079605       // untyped
a + b + runtimeTerm       // Go adds a+b EXACTLY: diverges

const a float64 = 23.863801   // typed: each step rounds, like JS
```

This is why `computeAyanamsa:krishnamurti` was the **one of five** systems whose
digest failed; the other four happened to round the same way, which is exactly
what makes the class dangerous. It also hit
`KM_PER_LIGHT_DAY = 299_792.458 * 86_400` (Go folds from the exact decimals,
25902068371.2; JS multiplies the nearest double, 25902068371.199997).

- Use `jsnum.PI`, never `math.Pi`, in any derived constant. `math.Pi` carries far
  more than 53 bits.
- When pinning such a constant in a test, pin the **literal double**. Writing the
  assertion as `x == 299_792.458*86_400` re-folds it exactly and asserts the bug
  back in. `TestFrameConstants` asserts both the right value *and* that it is not
  equal to the folded form.

It bites *division* too, and later than you expect. `SUN_RADIUS_AU = 695700.0 /
AU_KM` sat wrong for a whole task because the constant is declared in
`topocentric.go` and first **used** in `riseset.go`, so no golden covered it:
untyped `AuKm` folds from the exact decimal 149597870.7 and gives
`0x3f730c5e4cc04fdd` where V8 gives `…fde`. Fixed by typing the *source*
constant, which fixes every expression over it at once.

`RefractionNearHorizonDeg = 34.0 / 60` is exempt, and the reason is a rule rather
than luck: both operands are exactly representable and IEEE division is correctly
rounded, so folding exactly and dividing two doubles give the same double **by
definition**. The hazard needs an inexact operand. Audit for that, not for the
operator.

### 1.3 Standard-library functions that are not the same function

| TypeScript | do **not** use | use | why |
|---|---|---|---|
| `Math.round` | `math.Round` | `jsnum.Round` | JS ties to +∞, Go ties away from zero. Disagree on every negative tie. In `trig.ts`'s Cody-Waite reduction a q one out **flips the sign**. |
| `Math.sin` `cos` `tan` `asin` `acos` `atan2` `hypot` | `math.*` | `utils.Sin` and so on | Every engine and language rounds these differently. Both trees carry the same port instead: §1.4. |
| `x.toFixed(n)` | `fmt` `%.nf` | `jsnum.ToFixed` | `%f` rounds an exact binary tie half to even, `toFixed` picks the larger magnitude: 66.625 is `66.62` in Go, `66.63` in JavaScript. Used in the CIRCUMPOLAR message. |
| `String(x)` | `strconv.FormatFloat(x,'g',-1,64)` | `jsnum.FormatFloat` | Same value, different spelling (`0.000028547284` vs `2.8547284e-05`; `1e20` vs `1e+20`). Required for the G4.6 byte-identical table gate. |
| `x % y` | `%` (integer-only) or `math.Remainder` | `jsnum.Mod` | `math.Remainder` rounds the quotient to nearest and can return the opposite sign. |
| `Math.floor(a/b)` | `a / b` | integer floor-division | Go truncates toward zero; they differ for every negative non-multiple. See §1.5. |
| `new Date(t)` | `int64(math.Round(t))` | `int64(t)`, after `jsnum.TimeClip(t)` when `t` can be NaN or huge | TimeClip truncates toward zero, and `t` is usually fractional. A NaN or out-of-range `t` gives an Invalid Date; `int64` of it is implementation-defined in Go (0 on arm64). See §1.5. |
| `x ** n` | `math.Pow` | explicit products, in both trees | V8's fdlibm `pow`, Go's `math.Pow` and products are **three different answers**, so `src/` may not use `**` at all. |

### 1.4 Transcendental functions: both trees carry their own

`source/ts/src/utils/math.ts` is a port of fdlibm built only from `+ - * /`, `sqrt`
and `floor`, which IEEE-754 defines exactly. `internal/utils/math.go` is its mirror,
with the §1.1 barriers. A port copies the file line by line, constants included, and
gets the same bits on every machine. `eslint` rejects `Math.sin` and its relatives,
and `**`, anywhere in `src/`.

- **Do not reach for the platform's function**, even where it is more exact. Of
  200,000 inputs, V8 and Go's `math.Sin` or `math.Hypot` disagree on thousands.
- **Do not swap `utils.Sin` and `astronomy.Sin`.** The second is `trig.ts`: 6e-12
  accurate, faster, and used only to sum the series. `frame`, `vsop87` and
  `topocentric` use the first. Follow the TypeScript call by call.
- **Angles must stay below 2^20·π/2.** There is no large-argument reduction; the
  largest angle the library passes is about 1,300 rad.
- **Check accuracy as well as identity.** Two ports with the same mistyped digit
  agree perfectly. `tests/unit/math.test.ts` compares with a 240-bit reference, and
  a wrong last digit in one `tan` coefficient showed up there and nowhere else.

Before this, the worst divergence on any published-shaped quantity was 5.684e-14 deg,
one ULP of 360°, and 3,047 values of the parity document differed. Now none do, and
the two documents are the same bytes.

**When a bound is needed, the floor is set by the largest intermediate, not by the
size of the term that caused it.** `meanOmega` is `125° − 1934.14·T`, which passes
through magnitudes of order 2,000 before `normalize360` folds it back: one ULP
*there* is 2.3e-13 deg, and the fold is an exact subtraction of a multiple of 360,
which **preserves the absolute error**. So find the largest magnitude the value
reaches anywhere on its path and take an ULP of that.

### 1.5 Integers and instants: two conversions JavaScript does differently

Both of these are silent, and both change a *whole* published quantity rather
than an ULP. They cost a red test each in `cache.go`.

**`Math.floor(a / b)` is not `a / b`.** Go's integer division truncates toward
zero, so a direct transcription puts every pre-1970 instant one bucket *later*.
`cache.ts`'s block index is `Math.floor(ms / spanMs)`; transcribed naively, the
parity dump's whole 1912 epoch reads ~50° of lunar longitude wrong, which looks
like a broken ephemeris, not like a rounding bug. Write floor-division:

```go
q := a / b
if a%b != 0 && (a < 0) != (b < 0) { q-- }
```

Do the division in **integers**, not by copying the float expression. It is
exactly `Math.floor(a/b)` and not merely usually: the closest a non-multiple can
come to an integer from below is `1/b`, which for a 4-day span in ms is 2.89e-9
against a half-ULP of 1.86e-9 at the largest quotient the Date range allows.
Prove the margin for your own divisor before relying on it, and sweep both
spellings against each other in the test.

**`new Date(t)` truncates toward zero, and `t` is often not an integer.**
TimeClip runs `ToIntegerOrInfinity`, which truncates, not floors, and the two
differ before 1970. Go's `float64 → int64` conversion truncates identically, so
`int64(t)` is the faithful port. Put the conversion at the same place the
TypeScript puts `new Date(t)` (usually the caller's closure) rather than
rounding inside the function that receives the float. `cache.ts`'s Chebyshev
nodes are at `midMs + halfMs·cos(πk/(n−1))`, fractional at every interior node,
and every one of them is truncated on the way to the ephemeris.

That holds only for a finite `t` within 8.64e15 ms of the epoch. Past it, or for
NaN, JavaScript builds an Invalid Date that the next `validateDate` rejects,
while Go's conversion is implementation-defined: 0 on arm64, a valid 1970
instant. Where a search can run off the range (the Newton loops in
`tithiPravesha.ts` and `varshaphala.ts`), test `jsnum.TimeClip(t)` before the
conversion and return the `INVALID_DATE` error the TypeScript would reach.

### 1.6 What is *robust* to the divergence, and how to tell

This was worked out while both trees still used the platform's functions, and it
holds for any last-digit difference: some code consumes a float's **value** and some
consumes only its **sign**. The second kind is immune, and predicting that in
advance turns a bound into an equality.

`riseSet.ts` is the case that proved it. `altitudeExcess` ended in `Math.asin`
over a dot product built from `sqrt`/`cos`/`sin`, so it differed from Go's by
~1e-13 deg and could not be pinned. But the bracket test is `fLo < 0 && fHi >= 0`,
the subdivision proof asks whether a slope-bounded envelope can cross zero, and
`refine` is bisection: all signs. A sign flips only if a probe lands within
1e-13 deg of the boundary being tested, which at the Sun's 15″/s horizon rate is
2.4e-11 s against a bisection that stops at 0.864 ms. So the branch sequence is
identical, `(lo + hi) / 2` over identical endpoints is the same double, and
**every published rise and set is bit-identical**, verified over 560 cases,
while 5 of the 11 Chebyshev abscissae feeding it differ from V8.

So, before settling for a bound, ask what actually escapes the function:

- a **sign** or a **comparison** → predict an equality, and state the margin
  (how close can an argument get to the boundary before the algorithm stops?);
- a **value** → bound it;
- an **index**, a **count** or a **boolean** → equality, and it is an invariant
  rather than a tolerance (`docs/validation-tiers.md`), so it may never be
  relaxed.

Assert the equality. A failure there is a port defect and says so, where a band
wide enough to absorb it would have said nothing.

### 1.7 `a / b` between integer literals is integer division

The most severe hazard in the port, because it deletes a whole term rather than
an ULP, and it fails silently.

```go
const danjon = 1 + 1/85 - 1/594     // = 1 EXACTLY. Integer division.
const danjon = 1 + 1.0/85 - 1.0/594 // = 1.010081204198851168, bit-identical to V8
```

`eclipseGeometry.ts:82` writes Danjon's atmospheric enlargement of the Earth's
shadow as `1 + 1/85 - 1/594`. JavaScript has one number type; Go's untyped
constants are integers unless one operand says otherwise, so the literal
transcription silently drops the entire 1% enlargement: every shadow radius
wrong, no error anywhere, and the eclipse *still happens*, just at the wrong
size. The module's own docblock puts that at 0.03 of penumbral magnitude and
several minutes of duration.

It happened twice in two tasks. The second was `NAKSHATRA_SPAN = 360 / 27`,
which becomes exactly **13** instead of 13.3333: every nakshatra boundary 0.33°
out, about 40 minutes of Moon, and again no error anywhere.

Scan every ported expression for `<int> / <int>`. It is not only constants:
`(a + b) / 2` on two `int64` instants truncates where JavaScript does not, and
`i / n` inside a loop is 0 for every `i < n`. When the TypeScript means a real
quotient (and it always does, because it has no other kind), write one operand
as a float.

**A loop bound is a division too.** `for (let i = 0; i < MAX_DAYS / STEP; i++)`
runs `ceil(MAX_DAYS / STEP)` iterations in JavaScript and `floor` of it in a Go
int port, one iteration fewer whenever the division is not exact.
`sadeSati.ts` has two: `10950 / 7` = 1564.2857… (1565 against 1564) and
`4380 / 7` = 625.714… (626 against 625). One iteration there is a whole week of
Saturn transit, and the shortfall only shows on an input whose answer lies in the
final step, which no random sweep will reliably generate. Keep the bound
`float64` and compare `float64(i) < maxIters`.

The inverse trap is worth naming too, because it is easy to over-correct into:
**a bisection on instants must stay in floats.** `lo + (hi - lo) / 2` is
fractional whenever the bracket is odd, and the TypeScript keeps it fractional
until `new Date(mid)` truncates. Converting the bracket to `int64` because
"instants are int64" (D4) moves the result by up to a millisecond.

Note this is the *opposite* failure mode from §1.2: there, untyped constants are
too precise (folded at arbitrary precision); here they are not floats at all.
Both are fixed by typing an operand.

#### Before claiming one of these bites, check the arithmetic of the values

Mirror the TypeScript either way: that is D1 and it costs nothing. But do not
*write down a magnitude* for the hazard without checking whether the quantity
involved is exactly representable, because a stated magnitude is a claim and two
of them were wrong in G3.8/G3.9:

- **`buildAntarDashas`'s float cursor.** Predicted "up to 8 ms of accumulated
  carry over nine iterations if a port truncates". Measured **0 ms**, on all 81
  (mahadasha, antardasha) pairs: every antardasha length is
  `years_antar × years_maha × MS_PER_YEAR / 120` and `MS_PER_YEAR / 120` is
  exactly 262,980,000, so the length is an integer and there is no carry to
  accumulate.
- **`findNextEntry`'s float bisection.** Predicted "floors at every step and
  converges elsewhere": the §1.7 inverse trap above, applied. Measured
  **identical on every case**, because the bracket starts at one coarse step,
  `7 × 86,400,000 = 2^10 × 590,625`, and the loop needs only three halvings
  before the width drops below its one-day tolerance. Ten exact halvings
  available, three used.

Both misses have the same shape: reasoning from the *form* of the expression
(`+=` in a loop, `/2` on an odd bracket) without asking about the *values*: an
exact quotient in the first case, a 2-adic valuation in the second. When a hazard
looks like it applies, compute the property it depends on and assert **that** in
the test, so the note fails loudly if a table or a constant later changes and
makes the hazard real.

### 1.8 Signed zero: a `number` has one, a Go `int` does not

JavaScript's `number` is a double, so **every integer-valued quantity in the
TypeScript can be `-0`**. Go's `int` cannot, and the conversion is silent.

```js
nakshatraOf(-5e-324)          // Math.floor(-3.75e-325) === -0, a number
```
```go
int(math.Floor(lon / span))   // Go's division and Floor DO give -0; int(...) drops it
```

Two independent places lose it, and they are not the same rule:

- **`int(x)`**, wherever an index is taken. Go's runtime division and
  `math.Floor` both produce `-0` correctly; the sign dies at the conversion, and
  `float64(index)` is then `+0`.
- **`jsnum.Round`**, which returns `+0` where `Math.round` returns `-0` for any
  small negative argument. Its docblock says so, on the justification that
  "nothing downstream can observe it", true when `trig.go` was its only caller,
  **false** from G2 on, because `Round` now produces published completion
  percentages. It *does* pass a zero through unchanged, sign included, so
  `Round(-0)` is `-0`.

The reason this matters at all is one line of asymmetry at the wire:

| | negative zero |
|---|---|
| `JSON.stringify({v: -0})` | `{"v":0}` |
| Go `json.Marshal` | `{"v":-0}` |

So a Go-side `-0` is a **byte-level parity break** that the numeric bands cannot
see, because `|-0 - 0|` is 0. A TypeScript-side `-0` costs nothing, because
`JSON.stringify` erases it. The dangerous direction is Go producing `-0` where
the TypeScript produces `+0`; measured at G2.1, every divergence ran the other
way.

What to do:

1. `normalize360` collapses `-0` to `+0` and returns [0, 360): that guard is in
   the TypeScript **for this reason**, and it is why nothing reachable in the
   element layer can produce a signed zero. Do not drop it, and do not assume it:
   `TestNoNegativeZeroFromNormalizedLongitudes` sweeps it.
2. Where a golden compares **bit patterns**, a `-0` mismatch is invisible to
   `==` and visible to the digest. Both are useful: at G2.1 a value-equality
   probe reported 0 divergences over 775 pairs while the digest reported a
   mismatch, and the digest was right. When a digest fails and a value check
   passes, suspect the sign of zero first.
3. Do not "fix" a Go `+0` into a `-0` to match. D1 makes the TypeScript
   canonical for *values*; the sign of zero is below the resolution of every
   published format, and contorting an `int` index to carry one would be a
   change to the port's type discipline for something JSON deletes.

### 1.9 A nil slice is `null`; JavaScript's empty array is `[]`

The same class as §1.8 and the same failure mode: a Go default that changes the
**wire format** where no numeric band can see it.

```go
var w []types.UtcWindow           // json.Marshal -> null
w := []types.UtcWindow{}          // json.Marshal -> []
```

JavaScript has one empty array and writes `[]`. So every function whose
TypeScript returns `[]` must return an **empty non-nil slice**, at the producer,
not at the publishing boundary: a `make([]T, 0)` convention applied at the
boundary is the kind of thing that gets forgotten for exactly one of thirty
producers.

Where it bites in `source/ts/src/core/` alone: `computePanchakaRahita` returns `[]` on
every day the Moon spends wholly inside Panchaka (**9 of 90** days in the G2.4
golden), `computeVarjyam` on days with no window, `festivals` when the section is
not requested, and `specialYogas` on most days. `diff.mjs` treats `null` vs `[]`
as a **type** mismatch, so this fails loudly once it is compared, but only at
the full dump, which is the wrong place to find it.

Two shapes that are *not* affected, so the rule needs no exceptions:

- a slice built with `make([]T, 0, n)` and appended to is non-nil even when
  nothing is appended;
- a struct field of slice type that is always assigned from such a builder.

Assert it where the empty case is reachable: marshal the empty result and
compare the bytes to `[]`, rather than only checking `len(result) == 0`.

---

## 2. How to verify a newly ported file

Three layers, and they answer different questions.

1. **Tier 0 (astronomy only, D2).** Read the committed fixture under
   `testdata/` via `repopath.ReadTestData(...)`. Never validate astronomy
   against TS. This says *the numbers are right*.
2. **A golden digest against the TypeScript.** Add accessors to
   `parity/goldens.src.ts`, regenerate with `bash parity/goldens.sh`, and
   assert SHA-256 equality over the IEEE bits across a seeded sweep. This says
   *they are the same numbers*. Every accessor is held to equality: nothing in `src/`
   reaches the platform's math any more, so a bound here would hide a defect.
3. **Structural invariants.** Things a bound cannot express: enum totality, memo
   hit == miss bitwise, a rotation preserving length, GAST advancing 0.9856° per
   solar day, every leap second stepping at ±1 ms.

Bounds are **predicted before they are measured**, in the test's docblock, per
`docs/validation-tiers.md`. A bound chosen after seeing the number is not a bound.

**When a bound misses, find the mechanism before touching the number.** The
first thing to establish is whether the two languages disagree at all: run the
TypeScript on the failing instants directly (esbuild-bundle a five-line probe
against `source/ts/src/`) before assuming a port bug. `cache.go`'s fit bound missed by
350×, and the TypeScript gave the same value at the same millisecond: the cause
was a leap second inside the interpolation block, a property of the UTC time
scale that both languages reproduce. The fix was two bounds, one per mechanism,
plus a test that pins the mechanism (`TestInterpolationAcrossALeapSecond`)
rather than only bounding its effect. Widening one bound until it passes would
have hidden a real and previously undocumented library behaviour.

A corollary worth remembering: **a docblock's measured figure carries its sample
size.** `cache.ts` states its interpolation error as "max error over five
epochs"; over 50,000 it is 1.4× larger on smooth blocks and 500× larger on the
0.15% that straddle a leap second. Read the sample size, not just the number.

### Benchmarks

Two ways the same benchmark lied, both worth knowing before writing one:

- **`b.StopTimer()` inside a tight loop does not survive a large untimed:timed
  ratio.** A cold rise/set day reported 1388 ns against a real ~55 µs. Put the
  setup *inside* the timed region and check that its share is small enough to
  state (the store clear is ~200 ns against 55 µs: 0.4%, and say so).
- **Check the reset actually resets.** `clearRiseSetTracks` used to clear three
  of the four rise/set stores, exactly as it claimed; the fourth lived in another
  file, so the "cold" benchmark was being served warm. If a cold number looks too
  good, the first hypothesis is that nothing was cold. (The gap was closed on
  2026-08-24 and it now clears all four in both languages, but the habit is
  the rule, not the specific store: assert the reset emptied what you think it
  emptied, as `TestClearRiseSetTracksClearsTheEventCache` does.)

- **A session that holds many years makes the next lookup slower.** A day already calculated took 44 µs in Rust with
  a new session and 53 µs after thirty years of festivals, in every language alike, because the data no longer
  fits the processor's cache. Compare two versions with the same calls in the same order, and in turns.

`bash parity/bench-api.sh` times the public API of all four languages with the same cases.

Do not run Go benchmarks while the TypeScript suite is running: `source/ts/tests/perf/perf.test.ts`
makes ratio assertions and is load-sensitive.

### Sample sizes

**A digest accumulator that overflows 2^53 turns the test harness into an FMA
site.** G3.4 folded twelve Ashtakavarga cells with `acc = acc*61 + v`, which
reaches 61^12 = 6.9e21: past 2^53 the accumulator rounds, and a rounding
multiply-then-add is exactly the shape §1.1 says Go fuses and JavaScript does
not. Two of five digests failed, on the two 12-cell folds; the 9- and 10-element
folds passed, which is precisely where the 2^53 line falls. The failure reads as
a port defect and is not one. **Reduce modulo a small prime at every step** so
every intermediate stays exact (then fusion is a no-op, because there is no
rounding for it to skip) and mirror the modulus on both sides.

Digest goldens carry a full sweep and a short prefix of the *same* LCG stream.
The Go test uses the short one by default and the full one under `GEN_FULL=1`,
because `go test ./... -race` runs at every task boundary and the race detector
makes big arithmetic sweeps expensive. Do not carry the sample *values* in
`testdata/`. Regenerate them from the seed on both sides; a differently
generated sample cannot hash to a matching digest, so the digest checks the
generator too. (The first ΔT golden was 8.6 MB before this.)

---

## 3. Structural conventions

- **Docblocks cite TypeScript files as `src/…`**: the package-root shorthand
  (`src/core/tithi.ts`), not the repo path `source/ts/src/…`. The shorthand
  predates the 2026-08-24 restructure and is kept deliberately: it names the
  file inside the npm package, which is what a mirror comment means. Avoid
  `file.ts:NNN` line citations in new comments; they rot every time the
  canonical file grows (four families drifted 3-38 lines on 2026-08-24 alone).

- **One Go file per TS file**, same basename, same function names and order,
  struct fields in the TypeScript's key order (D6: `encoding/json` emits
  declaration order, which is what makes the dump's key-order invariant free).

  **Which TypeScript order: the object literal's, not the interface's.**
  `JSON.stringify` emits keys in *insertion* order, so what the dump contains is
  the order of the literal the function returns, and for the four anga types
  that is not the interface's order at all. `TithiInfo extends ElementBase`
  declares `index, name, completionPercentage, endTime` and adds `paksha, number`
  after; `computeTithiFromLongitudes` returns
  `{index, name, paksha, number, completionPercentage, endTime}`, which is what
  `dump-ts.json` holds. Same story for the daily wrappers, whose `Object.assign`
  appends `startTime, isActiveAtSunrise` and then, at the publishing boundary,
  `startTimeLocal, endTimeLocal`, again not `DailyElementBase`'s declaration
  order. Read the order off the dump, or off the literal; never off the
  interface.

- **A `Date` field becomes `types.JSDate`, a nullable one `*types.JSDate`.**
  Instants stay `int64` everywhere inside the computation (D4); the conversion
  happens at the struct literal that publishes them, because `JSON.stringify`
  renders a `Date` as an ISO 8601 string and a bare `int64` would emit a number.

  **This rule was broken once, and the way it survived is the interesting part.**
  `astronomy.MoonPhaseEvent.TimeMs` was an `int64` with `json:"time"` from G1.11
  until G4.6, emitting `-1830076239031` where the TypeScript writes
  `"1912-01-04T13:29:20.969Z"`. Every gate passed, because `MoonPhaseEvent`
  reaches the parity dump only through the `yearly` section and no stage before
  `full` emitted it; `lunation-golden.json`, which pins those very instants,
  compares them as **numbers**, so it could never see that the published *type*
  was wrong. A golden checks the value; only a whole-document diff checks the
  shape. When you add a published struct, grep its `Date` fields against this
  rule rather than trusting that a golden covers it.
- **Port the docblocks.** They carry measurements and rejected alternatives. A
  comment that says *why* 0.4″ and not 0.1″ is worth more than the constant.
- **Instants are `int64` epoch milliseconds** (D4), not `time.Time`. `time.Time`
  appears only at the public API / JSON boundary.
- **Files with no counterpart** are listed with their reasons in `parity/languages/go.json`, in
  both directions. `internal/treecheck` enforces the list in `go test ./...`
  (`TestTreeCorrespondence`) and `internal/symcheck` does the same for exported names. A test file,
  and an ambient declaration such as `source/ts/src/global.d.ts`, needs no entry.

  Lowercasing a file name is not injective: `foo.ts` and `Foo.ts` in one directory would both claim
  `foo.go`, and one would look ported when it was not. The checker reports that as a collision.

  **`internal/tablejson` is on the list for a reason worth stating**, because it
  looks like a candidate for folding into one of the table packages. The
  serialization it holds (`JSON.stringify(file, null, 2) + '\n'`) is not part
  of any `build*Table` function: the TypeScript builders return an object and the
  *caller* stringifies it, in `generate/generate-*.ts` and `dump.src.ts:1053`. The
  port does not mirror `generate/`, so there is no file for it to live in, and
  three Go call sites need byte-identical output. Duplicating it three times is
  how a byte-identical gate quietly stops being one.
  (`internal/types/dailyelement_json.go` was on this list until the divergence
  it existed for was fixed TS-side; it only ever reproduced a key-order
  difference that `panchang.ts:852` no longer has, and it is deleted.)

- **TypeScript's unit of circularity is the file; Go's is the package.** The
  `source/ts/src/` tree has 23 cross-directory import edges and 22 of them run down one
  layering: `types ← utils ← i18n ← astronomy ← core ← {jyotish, calendar,
  muhurta}`. The twenty-third, `core/panchang.ts → jyotish/{chandraBalam,
  tarabala}.ts`, points back *up*, and against `jyotish/planets.ts →
  core/nakshatra.ts` it is a Go import cycle that will not build.

  **Break the back-edge, by injection, not by moving a function.** The parameter
  is added to the Go signature (`core.NatalResolvers`, wired once by
  `jyotish.CoreNatalResolvers()`); relocating `ComputeNakshatraFromLongitude`
  out of `core/nakshatra.go` would have needed no signature change and would have
  put a function somewhere other than its mirrored file, which is the property
  D1/D6 exist to protect. `EphemerisCtx` is the other injected dependency the
  TypeScript resolves by import, so this is an idiom already in the tree.

  **Nil injected dependency: default or error?** Ask whether nil can arise
  legitimately. A nil `NatalResolvers.ChandraBalam` is only ever *reached* when
  the caller also set `janmaRashi`, so it can only be a wiring mistake and is a
  returned error. Make it a plain error rather than a `PanchangError`: D7
  reserves those for the library's own contract, and `errors.As` then separates
  "you called it wrong" from "the sky did not cooperate".

  **Retire a deferral seam when its deferral ends.** `FestivalsForDay` and
  `InstantFestivals` were function values on `GetDailyPanchang` /
  `GetInstantPanchang` for one reason: `festivals.go` and `dayFestivals.go` were
  Stage G4 and `panchang.go` had to land without them. Both are ported now, both
  are in package `core`, and there is no cycle to break, so the parameters were
  removed and `panchang.go` calls `ComputeDayFestivals` directly, as
  `panchang.ts:769` calls `computeDayFestivals`. An indirection whose stated
  reason has expired is the same smell a TypeScript-side cleanup removed from
  `source/ts/src/`, and it had already grown a real defect: the dump was relying
  on `nil` to blank the instant festival array, so removing the seam silently
  un-blanked it and the g2 document grew 6,406 bytes while
  `_meta.g2.instantFestivalsBlanked` went on saying `true`.

  **The in-package test on the lower side cannot import the upper one**, because
  that is the cycle. Use recording stubs there (which assert *what the resolver
  was called with*, and are stronger than the value check they replace) and put
  the end-to-end wiring test in the upper package, where both are in scope.

- **A fast path that skips part of the day must be output-neutral, and pinned
  as such.** Two callers read only part of a daily panchang and no longer build
  the rest, in both languages: the yearly festival walk and the calendar
  converters read each day through `getDailyLabels` / `core.GetDailyLabels`,
  which runs the daily panchang's own code and returns once the festival list is
  complete, with the same narrowed sections and end times on both sides. What it skips cannot fail for a
  validated date and location: every error there is an index assertion on a
  computed index, a rise or set search past 2^52 ms, or a transition search
  that element rates rule out. Pinned by `TestDailyLabelsMatchTheFullPanchang`
  and `TestConverterDaysReadAsTheFullPanchang`, and by the parity dump, which
  must stay byte-identical. The rise and set caches' struct keys, the zone store
  and `FormatInZone`'s stack buffer are Go-only in the same way (§4).

- **A `*Local` string is rendered exactly once, at the publishing boundary**
  (D14). `panchang.go`'s `withLocal` is the only place in the tree that turns a
  `UtcWindow` into a `TimePeriod`; every core module emits instants and has no
  timezone. A second renderer is how the two get out of step.

- **A TypeScript union with optional keys becomes two Go types, not one type
  with `omitempty`.** `EclipseInfo` is the case: the astronomy producer omits the
  five `*Local` keys entirely and the panchang producer sets all five, so
  `types.DailyEclipseInfo` and `types.EclipseInfo` (the astronomy producer's, the
  one the public `EclipseInfo` name has always meant) are two nominal types with
  the two key sets. `omitempty` cannot express "absent here, null there", and D11's
  trap says why guessing from a value is worse: `isDosha: false` and
  `onsetVara: 0` are meaningful.

  The exceptions are the two genuinely-discriminated unions (`GandaMulaInfo`,
  `PanchakaInfo`), where the inactive arm carries **no** other key and a
  hand-written `MarshalJSON` says so in four lines.
- `consts.go` holds the private constants several `source/ts/src/astronomy/*.ts` files each
  declare (`DAY_MS`, `RAD_TO_DEG`, `DEG_TO_RAD`). TypeScript scopes them per
  module; one Go package cannot. Every value was checked identical at every site
  before merging, and each lists its sites.

## 4. D19 in practice

- **Class A** (scratch buffers): gone. Multi-value returns and stack arrays; a
  `[3]float64` is three registers, so an out-parameter buys nothing. This also
  retires the "consume before the next call" contract `topocentric.ts:78-79` had
  to document obeying.
- **Class B** (memos): on `EphemerisCtx`, one per request, never shared.
  **The zero value is a trap the plan does not flag.** The TypeScript fills memo
  key arrays with `NaN` so an empty slot cannot match; Go's zero value is `0.0`,
  which is `ttDays = 0`, **J2000 itself**, the epoch every polynomial is
  anchored on. Use a live-prefix counter and scan only the filled slots.
- **Class D** (global stores): `internal/store`, a striped, bounded,
  clear-on-overflow map, generic over the key with a caller-supplied hash. Keep
  the exact TS key structures; each key design fixed a recorded historical bug.
  Three rules the first two consumers established:
  - **`build` runs outside the stripe lock**, with a double-checked insert. A
    block costs ~38 µs of ELP and holding a global stripe lock for that
    serialises every unrelated key on the same stripe. Two goroutines may both
    build; that is sound for exactly the reason the store is shared at all (the
    value is a pure function of the key) and the second insert keeps the first
    instance, so at most one is ever visible. Measured 65 builds for 64 keys
    across 32 colliding goroutines.
  - **The cap splits across stripes** (1024/16 = 64). A clear then drops 1/16 of
    the resident set rather than all of it: less disruptive than the TypeScript,
    behaviour-neutral either way, because a cleared entry is rebuilt to the same
    value.
  - **Keep the TypeScript's key: its components, and the exact equality of its
    string.** A struct of raw float64 fields is wrong in one way that matters:
    Go compares float64 map keys with `==`, so a NaN coordinate produces an entry
    that can never be found again and the store grows to its cap on every call,
    where JS stringifies it to `"NaN"` and collides harmlessly; and a key that
    only *usually* matches **splits a cache rather than failing**, so every
    answer stays correct and every one is computed twice, which no test will
    notice. Where a key is built on every lookup, the rise and set event and scan
    caches (`riseSetKey`), Go uses a struct whose fields reproduce the string's
    equality exactly: each number is stored as its bits after the two
    identifications `jsnum.FormatFloat` makes (-0 is 0, every NaN is one NaN),
    and the day index as the bits of its double, as `FormatInt` spells two
    integers alike only when they are one double. Formatting five numbers per
    lookup had cost 15% of a warm repeated day and 25% of a warm festival
    year. The strings are still built in the tests and pinned against the
    TypeScript's, and `TestRiseSetKeyEqualityIsTheStringKeys` pins that the
    struct keys are equal exactly when the strings are. Every other store keeps
    its string key.
  - **Exact-key memos of pure evaluations** (`SearchMoonPhase`, the eclipse
    finders, the Moon's latitude at a syzygy, `GetPlanetPosition`) are stores of
    this class, beside the function each wraps. A value is a function of every
    field of its key (floats keyed by their bits) and of nothing else, so a hit
    is the bits a miss would compute, whatever ran before it, in any Session.
    Never widen a key to a neighbourhood: a new-moon search seeded a millisecond
    differently can end a millisecond apart, so "the lunation already found" is
    not the same key. `TestEphemerisMemoHitsEqualFreshMisses` and the facade's
    `TestResultsDoNotDependOnCallOrder` pin both halves.
  - **A resolved `*time.Location` is kept** (`utils.loadZone`, a store of 1,024):
    `time.LoadLocation` re-reads and re-parses zoneinfo on every call. It is
    immutable, so a kept one answers as a new load would; failures and `"Local"`
    are never kept, and the cap bounds the endless spellings LoadLocation
    accepts for one zone (`"Asia//Kolkata"`).
  - **Do not let two stores share a backing array.** `riseSet.ts`'s scan and
    event caches hold the same `readonly number[]`, which is safe there and is
    not in Go. Store a copy, return a copy from the exported accessor, and keep
    an uncopied `…Shared` variant for the in-package caller that only iterates.
    That keeps the hot path allocation-free while a caller's `sort.Float64s`
    cannot corrupt shared state.
  - **Pad a shard to a cache line.** Two mutexes in one line contend even when
    their maps never collide, which looks like "striping did not help". Write the
    padding as `cacheLine − unsafe.Sizeof(sync.Mutex{}) − unsafe.Sizeof(uintptr(0))`
    so a stdlib size change is a compile error, not silent false sharing.
    Measured: one global mutex is 4.4× slower than 16 stripes at 14 procs.

## 5. When to pay for bit-identity, and when not to

Both decisions above were made the same way: **measure the divergence, compare it
to the parity band, decide.**

| divergence | measured | band | margin | decision |
|---|---|---|---|---|
| FMA in the series loops | 1.04e-10 deg | 1e-9 deg | **9.6×** | pay (+9.3%) |
| `x ** n` in ΔT | 2.1e-14 s | 1 ms | 4.7e10× | bounded at first, now products in both trees |
| platform transcendentals | 5.68e-14 deg | 1e-9 deg | 17,600× | bounded at first (D5), now owned (§1.4) |
| `1/85` as integer division | **1.0% of a shadow radius** | n/a | n/a | a bug; fix it (§1.7) |

Nine times inside a band, with eight layers still to stack on it, is not a
margin. Ten orders inside one is. The rule is not "always chase bit-identity" and
not "never chase it": it is that the answer is a measurement, and it is recorded
with its number. The last two rows were reopened for a reason that is not accuracy:
engines disagree with each other too, and with the functions owned, any two builds
can be compared byte for byte.

The point of the ones that *are* exact is **attribution**: when the G2-G4 dump
diff shows something off, the answer should be "that is a real bug", not "that
might be accumulated rounding".

# Part 3: Rust

- **The platform's math is banned by clippy**, in `source/rust/clippy.toml`: `sin`, `powi`,
  `mul_add`, `round` and the rest. `sqrt`, `floor`, `abs` and `%` are exact and allowed. Rust never
  fuses `a * b + c` on its own.
- **`{}` is not `String(x)`.** It never writes an exponent. And when two shortest texts are equally
  close to the double, Rust takes the upper one and JavaScript the even one: 2072852477396497.25 is
  `2072852477396497.3` in Rust and `...497.2` in JavaScript. That is 49 of 200,000 random doubles.
  Use `jsnum::to_text`.
- **`{:.2}` is not `toFixed(2)`**: it rounds an exact tie to even. Use `jsnum::to_fixed`.
- **`t as i64` never fails**: NaN becomes 0, which is a valid instant. Use `jsnum::time_clip`.
- **The standard library has no time zones.** `utils/tzif.rs` reads the system's files: the 64-bit half
  of a TZif file, and then the rule in its last line for the years after. `TZDIR` comes first, then
  the usual folders. A file name decides the zone, so a name is checked before it joins a path, and
  a folder is searched by hand for another letter case, which only a Mac does by itself.
- Without the default feature `tz`, or on a system without those files (Windows, a bare container),
  only offsets work and a name gives `TIMEZONE_RESOLUTION_FAILED`. Debian and Ubuntu keep old names
  such as `US/Eastern` in the package `tzdata-legacy`.
- A Rust string cannot hold half of a surrogate pair, so the JSON reader refuses one.
- **`f64::max` and `f64::min` drop a NaN** that JavaScript would return. Compare instead, or use
  `clamp`, which keeps it.
- A limit in days can be a fraction or negative: count with an `f64` up to it, as the TypeScript does.
- **One lock per cache makes threads slower than one thread**, also a lock for many readers: they all write
  to its cache line. `Store` has stripes with a lock each, as Go's does. A new cache should be a `Store`.
- A cache that counts its hits behind `&self` needs a `Cell`, so `LongitudeCache` is not `Sync`.
  `Ephemeris` is.
- A module of `types/` is not public, only what is in it: with a public module `types::panchang`, a user
  who writes `use panchang::types::*` can no longer name the crate.
- Public are `Session`, `tables`, `types` and the functions of the crate; the rest is private. The feature
  `internals` opens the modules to the programs in `source/rust/parity`, which is a crate of its own and never
  published.
- **`format!` is slow** for a few short words: `concat` took `ashtakoot` from 0.9 to 0.6 µs. Do not build the name for an
  error before there is one.
- `missing_docs` sees only what a user can reach, and clippy in `ci/rust.sh` makes it an error. The README is a
  doctest, so its code has to compile and run.
- Lint without the default feature too: with it, code that only it uses looks alive.
- **`wasm32-unknown-unknown` works**: no import, and all of the api golden but the calls that name a time zone. It has
  no zone files, and no clock, so `JsDate::now` panics there.
- `serde` is optional and writes only. Its output has the keys of `to_json`, but another writer has its own numbers.

# Part 4: Java

- **The platform's math is banned by a test**, `BannedCallsTest`, which reads the compiled classes:
  all of `StrictMath`, and of `Math` everything but `sqrt`, `floor`, `abs` and a few others that are
  exact. Java never fuses `a * b + c` on its own.
- **`Double.toString` is not `String(x)`**, and before JDK 19 it is not even the shortest text. The
  same goes for `"" + x`, `String.valueOf(x)`, `append(x)` and `BigDecimal.valueOf(x)`; the test
  refuses them all. Use `JsNum.toText`, which works the digits out itself.
- **`Math.round` returns a `long`**, so it has no -0. Use `JsNum.round`.
- **`(long) t` never fails**: NaN becomes 0. Use `JsNum.timeClip`.
- **`ZoneId` is not `Intl`.** It takes `UTC+5` and `Z`, minds the letter case, stops at 18 hours, has 13
  `SystemV/` names of its own and lacks `EST`, `MST`, `HST`, `ROC`, `GMT+0` and `GMT-0`. `Zones` looks
  names up in a list of its own. Its data is the JDK's, not the system's.
- `Instant.toEpochMilli` throws `ArithmeticException` far from 1970. `Session` turns it into
  `INVALID_DATE`.
- `replace` takes every occurrence and JavaScript's takes the first; `replaceFirst` reads a pattern.
- **`34 / 60` is 0**, and `1 / 85` too. Write one side as a double.
- `ConcurrentHashMap` takes no `null`. A search that can find nothing is kept as an `OptionalLong` or an
  `Optional`. It can pass its limit by a few entries when several threads add at once.
- A record that is a key compares its doubles by their bits, so -0 and 0 are two keys. Add `0.0` first
  where they must be one.
- A kept `double[]` is shared by everyone who asks. Never write to it.
- `toLowerCase` turns the Kelvin sign into a plain `k`, so a name outside ASCII is refused first.
- A class of `internal/jyotish` may have the name of a public record: `Dignity`, `Arudha`, `Upagrahas`. Inside that
  package write the record as `Jyotish.Dignity`.
- `utils/timezone.ts` is `Timezones`, because `Timezone` is the public type.
- `utils/math.ts` is `OwnMath`, because a class named `Math` would hide `java.lang.Math`.
- Code that is not public sits under `internal`, and `module-info.java` exports the public packages.
  The parity programs are among the tests, so they are not in the jar.
- **A `StringBuilder` that gets one character at a time is slow.** Local times were 40% of a day already calculated;
  a `byte[]` made that day 18% faster.
- **Android has records without their components.** `getRecordComponents` returns null there, on Android 16 too, and
  R8 renames whatever is looked up by name. So `RecordWriters` writes each record with plain calls. It is generated:
  `java generate/java/RecordWriters.java` after a change to a record, and `ci/java.sh` fails when that was forgotten.
  All of the api golden is right on Android with a minimum of API 26, also in an app that R8 shrank and renamed.
  CI has no Android, so look there again after a change to `JsonValues`.
- Android's regular expressions copy the whole text at every `Matcher.region`. Never step through a long text that way.
- `-Xdoclint` with `-Werror` refuses a public name without docs, on JDK 18 and later. Maven in quiet mode hides which one, so
  `ci/java.sh` prints the warnings when the build fails.
- The names of parameters are not in the class file. `OnlyHereTest` reads them from the source to check that a null
  argument is named.
- There is no formatter without a download, so `SourceFormatTest` holds the few rules that matter.
