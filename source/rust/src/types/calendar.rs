use super::{
    AyanamsaType, FestivalInfo, FestivalRegion, GeoLocation, JsDate, Language, MasaSystem, Text,
    Timezone,
};
use crate::json_writer::json_object;

/// What the listings of a year take. Start from [`YearlyListingOptions::new`]: a day has no default
/// time zone.
#[derive(Clone, Debug, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct YearlyListingOptions {
    /// The time zone whose local days are listed. It has no default.
    pub timezone: Timezone,
    /// Defaults to `Lahiri`.
    pub ayanamsa: AyanamsaType,
    /// Defaults to `Purnimanta`.
    pub masa_system: MasaSystem,
    /// Defaults to `En`.
    pub language: Language,
    /// Defaults to `All`.
    pub region: FestivalRegion,
}

impl YearlyListingOptions {
    /// With the defaults for everything else.
    pub fn new(timezone: impl Into<Timezone>) -> YearlyListingOptions {
        YearlyListingOptions {
            timezone: timezone.into(),
            ayanamsa: AyanamsaType::Lahiri,
            masa_system: MasaSystem::Purnimanta,
            language: Language::En,
            region: FestivalRegion::All,
        }
    }
}

/// One festival emission from `Session::festivals_in_range` and `Session::festivals_for_year`. A
/// day with several festivals yields one `FestivalDay` per festival, all sharing the same `date`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct FestivalDay {
    /// The instant the day was queried at: its local midnight in the listing of a year (never before
    /// 1900-01-01T00:00Z), the range start's local time of day in that of a range. Read its date in the
    /// listing's time zone, not from its text, which is UTC.
    pub date: JsDate,
    /// The daily panchang's `FestivalInfo` for this emission.
    pub festival: FestivalInfo,
}

json_object!(FestivalDay {
    "date": date,
    "festival": festival,
});

/// One solar ingress from `Session::sankrantis_for_year`: the Sun's sidereal longitude crossing a
/// 30 degree sign boundary.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct SankrantiEvent {
    /// Civil day the transit is observed on, as the UTC midnight that falls within that local day: the
    /// date's own UTC midnight at or east of UTC, the next one west of it, so read it in the listing's
    /// time zone. A transit in the first half of the night keeps the day before it; Makara after sunset
    /// does not. In region Odisha every transit keeps the day before it until 22:00 local mean time.
    pub date: JsDate,
    /// The transit instant in UTC, found by bisection to within one second.
    pub moment: JsDate,
    /// Rashi the Sun transitioned INTO (0..11).
    pub rashi: i32,
    /// Rashi's name in language: Mesha, Vrishabha, ... Meena in English.
    pub rashi_name: Text,
}

json_object!(SankrantiEvent {
    "date": date,
    "moment": moment,
    "rashi": rashi,
    "rashiName": rashi_name,
});

string_enum! {
    /// The lunar fortnight.
    pub enum Paksha {
        /// The waxing fortnight: tithi 1 to 15, ending at Purnima.
        Shukla = "shukla",
        /// The waning fortnight: tithi 16 to 30, ending at Amavasya.
        Krishna = "krishna",
    }
}

/// Hindu calendar coordinates of one civil day, read at its sunrise.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct HinduCalendarCoords {
    /// The localized name of the tithi current at sunrise.
    pub tithi_name: Text,
    /// 1 = Shukla Pratipada … 30 = Amavasya, not the 0..29 used elsewhere.
    pub tithi: i32,
    /// The tithi's 1 to 15 number within its paksha; 15 is Purnima in Shukla and Amavasya in
    /// Krishna.
    pub paksha_tithi: i32,
    /// The lunar fortnight.
    pub paksha: Paksha,
    /// Carries the 'Adhika' prefix when the month is intercalary.
    pub masa_name: Text,
    /// 0..11, in the configured `masa_system`.
    pub masa_index: i32,
    /// True in an intercalary (adhika) month: the Sun is in the same sidereal sign at both new
    /// moons bounding the lunation.
    pub is_adhika: bool,
    /// The Vikram year, which advances at the new moon that begins Chaitra: Gregorian year plus 57
    /// from then on, plus 56 before.
    pub vikram_samvat: i32,
    /// The Shaka year, advancing at the same new moon: Gregorian year minus 78 from then on, minus
    /// 79 before.
    pub shaka_samvat: i32,
    /// The localized weekday name.
    pub vara_name: Text,
    /// 0 = Sunday … 6 = Saturday.
    pub vara_index: i32,
}

