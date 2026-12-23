# `ci/`: the sync discipline

The scripts live in `ci/` at the repository root, not under either language,
because not one of them is single-language: `tree.sh` compares the two trees,
`goldens.sh` runs the TypeScript to write the Go module's fixtures, `parity.sh`
runs both, and `hygiene.sh` and `release-check.sh` are repository-wide.

This was meant to start the day stage G2 landed. G2 landed on 2026-08-23 and this
landed on 2026-08-24, so it is overdue rather than new, and the gap is the point:
**for every day this was not here, a `source/ts/src/` change could land without
its Go counterpart and nothing would have said so.** That is not hypothetical:
the `MasaSystem` / `GetBounds` drift was found by hand, because no gate could see
it.

Eleven pieces, in the order they should run and roughly in order of what they
cost:

| | what it answers | where | runs |
|---|---|---|---|
| **hygiene** | did a rule that regresses silently regress? em/en dashes, absolute developer paths, links to documents that do not ship, the vendor name. First step of the `typescript` job, since it needs no toolchain and takes a second | `hygiene.sh` | every PR |
| **tree correspondence** | did a `source/ts/src/` file or an exported name arrive without a counterpart in a port, or a port's file without a justification? | `tree.sh` → `internal/cmd/treecheck` → `internal/treecheck` and `internal/symcheck` | every PR, as `TestTreeCorrespondence` inside `go test` |
| **parity** | does each port still agree with the TypeScript, leaf for leaf, inside the parity bands? | `parity.sh` → `parity/run.mjs` → `parity/gate.mjs` + `parity/tables-gate.mjs` over `parity/bands.json` | every PR, stages `meta`, `g2` and `full` |
| **public API** | does every public function pass its arguments and options on? | `parity.sh api` → `parity/api-gate.mjs` over `testdata/goldens/api/` | every PR, and as `TestPublicAPIGolden` inside `go test` |
| **data tables** | are the Rust and Java data tables still what the generator writes, and do they read back as the TypeScript's values? | `tables.sh` → `generate/tables/tables.sh`, then `rustc` and `javac` | every PR, in the `parity` job |
| **Rust** | is it formatted, documented, free of lints and of the platform's math, does it give the goldens, has it a counterpart for every export, and do the examples print what they should? | `rust.sh` | every PR, there also on Rust 1.75 |
| **Java** | the same | `java.sh` | every PR, there on JDK 17 |
| **time zones** | do Rust and Java read every IANA zone on this machine as Node does? | `timezones.sh` → `parity/timezones-gate.src.ts` | **release only**: zone data on a runner changes without a commit |
| **goldens** | did `source/ts/src/` behaviour move without the pinned answers moving with it? | `goldens.sh` → `parity/goldens.sh` | **release only**, §2.2 |
| **generators** | does each language's generated coefficient series still match the generator that writes it? | `GEN_FULL=1 go test ./internal/gen/` and `generate/notes/ephemeris-generate.sh` | **release only** |
| **festival years** | does each once-a-year festival fall exactly once a year from 1900 to 2100, in six cities? The ordinary suites run the same test on 14 sampled years | `FESTIVALS_FULL=1 go test ./internal/calendar/ -run TestOnceAYearFestivalsFallOnce` | **release only** |

**Goldens** and **generators** run in `ci/prerelease.sh` on `darwin/arm64` and **not** on any runner. The
generators still compute with V8's own `Math`, so a runner can disagree with them in the last digit.
The goldens no longer do, but that has not been measured off the pinning host; see §2.2.

**Know what that costs, because generators is the one gate with no substitute on the PR path.**
Both languages ship a truncated copy of the same published coefficient tables, and each copy is
written by a generator. Editing a generated file without editing its generator is silent until
somebody regenerates, at which point the edit vanishes. Neither half runs in the ordinary suite
either: the Go one self-skips without `GEN_FULL=1` because it takes three minutes, and the
TypeScript side has no test at all. Both drifted during the 2026-08-29 cleanup and neither
ordinary suite noticed. So between releases, a generated-file edit is caught by nobody. If that
becomes a real problem rather than a theoretical one, the Go half can run on any host once the
byte-exact comparison is relaxed to the truncation budgets.

and, separately from CI, `release-check.sh` + [`docs/release.md`](release.md) for the
third item, release lockstep.

---

## 1. The workflow, and where it lives

One file, `.github/workflows/ci.yml`, with five gate jobs and nothing else:

