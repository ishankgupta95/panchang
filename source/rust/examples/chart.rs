//! A birth chart, its yogas and its dasha, and a match of two charts.

use panchang::types::*;
use panchang::Session;

fn main() -> Result<(), PanchangError> {
    let session = Session::new();
    let pune = GeoLocation::new(18.52, 73.86);
    let birth = JsDate::utc_time(1990, 4, 15, 4, 30, 0);

    let chart = session.rashi_chart(birth, &pune, &BirthChartOptions::default())?;
    println!(
        "lagna {} {:.2}",
        chart.lagna.rashi.name, chart.lagna.degree_in_rashi
    );
    for placed in &chart.planets {
        println!(
            "{} in {}, house {}",
            placed.planet, placed.rashi.name, placed.house
        );
    }
    for yoga in panchang::yogas(&chart, &ComputeYogasOptions::default())? {
        println!("{}", yoga.name);
    }

    // The library never asks what time it is: `JsDate::now()` would do so here.
    let as_of = JsDate::utc(2026, 0, 1);
    let moon = &chart.by_planet[&GrahaName::Moon];
    let dasha = panchang::vimshottari_dasha(birth, moon.longitude, as_of)?;
    println!("{} mahadasha", dasha.current_maha_dasha_lord);

    let (boy, girl) = (NatalMoon::new(0, 1), NatalMoon::new(4, 10));
    let matched = panchang::ashtakoot(&boy, &girl, AshtakootOptions::default())?;
    println!("{} of 36", matched.total_score);
    Ok(())
}