json_object!(HinduCalendarCoords {
    "tithiName": tithi_name,
    "tithi": tithi,
    "pakshaTithi": paksha_tithi,
    "paksha": paksha,
    "masaName": masa_name,
    "masaIndex": masa_index,
    "isAdhika": is_adhika,
    "vikramSamvat": vikram_samvat,
    "shakaSamvat": shaka_samvat,
    "varaName": vara_name,
    "varaIndex": vara_index,
});

/// A Hindu date to look for. A [`HinduCalendarCoords`] turns into one, which finds its day again.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct HinduDateCoords {
    /// The Vikram year the date falls in; the scan is centred on Gregorian year `vikram_samvat`
    /// minus 57 and matches only days in that samvat.
    pub vikram_samvat: i32,
    /// 0 = Chaitra … 11 = Phalguna, in the configured `masa_system`.
    pub masa_index: i32,
    /// Must be `Paksha::Shukla` or `Paksha::Krishna`.
    pub paksha: Paksha,
    /// 1 to 15.
    pub paksha_tithi: i32,
    /// Only days of an intercalary month. Without it both kinds of month match.
    pub adhika_only: bool,
}

impl From<&HinduCalendarCoords> for HinduDateCoords {
    fn from(coords: &HinduCalendarCoords) -> HinduDateCoords {
        HinduDateCoords {
            vikram_samvat: coords.vikram_samvat,
            masa_index: coords.masa_index,
            paksha: coords.paksha,
            paksha_tithi: coords.paksha_tithi,
            adhika_only: false,
        }
    }
}

/// Start from [`ConvertOptions::new`]: a day has no default time zone.
#[derive(Clone, Debug, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct ConvertOptions {
    /// Required: it fixes the local calendar day whose sunrise is read. Unset is an
    /// `INVALID_TIMEZONE` error and a zone name that cannot be loaded is
    /// `PanchangErrorCode::TimezoneResolutionFailed`.
    pub timezone: Timezone,
    /// Defaults to `Lahiri`.
    pub ayanamsa: AyanamsaType,
    /// Defaults to `Purnimanta`.
    pub masa_system: MasaSystem,
    /// Defaults to `En`.
    pub language: Language,
}

impl ConvertOptions {
    /// With the defaults for everything else.
    pub fn new(timezone: impl Into<Timezone>) -> ConvertOptions {
        ConvertOptions {
            timezone: timezone.into(),
            ayanamsa: AyanamsaType::Lahiri,
            masa_system: MasaSystem::Purnimanta,
            language: Language::En,
        }
    }
}

/// Start from [`BuildFestivalsTableOptions::new`].
#[derive(Clone, Debug, PartialEq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct BuildFestivalsTableOptions {
    /// The place whose sunrise the days go by.
    pub location: GeoLocation,
    /// Minutes east of UTC (330 for IST).
    pub timezone_offset_minutes: i32,
    /// The first Gregorian year included; years outside the engine's 1900 to 2100 span are
    /// rejected.
    pub start_year: i32,
    /// The last Gregorian year included, at or after `start_year`.
    pub end_year: i32,
    /// Defaults to `En` and `Hi`. The order is that of the texts in the file.
    pub languages: Vec<Language>,
    /// Defaults to `Lahiri`.
    pub ayanamsa: AyanamsaType,
    /// Defaults to `Purnimanta`.
    pub masa_system: MasaSystem,
    /// Defaults to `All`.
    pub region: FestivalRegion,
    /// A name for the place, copied into the file.
    pub reference_location: String,
    /// Copied into the file. The library does not read the clock, so it stays empty unless it is set.
    pub generated_at: String,
    /// `None` is the text that explains the table.
    pub note: Option<String>,
}