| job | what it gates | roughly |
|---|---|---|
| `typescript` | hygiene, then the npm package: typecheck, lint, the suite, the Hermes syntax check, and that `dist/` packs | 7 min |
| `go` | the Go module: gofmt, vet, the full suite, and `-race` where goroutines are (`ci/go-race.sh`) | 6 min |
| `parity` | the implementations agreeing, leaf for leaf, inside the bands, and the Rust and Java data tables | 5 min |
| `rust` | the Rust crate: `ci/rust.sh`, then a build and the tests on the oldest Rust it supports | 1 min, not measured yet |
| `java` | the Java library: `ci/java.sh` on JDK 17 | 1 min, not measured yet |

They run concurrently, so a pull request settles in about seven minutes.

**There is no release job, and that is deliberate.** [`docs/release.md`](release.md) documents a
manual release: run `ci/prerelease.sh`, run `release-check.sh`, then tag and `npm publish` by
hand. A `changesets/action` job did sit in `release.yml`, but it targeted a `main` branch this
repository has never had, so it had never once run. Rather than wire up a publish path nobody
uses, it is gone. Nothing in CI writes, publishes, tags or pushes.

**Why one file and not four.** Concurrency groups and `needs:` are both scoped to a workflow, so
four files could not share either. The split was made on the reasoning that a red check should
name its own cause; well-named jobs do that just as well, and one file does not raise the
question of which lane a check is in.

Every script the workflow calls lives in `ci/` and is runnable by hand, which is
deliberate: the workflow is a thin shim over scripts that can be debugged locally,
rather than logic that only exists inside a YAML file nobody can run.

**Required status checks are the job names**, not the workflow or the file: they
are now `typescript`, `go`, `rust`, `java` and `parity`. Branch protection has to be updated by
hand when these change, or every pull request waits forever on checks that no
longer run.

### Why it says `master`

The workflows were originally written against `main`, which this repository has
never had, so several jobs had never executed at all and carried latent failures
for months. Check `git ls-remote --heads origin` before changing that line.

The first real run, on 2026-08-30, went red on five checks. Four of them were one
cause: this repository pins bit-exact artifacts on `darwin/arm64` and the runners
are `linux/amd64`. See §4. The fifth was a `console.warn` in `src/` that
typechecked only because `@types/node` happened to arrive as an optional peer of
vitest; it is now a declared devDependency.

**Nothing here writes.** `permissions: contents: read` is set at the file level and no job
raises it, so the whole workflow can only read the repository.

---

## 2. The three gates

### 2.1 Tree correspondence: `bash ci/tree.sh`

The highest-value piece here, and the cheapest: under a second.

`source/ts/src/a/b/cName.ts` must have `source/go/internal/a/b/cname.go` (`source/ts/src/types/*.ts`
maps to the public `source/go/types/*.go` instead), and vice versa. The
mapping and the exceptions in both directions are data, in
`parity/languages/<language>.json`, with a reason for each, and every language there is
checked. Each exported function and constant of a file that has a counterpart must be
declared there too. These conditions fail the build:

- a `source/ts/src/` file, or an exported name in one, with no counterpart and no entry;
- a file of the port mirroring nothing, with no entry;
- an entry matching no file on disk (a justification outliving its file);
- a file listed under `toPort` that has a counterpart by now;
- two `source/ts/src/` files whose names differ only in case, which the lowercasing rule
  would send to one Go path.

The same check is `TestTreeCorrespondence` in `go test ./...`, so it also runs at
every local task boundary for free. `internal/treecheck`'s tests drive each of
the four conditions to a failure on synthetic trees, and
`TestCheckRepoOnASyntheticTree` does it through the real filesystem: a checker
only ever run on a passing tree has never been observed to do anything.

Exit codes: **0** clean, **1** drift, **2** the checker could not run. CI must
not collapse 2 into 0; a mapping file the parser cannot read would otherwise disable
the gate in silence.

### Data tables: `bash ci/tables.sh`

Rust and Java take their data from the TypeScript: the three coefficient series, the two
languages, the matching, porutham, ashtakavarga and saham tables, the special yoga sets and the
stock muhurta rules. `generate/tables/tables.sh` writes them, and `generate/tables/spec.ts` says
which export takes which shape. The script checks two things:

- the committed files are exactly what the generator writes now;
- compiled by `rustc` and `javac` and read back, they hold the TypeScript's values, every double
  bit for bit. The expected listing comes from walking the TypeScript's exports and not from
  `spec.ts`, so a table the generator drops is a missing line.

