# panchang, Rust crate

A Hindu calendar (panchang) and Jyotish engine with its own ephemeris: tithi, nakshatra, yoga, karana,
sunrise and moonrise, festivals, muhurta, birth charts, dashas and compatibility. No ephemeris files, no
network and no dependencies.

This is the Rust port of [`panchang-ts`](https://github.com/ishankgupta95/panchang/tree/master/source/ts). The
TypeScript is canonical, and this crate gives the same results, byte for byte as JSON. That is checked on
every change.

```bash
cargo add panchang
```

Rust 1.75 or newer.

## Quick start

```rust
use panchang::types::{GeoLocation, JsDate, PanchangError, PanchangOptions};
use panchang::Session;

fn main() -> Result<(), PanchangError> {
    let session = Session::new();
    let pune = GeoLocation::new(18.52, 73.86);
    let date = JsDate::utc(2025, 6, 4); // 4 July: months count from 0

    let options = PanchangOptions::new("Asia/Kolkata");
    let Some(day) = session.daily_panchang(date, &pune, &options)? else {
        println!("no sunrise there on that day");
        return Ok(());
    };

    println!("sunrise {}", day.sun.rise_local);
    for tithi in &day.angas.tithis {
        let end = tithi.end_time_local.as_deref().unwrap_or("-");
        println!("{} until {end}", tithi.name);
    }
    println!("{} month", day.calendar.chandramasa.name);
    for festival in &day.festivals {
        println!("{}: {}", festival.key, festival.name);
    }
    Ok(())
}
```

This prints

```text
sunrise 2025-07-04T06:02:39.922+05:30
Shukla Navami until 2025-07-04T16:32:18.633+05:30
Shukla Dashami until 2025-07-05T06:02:59.370+05:30
Ashadha month
```

There are more programs in [`examples/`](examples): a birth chart with its dasha, a year of festivals and
eclipses, and a table kept as a file. Run one with `cargo run --example chart`.

## How it is laid out

- **[`Session`]** has everything that looks at the sky or at a time zone. It keeps what it has worked out, so
  use one for many questions. Threads can share it: there is no lock to put around it, and no result
  depends on what was asked before.
- **The functions of the crate** need no session: what follows from a chart, a dasha, an index or a
  sunrise that you already have, such as [`yogas`] or [`rahu_kalam`].
- **[`tables`]** reads the table files that a session builds, or that the npm package ships. No session either.
- **[`types`]** has every type that these take and return.

The names are those of the TypeScript without `get` and `compute`: `getDailyPanchang` is
[`Session::daily_panchang`] and `computeYogas` is [`yogas`].

## Worth knowing

**An instant is a [`JsDate`](https://docs.rs/panchang/latest/panchang/types/struct.JsDate.html)**, milliseconds since 1970 in UTC. It converts from and to
`std::time::SystemTime`. The panchang of a day is for the civil day the instant falls on in the time zone
of the options: midnight UTC on 4 July is still 3 July in New York. In the year, month and day of
[`JsDate::utc`](https://docs.rs/panchang/latest/panchang/types/struct.JsDate.html#method.utc) a month counts from 0, as in JavaScript.

**The library never asks what time it is.** Where a dasha needs to know which period is running, you give
the instant. [`JsDate::now`](https://docs.rs/panchang/latest/panchang/types/struct.JsDate.html#method.now) is the one function that reads the clock.

**`None` is not an error.** A polar day has no sunrise, a day may have no moonrise, a table may not have a
date. What cannot be answered at all is an `Err` with a [`code`](https://docs.rs/panchang/latest/panchang/types/struct.PanchangError.html#method.code). Go by the
code, never by the text.

**A long call can be stopped.** [`Session::stopping_when`] takes a function that says when. It is asked
between days, and the call then ends with `CANCELLED`.

**A result as JSON** comes from [`to_json`], with the keys and the numbers that the TypeScript gives. The
feature `serde` makes every result `Serialize` too, for other formats. Another writer has its own way with
numbers, such as `1.0` for `1`.

**A `match` on an enum needs a `_` arm**, because a later version may add a value, as it may add a field to a
result. `ALL` on the enum lists the values there are.

## Features

| feature | default | what it does |
| --- | --- | --- |
| `tz` | yes | time zones by name, such as `Asia/Kolkata`, from the zone files of the system. Without it only an offset can be given, in minutes or as `+05:30` |
| `serde` | no | `serde::Serialize` for every result. It is the only thing that brings a dependency |

The crate builds for `wasm32-unknown-unknown`. That target has no zone files, so give an offset
there: a zone by name is the error `TIMEZONE_RESOLUTION_FAILED`. It has no clock either, and `JsDate::now` panics.

## Working on it

`bash ci/rust.sh` runs what CI runs. Read
[`docs/porting.md`](https://github.com/ishankgupta95/panchang/blob/master/docs/porting.md) before changing any
arithmetic.

## Licence

MIT. See [LICENSE](LICENSE).

[`Session`]: https://docs.rs/panchang/latest/panchang/struct.Session.html
[`yogas`]: https://docs.rs/panchang/latest/panchang/fn.yogas.html
[`rahu_kalam`]: https://docs.rs/panchang/latest/panchang/fn.rahu_kalam.html
[`tables`]: https://docs.rs/panchang/latest/panchang/tables/index.html
[`types`]: https://docs.rs/panchang/latest/panchang/types/index.html
[`Session::daily_panchang`]: https://docs.rs/panchang/latest/panchang/struct.Session.html#method.daily_panchang
[`Session::stopping_when`]: https://docs.rs/panchang/latest/panchang/struct.Session.html#method.stopping_when
[`to_json`]: https://docs.rs/panchang/latest/panchang/fn.to_json.html
