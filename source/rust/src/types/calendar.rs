use super::{
    AyanamsaType, FestivalInfo, FestivalRegion, GeoLocation, JsDate, Language, MasaSystem, Text,
    Timezone,
};
use crate::json_writer::json_object;

/// What the listings of a year take. Start from [`YearlyListingOptions::new`]: a day has no default
/// time zone.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct YearlyListingOptions {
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

#[derive(Clone, Debug, PartialEq)]
pub struct FestivalDay {
    /// The instant the day was queried at: its local midnight in the listing of a year (never before
    /// 1900-01-01T00:00Z), the range start's local time of day in that of a range. Read its date in the
    /// listing's time zone, not from its text, which is UTC.
    pub date: JsDate,
    pub festival: FestivalInfo,
}

json_object!(FestivalDay {
    "date": date,
    "festival": festival,
});

#[derive(Clone, Debug, PartialEq)]
pub struct SankrantiEvent {
    /// Civil day the transit is observed on, per the almanac's sunset rule, as the UTC midnight that
    /// falls within that local day: the date's own UTC midnight at or east of UTC, the next one west of
    /// it, so read it in the listing's time zone.
    pub date: JsDate,
    pub moment: JsDate,
    /// Rashi the Sun transitioned INTO (0..11).
    pub rashi: i32,
    pub rashi_name: Text,
}

json_object!(SankrantiEvent {
    "date": date,
    "moment": moment,
    "rashi": rashi,
    "rashiName": rashi_name,
});

string_enum! {
    pub enum Paksha {
        Shukla = "shukla",
        Krishna = "krishna",
    }
}

/// Hindu calendar coordinates of one civil day, read at its sunrise.
#[derive(Clone, Debug, PartialEq)]
pub struct HinduCalendarCoords {
    pub tithi_name: Text,
    /// 1 = Shukla Pratipada … 30 = Amavasya, not the 0..29 used elsewhere.
    pub tithi: i32,
    pub paksha_tithi: i32,
    pub paksha: Paksha,
    /// Carries the 'Adhika' prefix when the month is intercalary.
    pub masa_name: Text,
    /// 0..11, in the configured `masa_system`.
    pub masa_index: i32,
    pub is_adhika: bool,
    pub vikram_samvat: i32,
    pub shaka_samvat: i32,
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
pub struct HinduDateCoords {
    pub vikram_samvat: i32,
    /// 0 = Chaitra … 11 = Phalguna, in the configured `masa_system`.
    pub masa_index: i32,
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
pub struct ConvertOptions {
    pub timezone: Timezone,
    /// Defaults to `Lahiri`.
    pub ayanamsa: AyanamsaType,
    /// Defaults to `Purnimanta`.
    pub masa_system: MasaSystem,
    /// Defaults to `En`.
    pub language: Language,
}

impl ConvertOptions {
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
pub struct BuildFestivalsTableOptions {
    pub location: GeoLocation,
    /// Minutes east of UTC (330 for IST).
    pub timezone_offset_minutes: i32,
    pub start_year: i32,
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
pub struct BuildEclipsesTableOptions {
    pub location: GeoLocation,
    /// Minutes east of UTC (330 for IST), from -720 to 840, else `INVALID_TIMEZONE`; buckets eclipses by
    /// local peak date.
    pub timezone_offset_minutes: i32,
    pub start_year: i32,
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
pub struct BuildMoonPhasesTableOptions {
    /// Minutes east of UTC (330 for IST), from -720 to 840, else `INVALID_TIMEZONE`.
    pub timezone_offset_minutes: i32,
    pub start_year: i32,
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
