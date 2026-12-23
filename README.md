# panchang

A Hindu calendar (panchang) and Jyotish engine with its own ephemeris: tithi,
nakshatra, yoga, karana, sunrise and moonrise, festivals, muhurta, birth charts,
dashas and compatibility. No external ephemeris files, no runtime dependencies,
nothing to download at startup.

Four languages, one set of answers, one version number.

| language | install | docs |
|---|---|---|
| **TypeScript** | `npm install panchang-ts` | [`source/ts/README.md`](source/ts/README.md) |
| **Go** | `go get github.com/ishankgupta95/panchang/source/go/v5` | [`source/go/README.md`](source/go/README.md) |
| **Rust** | `cargo add panchang` | [`source/rust/README.md`](source/rust/README.md) |
| **Java** | `io.github.ishankgupta95:panchang` on Maven Central | [`source/java/README.md`](source/java/README.md) |

**Full documentation: [dharmagya.app/docs/panchang-ts](https://dharmagya.app/docs/panchang-ts)**,
covering every option, result field, table format, accuracy bound and performance note.
Each language's README has its own install and quick start.

## How they relate

The TypeScript is canonical. The others are not separate implementations that happen to
agree: they reproduce the TypeScript's arithmetic, and a harness compares each with it leaf
for leaf over a document of roughly 255 MB on every change, so a divergence fails the
build rather than reaching a caller. All four write the same bytes.

Dates and rules are validated against a published almanac and pandit consensus, never
against the library's own output. Where a classical rule admits more than one reading,
the narrower one wins.

## Layout

```
source/ts/        the npm package
source/go/        the Go module: panchang/ and types/ are the public API, internal/ the port
source/rust/      the Rust crate: Session, tables and types are the public API
source/java/      the Java library: the package and its types are the public API, internal/ the port
testdata/         golden files, shared by every language
generate/         cross-language generators and their research notes
ci/               the gates
docs/             parity, porting, CI, releases
```

## Working on it

```bash
bash ci/prerelease.sh
```

Every gate. The npm suite runs alone, because its speed tests fail when anything else uses the
CPU; the rest runs side by side after it. Two gates compare bytes that
this machine's floating point pinned, so they only mean anything on the architecture
the goldens were generated on. [`docs/ci.md`](docs/ci.md) says which and why CI cannot
run them.

A change to `source/ts/src/` needs a matching file and matching symbols in Go, Rust and Java,
enforced rather than asked for. The exceptions are in `parity/languages/`, a file for each.
[`docs/parity.md`](docs/parity.md) covers the bands and how they move,
[`docs/porting.md`](docs/porting.md) the rules that keep them there, and
[`docs/release.md`](docs/release.md) how the four packages are released together.

## Licence

MIT. See [LICENSE](LICENSE).