The generator stops on an export or an exported type that `spec.ts` does not list. Run
`bash ci/tables.sh files` for the first check alone, which needs only Node. It takes 2 s in all.

### 2.2 Goldens: `bash ci/goldens.sh`, and why it is not in CI

`parity/goldens.sh` regenerates all **42** `testdata/goldens/**/*-golden.json` from
the *TypeScript* tree. Rerunning it must be a no-op; this asserts that by
checksum, so it works on a tree where `go/` is not yet tracked by git.

**It runs in `ci/prerelease.sh` on the pinning host, not on a runner.** The first
real CI run put four goldens on the diff (`jyotish/sadesati`, `shadbala`,
`upagrahas`, `varshaphala`) while the same script on `darwin/arm64` reported all
34 of that time byte-identical. The goldens are the TypeScript's own answers, and `src/` then
called V8's native `Math` in about 120 places, so they carried the host's last ULP
with them. Since 2026-12-22 `src/` uses only its own functions
(`docs/porting.md` §1.4), so the goldens should come out the same on every host.
The parity document does, on linux/x64. The goldens themselves have not been regenerated
there yet, and until they have, this stays here.

Dropping it from CI is safe by transitivity, because `parity` is still on the
pull-request path: parity says the TypeScript equals the Go leaf for leaf inside
the bands, and `go test ./...` says the Go equals every committed golden, so the
TypeScript equals the goldens within band for everything the dump samples. And
`dump.src.ts` does sample all four of the goldens that moved. The byte-exact
snapshot was the weaker of two overlapping gates and the only one that cannot run
off the host that pinned it.

A golden that changes is a review event, never a re-pin: predict the delta and
its cause first (`docs/validation-tiers.md`).

### Time zones: `bash ci/timezones.sh`

The `timezone` golden holds what the functions do with given offsets, on every machine. This holds the
offsets themselves: all 597 names in `parity/zones.txt`, in 2025 and in 2090, as Rust reads them from
the system and Java from the JDK, against Node. It prints the version of each and every zone that differs.

A difference fails unless `parity/zone-differences.json` explains it for exactly those two versions, and
an explanation that is no longer needed fails too. So an update of Node, macOS or the JDK can turn
this red with no change in the code. Look at what it prints: if the newer data is the cause, add an entry.
To see whether it is, point `TZDIR` at zone files of Node's version; Rust must then agree in every zone.

### 2.3 Parity: `bash ci/parity.sh [stages…] [--lang <name>|all] [--allow-pin-drift]`

One TypeScript dump per stage, compared with the dump of every language asked for;
then the table byte gate. The languages are the files in `parity/languages/`, and all
of them run unless `--lang` names one. With no stage named, `meta`, `g2`, `g3`, `full`
and `api` all run, each for the languages that have reached it
([`docs/parity.md`](parity.md)).

Everything about a stage (labels, the environment each side needs, the bands,
the pins) comes out of **`parity/bands.json`**, which is the only place those
numbers live. The bands are shared; the pins are kept per language and host, so a new
language never inherits Go's. Two severities, and the difference is the design:

- **BAND**: the bands in `docs/parity.md`. Zero tolerance on invariants, 1 ms on
  published instants, 1e-9 on published degrees. A breach is a defect, always
  fatal, and a band moves only with a written prediction and Ishank's approval.
  It has moved once, for the eclipse-table row at G4.5.
- **PIN**: where the port measures *today*, far inside the band: leaf counts,
  the total number of changed values, the worst |Δ| and where it is, and the
  **document byte size**, which is watched because at G4.2 a 6,406-byte growth
  was the only thing that named a real bug while the leaf diff said nothing. A
  pin breach is a review event; `--allow-pin-drift` downgrades pin breaches to
  notices so an investigation is not blocked by its own gate, and CI never passes
  it. A result *tighter* than a pin is a loud NOTICE, never a failure.

`node --test parity/gate.test.mjs` drives those checks to a
failure on documents small enough to read, including that `--allow-pin-drift`
waives a pin and never a band.

**The tables.** All twelve files are byte-identical. The three eclipse tables were
not until 2026-12-22, so `tables-gate.mjs` also has a masked comparison: every byte
but the digits of `obscuration` and `magnitude`, which take the numeric band. No
file uses it now; it stays for a port that needs it.

