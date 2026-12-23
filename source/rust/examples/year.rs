//! The festivals, the eclipses and the days for a wedding in one year, and how to stop such a search.

use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Arc;

use panchang::types::*;
use panchang::Session;

fn main() -> Result<(), PanchangError> {
    let session = Session::new();
    let pune = GeoLocation::new(18.52, 73.86);
    let zone = Timezone::from("Asia/Kolkata");

    let options = YearlyListingOptions::new(zone.clone());
    let days = session.festivals_for_year(2026, &pune, &options)?;
    println!("{} days with a festival", days.len());

    for eclipse in session.eclipses_for_year(2026, &pune, &zone)? {
        println!("{} {} {}", eclipse.peak, eclipse.subtype, eclipse.kind);
    }

    let wedding = panchang::stock_muhurta_rule("vivah").unwrap();
    let options = MuhurtaScoreOptions::new(zone.clone());
    let from = JsDate::utc(2026, 1, 1);
    let to = JsDate::utc(2026, 2, 1);
    let mut found = session.auspicious_dates_in_range(&wedding, from, to, &pune, &options)?;
    found.sort_by_key(|day| -day.score);
    println!(
        "{} scores {}",
        &found[0].date.to_string()[..10],
        found[0].score
    );

    // Another thread, or a timer, sets this.
    let stop = Arc::new(AtomicBool::new(true));
    let stoppable = session.stopping_when(move || stop.load(Ordering::Relaxed));
    let options = YearlyListingOptions::new(zone);
    let error = stoppable
        .festivals_for_year(2026, &pune, &options)
        .unwrap_err();
    println!("{}", error.code());
    Ok(())
}
