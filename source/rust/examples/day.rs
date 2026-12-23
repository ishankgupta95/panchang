//! The panchang of one day.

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