**The public API stage.** The dump calls internal packages, so it cannot see a public
function that swaps two arguments or drops an option. The `api` stage can.
`parity/api.src.ts` lists calls to every public function, most of them more than once
with other options, and `testdata/goldens/api/api-golden.json` holds the calls with the
results the TypeScript gives. Each language replays that file through its public API
only, and every result has to match byte for byte. There is no band and no pin. The
generator fails if an export has no call, or if a changed option does not change the
answer.

Measured on 2026-12-22 with 562 one-line breakages of `panchang.go` that still compile
(two arguments swapped, one dropped, the wrong function called): the tests of the public
package caught 213 and the replay catches 507. The other 55 return the same results.
On 2026-12-23 the public files of Rust and Java were broken in 364 and 404 ways. The replay catches all but the
ones that cannot matter: a longer limit on a search that ends before it, two arguments of a sum in the other order.
Three did matter and led to four more calls: an ayanamsa that is lost.

---

## 3. Measured cost

2026-08-24, Apple M3 Max (14 cores), node v24.4.1, go1.26.4, all with
`/usr/bin/time`. A GitHub-hosted runner has 4 cores: scale the CPU-bound rows up
and read these as a floor.

| step | wall | peak RSS |
|---|---|---|
| `tree.sh` | 0.05 s | n/a |
| `go build ./...` (warm) | 0.36 s | n/a |
| `go test ./...` | 18.2 s | n/a |
| `go test ./... -race` | 170 s | n/a |
| `goldens.sh` | 57 s | n/a |
| TS dump (g2 / g3 / full) | 5.3 / 5.5 / 15.2 s | 340 / 340 / 378 MB |
| Go dump (g2 / g3 / full) | 2.4 / 2.5 / 8.1 s | 32 / 31 / 38 MB |
| `gate.mjs` (g2 / g3 / full) | 2.2 / 2.2 / 2.3 s | 2.47 / 2.48 / **2.51 GB** |
| `tables-gate.mjs` | < 1 s | small |
| `gate.test.mjs` (26 tests) | 0.6 s | small |
| **`parity.sh` (all three + tables)** | **44.1 s** | 2.5 GB |
| `npm run test:run` | 26 s | n/a |

Disk: **1.41 GB** for the six dumps, in `parity/out/`, which is gitignored and
must stay that way.

**The gate needs 2.5 GB, not 12.** `--max-old-space-size=12000` appears in every
earlier handoff and is headroom, not a requirement: measured with
`/usr/bin/time -l`, the full gate peaks at 2,514,599,936 bytes. The scripts here
pass **4096**, which leaves 60% of headroom and fits every hosted runner,
including the 7 GB macOS arm64 ones. This is the fact that decides the whole CI
design: the full parity gate is affordable on a standard runner, so there is no
need for a reduced PR sample or a nightly-only job.

`go test ./... -race` is the long pole, not parity. Per package here:
`internal/calendar` 166.5 s, `internal/jyotish` 107.9 s, `internal/astronomy`
54.3 s, `internal/core` 42.2 s, `internal/muhurta` 27.5 s.

**So the race run is narrowed, and the narrowing is enforced.** `ci/go-race.sh` is what CI and the release run. Only
`internal/store`, `internal/core` and `internal/astronomy` start a goroutine or
touch `sync`; `internal/calendar` and `internal/jyotish`, the top two rows above,
start none at all, so racing them instruments code that cannot have a data race.
It races the three that can, the generator's parallel sweep and the parallel festival test, and nothing else.
That would be a silent trap the first time a goroutine or a parallel test appeared elsewhere, so `ci/hygiene.sh` has a
rule that fails if one does.

**The 10 minute default is the right guard, and it is measured rather than assumed.** `go test`
times out per test binary, not per run, and CI now races only store, core and astronomy. On the
runner those measure 1.9 s, 147.0 s and 295.9 s raced, so the worst binary sits at about half the
600 s default. The ordering also matters and is worth not breaking: go's timeout fires before the
job's `timeout-minutes: 20` and prints a goroutine dump naming the hung test, where the job timeout
kills the runner with no diagnostic. No explicit `-timeout` is set, because setting one to its own
default would be noise; revisit if a single package passes roughly 400 s on the runner.

**CI runs `parity.sh meta full api`, not every stage.** g2's document is contained
in g3's and g3's in full's, full's numeric leaves cover both, and `tables-gate.mjs`
only runs on `full` anyway, so one stage buys back two thirds of the dump work and
two of the three 2.5 GB gate passes. `ci/prerelease.sh` still runs them all.
A port that has not reached `full` needs a step for its highest stage instead.

---

## 4. Which runner, and what the two hosts actually do