impl BuildFestivalsTableOptions {
    /// With the defaults for everything else.
    pub fn new(
        location: GeoLocation,
        timezone_offset_minutes: i32,
        start_year: i32,
        end_year: i32,
    ) -> BuildFestivalsTableOptions {
        BuildFestivalsTableOptions {
            location,
            timezone_offset_minutes,
            start_year,
            end_year,
            languages: Language::ALL.to_vec(),
            ayanamsa: AyanamsaType::Lahiri,
            masa_system: MasaSystem::Purnimanta,
            region: FestivalRegion::All,
            reference_location: String::new(),
            generated_at: String::new(),
            note: None,
        }
    }
}

/// Start from [`BuildEclipsesTableOptions::new`].
#[derive(Clone, Debug, PartialEq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct BuildEclipsesTableOptions {
    /// The reference observer, degrees north and east, used for the local solar circumstances and
    /// for visibility. Latitude and Longitude are copied into the meta; elevation is not.
    pub location: GeoLocation,
    /// Minutes east of UTC (330 for IST), from -720 to 840, else `INVALID_TIMEZONE`; buckets eclipses by
    /// local peak date.
    pub timezone_offset_minutes: i32,
    /// The first Gregorian year included; years outside the engine's 1900 to 2100 span are
    /// rejected.
    pub start_year: i32,
    /// The last Gregorian year included, at or after `start_year`.
    pub end_year: i32,
    /// Defaults to `En` and `Hi`. The order is that of the texts in the file.
    pub languages: Vec<Language>,
    /// Default `true`. `false` also lists below-horizon eclipses, which carry no sutak.
    pub visible_only: bool,
    /// A name for the place, copied into the file.
    pub reference_location: String,
    /// Copied into the file. The library does not read the clock, so it stays empty unless it is set.
    pub generated_at: String,
    /// `None` is the text that explains the table.
    pub note: Option<String>,
}

impl BuildEclipsesTableOptions {
    /// With the defaults for everything else.
    pub fn new(
        location: GeoLocation,
        timezone_offset_minutes: i32,
        start_year: i32,
        end_year: i32,
    ) -> BuildEclipsesTableOptions {
        BuildEclipsesTableOptions {
            location,
            timezone_offset_minutes,
            start_year,
            end_year,
            languages: Language::ALL.to_vec(),
            visible_only: true,
            reference_location: String::new(),
            generated_at: String::new(),
            note: None,
        }
    }
}

/// Start from [`BuildMoonPhasesTableOptions::new`].
#[derive(Clone, Debug, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct BuildMoonPhasesTableOptions {
    /// Minutes east of UTC (330 for IST), from -720 to 840, else `INVALID_TIMEZONE`.
    pub timezone_offset_minutes: i32,
    /// The first Gregorian year included; years outside the engine's 1900 to 2100 span are
    /// rejected.
    pub start_year: i32,
    /// The last Gregorian year included, at or after `start_year`.
    pub end_year: i32,
    /// Defaults to `En` and `Hi`. The order is that of the texts in the file.
    pub languages: Vec<Language>,
    /// A name for the place, copied into the file.
    pub reference_location: String,
    /// Copied into the file. The library does not read the clock, so it stays empty unless it is set.
    pub generated_at: String,
    /// `None` is the text that explains the table.
    pub note: Option<String>,
}

impl BuildMoonPhasesTableOptions {
    /// With the defaults for everything else.
    pub fn new(
        timezone_offset_minutes: i32,
        start_year: i32,
        end_year: i32,
    ) -> BuildMoonPhasesTableOptions {
        BuildMoonPhasesTableOptions {
            timezone_offset_minutes,
            start_year,
            end_year,
            languages: Language::ALL.to_vec(),
            reference_location: String::new(),
            generated_at: String::new(),
            note: None,
        }
    }
}
