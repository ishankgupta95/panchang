//! Reading the table files of the TypeScript package, or those a [`Session`](crate::Session) builds. No
//! session is needed.
//!
//! A file comes from its text by the `from_json` of its type. The festival and the moon phase files have
//! two shapes, which [`AnyFestivalsFile`](crate::types::AnyFestivalsFile) and
//! [`AnyMoonPhasesFile`](crate::types::AnyMoonPhasesFile) hold.
//!
//! ```
//! use panchang::tables::{read_festivals_for_date, read_festivals_year_range};
//! use panchang::types::*;
//! use panchang::Session;
//!
//! // Most programs would read a file that is there already.
//! let pune = GeoLocation::new(18.5204, 73.8567);
//! let options = BuildFestivalsTableOptions::new(pune, 330, 2026, 2026);
//! let text = Session::new().build_festivals_table(&options)?.to_json();
//!
//! let file = AnyFestivalsFile::from_json(&text)?;
//! assert_eq!(read_festivals_year_range(&file).end, 2026);
//! let found = read_festivals_for_date(&file, "2026-11-08", Language::En);
//! assert!(found.iter().any(|festival| festival.name.contains("Diwali")));
//! # Ok::<(), PanchangError>(())
//! ```

pub use crate::calendar::eclipses_table::{
    read_eclipses_for_date, read_eclipses_for_year, read_eclipses_year_range,
};
pub use crate::calendar::festivals_table::{
    read_festivals_for_date, read_festivals_for_year, read_festivals_year_range,
};
pub use crate::calendar::moon_phases_table::{
    read_moon_phases_for_date, read_moon_phases_for_year, read_moon_phases_year_range,
};
pub use crate::muhurta::muhurta_table::{
    read_best_muhurta_days, read_muhurta_for_date, read_muhurta_for_year, read_muhurta_occasion,
    read_muhurta_year_range,
};