**The bands hold on every host, and a pin may only be a measured value.** That is why
the pins are keyed by `platform/arch`, and why a host with no block is not a failure: the gate
asserts the bands, prints the block to paste, and says so.

**Everything measured below predates 2026-12-22**, when both languages stopped using
the platform's math. On darwin/arm64 the two documents are now the same bytes, with
every numeric pin at 0. linux/x64 was measured the same day, with the images named in
`parity/bands.json`: both documents at every stage, the twelve tables and the public API
results are the same bytes as on darwin/arm64, and the pins are now equal on the two
hosts. That was x86-64 translated on Apple silicon; the first CI run will be the first
native one.

The two hosts were measured at G5.2 and the comparison below is kept because its
*shape* is the finding, even though the numbers moved on 2026-08-30:

| | darwin/arm64 | linux/x64 |
|---|---|---|
| invariants · shifted instants | **0 · 0** | **0 · 0** |
| worst \|Δ\| g2 | 1.7053025658242404e-13 | **the same, bit for bit** |
| worst \|Δ\| g3 / full | 3.410605131648481e-13 | **the same, bit for bit** |
| numeric leaves g2 / g3 / full | 3 / 99 / 101 | **4 / 98 / 100** |
| changed values g2 / g3 / full | 3389 / 4241 / 4344 | **5109 / 5893 / 6017** |
| worst leaf at g2 | `moon.siderealLongitude` | **`sun.siderealLongitude`** |
| table gate | 9 identical, 10 lines, worst 6.203371150093062e-15 | **identical in every respect** |

### The 2026-08-30 re-pin, and its cause

Freezing the Chebyshev abscissae (below) moved the Go side and left the
TypeScript side exactly where it was. Predicted before the change, from the fact
that the Go Moon abscissa at k=2 sat one ULP *above* V8's and the freeze moves it
onto V8's: the Go dump's Moon leaves shift, the TypeScript dump does not move at
all, and the disagreement tightens rather than loosens. Measured after:

| stage | Go bytes | changed values | worst \|Δ\| |
|---|---|---|---|
| g2 | 250723471 → 250723499 | 3014 → **2264** | 1.7053e-13 → **1.1369e-13** |
| g3 | 251330044 → 251330072 | 3796 → **3046** | unchanged |
| full | 255539442 → 255539455 | 3896 → **3141** | unchanged |

TypeScript document bytes did not move at any stage, all 34 goldens stayed
byte-identical, and **no band was breached at any stage**. g2's worst leaf stayed
`moon.siderealLongitude`, which is the leaf the frozen Moon abscissa feeds, so the
prediction and the measurement agree on the mechanism and not merely on the sign.
The two implementations now agree on about 750 more values per stage than before.

**The cause is the platform, not the toolchain.** Measured by running the
TypeScript dump on linux under node **v24.4.1**, the exact version darwin uses:
250,723,677 bytes, byte-identical to linux under v24.19.0, and 3 bytes off
darwin's 250,723,680 under that same v24.4.1. A Node patch bump did not move the
document at all; changing OS and architecture did. Pinning the Node patch
version would therefore buy nothing.

**The two implementations are not equally portable, and that is a lead worth
following.** Comparing each build against *itself* across architectures, at g2:

- TS arm64 vs TS amd64: **1 leaf, 14 changed values**, worst 5.684e-14.
- Go arm64 vs Go amd64: **4 leaves**, worst 1.705e-13, over **2,102**
  `sun.siderealLongitude` and **1,780** `moon.siderealLongitude` values.

So the Go build is markedly less architecture-stable than V8 is. And the
direction is the surprising part: `sun.siderealLongitude` matches the TypeScript
**exactly on arm64** and differs on amd64, which is why linux g2 has four
differing leaves where darwin has three. `docs/porting.md` §1.1's FMA barriers are the
obvious suspect (gc contracts `a + b*c` on arm64 and not on amd64 at
`GOAMD64=v1`), but no site has been named, and the observed direction is not the
one a naive reading of that predicts. Left as a follow-up rather than guessed at
here.

**The runner.** The blocking `parity` job runs on `ubuntu-latest`. The old `linux/x64`
pin block was taken under Docker with `--platform linux/amd64` on Apple
silicon, that is, **Rosetta-translated x86-64**, and no native run was ever made.

