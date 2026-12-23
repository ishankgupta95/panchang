//! A festivals table: made once, kept as a file, and read without any calculation.

use panchang::tables::{read_festivals_for_date, read_festivals_year_range};
use panchang::types::*;
use panchang::Session;

fn main() -> Result<(), PanchangError> {
    let pune = GeoLocation::new(18.52, 73.86);
    let mut options = BuildFestivalsTableOptions::new(pune, 330, 2026, 2026);
    options.region = FestivalRegion::Maharashtra;
    options.reference_location = "Pune".into();
    let file: String = Session::new().build_festivals_table(&options)?.to_json();

    // Here on, `file` could as well have come from a disk or from the npm package.
    let table = AnyFestivalsFile::from_json(&file)?;
    let range = read_festivals_year_range(&table);
    println!("{} to {}", range.start, range.end);
    for festival in read_festivals_for_date(&table, "2026-03-19", Language::Hi) {
        println!("{}: {}", festival.key, festival.name);
    }
    Ok(())
}
