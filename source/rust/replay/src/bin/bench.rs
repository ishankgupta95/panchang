//! Times the public API: the cases of `parity/bench-api.src.ts`. Run it through `parity/bench-api.sh`.

use std::hint::black_box;
use std::time::Instant;

use panchang::types::*;
use panchang::Session;

const DAY: i64 = 86_400_000;

fn run<T>(
    name: &str,
    times: i32,
    each: f64,
    mut body: impl FnMut(i32) -> Result<T, PanchangError>,
) {
    let mut took: Vec<f64> = (0..times)
        .map(|i| {
            let start = Instant::now();
            black_box(body(i)).unwrap();
            start.elapsed().as_secs_f64() * 1e6 / each
        })
        .collect();
    took.sort_by(f64::total_cmp);
    println!("{name} {:.1}", took[took.len() / 2]);
}

fn main() {
    let session = Session::new();
    let place = GeoLocation::new(18.5204, 73.8567);
    let zone = Timezone::from(330);
    let listing = YearlyListingOptions::new(330);

    run("festivals_year", 30, 1.0, |i| {
        session.festivals_for_year(1950 + i, &place, &listing)
    });
    run("eclipses_year", 30, 1.0, |i| {
        session.eclipses_for_year(1900 + i, &place, &zone)
    });
    run("phases_year", 20, 1.0, |i| {
        session.moon_phases_for_year(1930 + i, &zone)
    });
    let vivah = panchang::stock_muhurta_rule("vivah").unwrap();
    let scoring = MuhurtaScoreOptions::new(330);
    run("muhurta_60", 20, 1.0, |i| {
        let start = JsDate::utc(1980 + i, 0, 1);
        let end = JsDate::from_ms(start.ms() + 59 * DAY);
        session.auspicious_dates_in_range(&vivah, start, end, &place, &scoring)
    });
    // Another session: the years that the first one keeps would slow down the lookups.
    let session = Session::new();
    let options = PanchangOptions::new(330);
    let month = |i: i32| -> Result<(), PanchangError> {
        for k in 0..30 {
            black_box(session.daily_panchang(
                JsDate::utc(2010, 0, 1 + i * 30 + k),
                &place,
                &options,
            )?);
        }
        Ok(())
    };
    run("new_day", 40, 30.0, month);
    run("known_day", 40, 30.0, |i| month(39 - i));
    let birth = |i: i32| {
        JsDate::from_ms(JsDate::utc(2021, 0, 1).ms() + (f64::from(i) * 1.37 * DAY as f64) as i64)
    };
    let chart = BirthChartOptions::default();
    run("rashi", 400, 1.0, |i| {
        session.rashi_chart(birth(i), &place, &chart)
    });
    run("shadbala", 400, 1.0, |i| {
        session.shadbala(birth(400 + i), &place, &chart)
    });
}