**That block went stale on 2026-08-30 and was deleted.** The one there now is from
2026-12-22.
Two things moved underneath them on 2026-08-30. First, the Chebyshev abscissae in
`cache.ts` and `cache.go` are now frozen to V8's literal values rather than
computed through each platform's cosine (see below), which shifts the Go side's
Moon leaves by an ULP on every host. Second, deleting a stale block is better than
carrying it: `gate.mjs` treats a missing host
as bands-only, printing the exact JSON to paste, so a host with no block harvests
its own replacement on a green run instead of failing on a pin nobody has
re-measured.

**The abscissae freeze closed the follow-up this section left open.** The lead
above was right that the direction was surprising and that no site had been named.
The site was not an FMA barrier at all: `ChebyshevLongitude`'s constructor built
its interpolation grid with `Math.cos` on one side and `math.Cos` on the other,
and those disagree by one ULP at k=2 of the Moon's ten-node grid on arm64, and at
more nodes on amd64. That one grid feeds every interpolated longitude, which is
why the whole cached path moved between architectures and why
`sun.siderealLongitude` matched exactly on arm64 and differed on amd64. Both
languages now read the same eighteen frozen constants. Measured after the freeze:
`GOARCH=amd64` reproduces `TestLongitudeCacheBitIdenticalToTypeScript` with 4 of 8
accessors bit-identical, the same count as arm64, where before it failed outright.
The Moon half stays merely bounded for a structural reason that no freeze can fix:
`moon.ts` reaches `atan2` and `sun.ts` does not.

## 5. Running it all by hand

Everything, in the order it should run:

```bash
bash ci/prerelease.sh
```

That is also the release gate. It takes under three minutes on an M-series Mac with 14 cores. The tests with a
time limit come first and alone, on purpose. The rest measures no time, so it runs side by side: the TypeScript suite
and coverage; the goldens; Go; Rust and Java, then what uses their builds (time zones, packages, parity). The two
series generators split their work over every core, so each comes last in its chain and fills the cores that are free.

It keeps about 12 of the 14 cores busy from start to end, so more overlap wins little: only less work does.
When it grows, look for one test file or one
generator that runs alone at the end, and split it. That is why the slowest sweeps have a file for each
century or epoch, and the goldens three parts. `ci/goldens.sh` writes into a folder of its own, so that nothing
has to wait for it. Coverage leaves out the long sweeps (`source/ts/vitest.config.ts`): the suite has just run
them, and leaving them out can only lower the number. Do not lower the priority of the chains: macOS then moves
them to its slow cores, and that run took 40% more processor time.

`source/ts/tests/perf/perf.test.ts` makes ratio assertions and its own docblock
puts the contention failure rate at "half of all full-suite runs". Running the npm
suite alongside the Go race suite cost the G4.6 session a false red and cost the
2026-08-24 session a second one before the rule was re-read. In CI the same rule is
expressed as scheduling, by keeping `typescript` and `go` in separate jobs.

Three of the steps in that script are there because CI cannot run them: `goldens.sh`
and the two generator reproductions are pinned to `darwin/arm64` (§2.2), and
coverage runs most of the suite a second time on the same commit for a threshold
that has never once caught a regression. Run `ci/prerelease.sh` on the pinning host
or its answer means nothing; it prints a warning if you do not.

The individual pieces, when a single one is what you want:

```bash
bash ci/hygiene.sh                                          # 1 s
bash ci/tree.sh                                             # under 1 s
bash ci/rust.sh                                             # 9 s, 25 s after a change
bash ci/java.sh                                             # 24 s, needs Maven and a JDK, 17 or later
bash ci/packages.sh                                         # 5 s, after ci/java.sh: each package from outside
bash ci/timezones.sh                                        # 16 s, after ci/java.sh
bash ci/goldens.sh                                          # 57 s, pinning host only
node --test parity/gate.test.mjs                            # 0.6 s
bash ci/parity.sh                                           # 45 s, all stages
bash ci/parity.sh api --lang go                             # 2 s, the public API only
java generate/java/RecordWriters.java                       # after a change to a Java record; ci/java.sh checks it
bash ci/tables.sh                                           # 2 s, needs rustc and a JDK, 17 or later
npm --prefix source/ts run typecheck                        # covers src, tests, the parity harness and the table generator
npm --prefix source/ts run test:run                         # 26 s, NOT while the Go race suite runs
cd source/go && gofmt -l . && go vet ./... && go test ./... -count=1
bash ci/go-race.sh                                          # 60 s
```

`-count=1` matters when a file in `testdata/` has changed. Go's test cache only watches files inside
the module, and `testdata/` is outside it, so a cached run still says ok. CI starts with no cache.
