//! What the muhurta engine and its table builder take and return.

use super::{
    AyanamsaType, DailyPanchangResult, GeoLocation, JsDate, Language, MasaSystem, MuhurtaFactor,
    Paksha, Text, Timezone,
};
use crate::json_writer::json_object;

string_enum! {
    /// What the karana Vishti does to a day.
    pub enum BhadraMode {
        /// Leaves the score untouched; the default when `MuhurtaRule::bhadra` is `None` and
        /// `exclude_bhadra` is false.
        Ignore = "ignore",
        /// 15 points off.
        Penalize = "penalize",
        /// Vetoes seven whole tithis.
        Exclude = "exclude",
    }
}

/// What makes a day fit for an occasion. Start from [`MuhurtaRule::new`], which asks for nothing, and end a
/// literal with `..MuhurtaRule::new(occasion)`: a minor release may add fields.
///
/// Rule indices: tithi 0..29 (0 = Shukla Pratipada, 29 = Amavasya), nakshatra 0..26 (Ashwini = 0), vara
/// 0..6 (Sunday = 0), yoga 0..26 (Vishkambha = 0). An index outside these never matches. An empty list is
/// the same as none.
#[derive(Clone, Debug, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct MuhurtaRule {
    /// The name of the rule, such as "vivah". `Session::build_muhurta_table` refuses an empty one
    /// and writes it into the file.
    pub occasion: Text,
    /// A name to show, such as "Vivah (wedding)"; it goes into the file of a table.
    pub name: Option<Text>,
    /// Lists tithi indices (0 to 29) that add 10 when the tithi at sunrise is one of them.
    pub auspicious_tithis: Vec<i32>,
    /// Lists tithi indices (0 to 29) that subtract 15 when the tithi at sunrise is one of them and
    /// `auspicious_tithis` did not match.
    pub inauspicious_tithis: Vec<i32>,
    /// Lists nakshatra indices (0 = Ashwini to 26 = Revati) that add 10 when the nakshatra at
    /// sunrise is one of them.
    pub auspicious_nakshatras: Vec<i32>,
    /// Lists nakshatra indices (0 to 26) that subtract 15 when the nakshatra at sunrise is one of
    /// them and the auspicious list did not match.
    pub inauspicious_nakshatras: Vec<i32>,
    /// Lists vara indices (0 = Sunday to 6 = Saturday) that add 10 when the day's vara is one of
    /// them.
    pub auspicious_varas: Vec<i32>,
    /// Lists vara indices (0 to 6) that subtract 15 when the day's vara is one of them and
    /// `auspicious_varas` did not match.
    pub inauspicious_varas: Vec<i32>,
    /// Lists yoga indices (0 = Vishkambha to 26) that add 10 when the yoga at sunrise is one of
    /// them.
    pub auspicious_yogas: Vec<i32>,
    /// Lists yoga indices (0 to 26) that subtract 15 when the yoga at sunrise is one of them and
    /// `auspicious_yogas` did not match.
    pub inauspicious_yogas: Vec<i32>,
    /// `None` is `Ignore`, unless `exclude_bhadra` is set.
    pub bhadra: Option<BhadraMode>,
    /// The older way to say `BhadraMode::Exclude`; when both are set, `bhadra` wins.
    pub exclude_bhadra: bool,
    /// Tithi 10 / 25 at sunrise.
    pub exclude_ekadashi: bool,
    /// Zeroes a day whose tithi at sunrise lies in the other fortnight; `None` takes both. Factor
    /// code paksha.
    pub require_paksha: Option<Paksha>,
    /// Zeroes a day in an intercalary lunar month, read from the daily panchang's
    /// `calendar.chandramasa.is_adhika`; factor code adhika_masa.
    pub exclude_adhika_masa: bool,
    /// Zeroes a day whose daily panchang eclipse is there; factor code eclipse.
    pub exclude_eclipse: bool,
    /// Zeroes a day whose nakshatra at sunrise is a Ganda Mula one
    /// (`inauspicious.ganda_mula.active`); factor code ganda_mula.
    pub exclude_ganda_mula: bool,
    /// Only a Panchaka carrying a dosha vetoes; a Wednesday or Thursday spell ("Samanya") has none.
    pub exclude_panchaka: bool,
    /// Kharmas: the Sun in sidereal Dhanu or Meena at sunrise or at sunset, so the day of a
    /// Sankranti in daylight counts. Factor code kharmas.
    pub exclude_kharmas: bool,
    /// Chaturmas by the tithi at sunrise: from the first sunrise in Ashadha Shukla Ekadashi or later, up
    /// to but not including the first in Kartika Shukla Ekadashi or later. An adhika month inside it
    /// counts; Adhika Ashadha does not. Factor code chaturmas.
    pub exclude_chaturmas: bool,
    /// Amavasya at sunrise. Factor code amavasya.
    pub exclude_amavasya: bool,
    /// The Sun's sidereal sign at sunrise or at sunset, 0 = Mesha … 11 = Meena. Factor code solar_month.
    pub exclude_solar_months: Vec<i32>,
    /// Amanta lunar month at sunrise whatever the masa system, 0 = Chaitra … 11 = Phalguna. Factor code
    /// lunar_month.
    pub exclude_lunar_months: Vec<i32>,
    /// Score the classical Vara x Tithi yogas at +10 / −15. Defaults to `true`.
    pub vara_tithi_yogas: bool,
}

impl MuhurtaRule {
    /// With the defaults for everything else.
    pub fn new(occasion: impl Into<Text>) -> MuhurtaRule {
        MuhurtaRule {
            occasion: occasion.into(),
            name: None,
            auspicious_tithis: Vec::new(),
            inauspicious_tithis: Vec::new(),
            auspicious_nakshatras: Vec::new(),
            inauspicious_nakshatras: Vec::new(),
            auspicious_varas: Vec::new(),
            inauspicious_varas: Vec::new(),
            auspicious_yogas: Vec::new(),
            inauspicious_yogas: Vec::new(),
            bhadra: None,
            exclude_bhadra: false,
            exclude_ekadashi: false,
            require_paksha: None,
            exclude_adhika_masa: false,
            exclude_eclipse: false,
            exclude_ganda_mula: false,
            exclude_panchaka: false,
            exclude_kharmas: false,
            exclude_chaturmas: false,
            exclude_amavasya: false,
            exclude_solar_months: Vec::new(),
            exclude_lunar_months: Vec::new(),
            vara_tithi_yogas: true,
        }
    }
}

/// One day's verdict against a `MuhurtaRule`, returned by `Session::score_muhurta` and embedded in
/// every `MuhurtaDay`.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct MuhurtaScore {
    /// The day, as the instant it was asked for.
    pub date: JsDate,
    /// 0..100.
    pub score: i32,
    /// Clears every hard exclusion and scores ≥ 50.
    pub passes: bool,
    /// English diagnostics: unlocalized, not a stable format, branch on `factors`.
    pub reasons: Vec<String>,
    /// Every input to the score, in the order applied; a zeroed day has exactly one.
    pub factors: Vec<MuhurtaFactor>,
}

json_object!(MuhurtaScore {
    "date": date,
    "score": score,
    "passes": passes,
    "reasons": reasons,
    "factors": factors,
});

/// A [`MuhurtaScore`] and the day it was found from.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct MuhurtaDay {
    /// The day, as the instant it was asked for.
    pub date: JsDate,
    /// 0..100.
    pub score: i32,
    /// Clears every hard exclusion and scores ≥ 50.
    pub passes: bool,
    /// English diagnostics: unlocalized, not a stable format, branch on `factors`.
    pub reasons: Vec<String>,
    /// Every input to the score, in the order applied; a zeroed day has exactly one.
    pub factors: Vec<MuhurtaFactor>,
    /// The whole panchang of the day.
    pub panchang: DailyPanchangResult,
}

json_object!(MuhurtaDay {
    "date": date,
    "score": score,
    "passes": passes,
    "reasons": reasons,
    "factors": factors,
    "panchang": panchang,
});

/// Start from [`MuhurtaScoreOptions::new`]: a day has no default time zone.
#[derive(Clone, Debug, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct MuhurtaScoreOptions {
    /// Fixes the local calendar day and the year boundaries. It has no default.
    pub timezone: Timezone,
    /// Defaults to `Lahiri`.
    pub ayanamsa: AyanamsaType,
    /// The language of the panchang of each day. The reasons are English either way.
    pub language: Language,
    /// Defaults to `Purnimanta`.
    pub masa_system: MasaSystem,
    /// Also list the days that do not pass. The score of one day does not look at it.
    pub include_failures: bool,
}

impl MuhurtaScoreOptions {
    /// With the defaults for everything else.
    pub fn new(timezone: impl Into<Timezone>) -> MuhurtaScoreOptions {
        MuhurtaScoreOptions {
            timezone: timezone.into(),
            ayanamsa: AyanamsaType::Lahiri,
            language: Language::En,
            masa_system: MasaSystem::Purnimanta,
            include_failures: false,
        }
    }
}

string_enum! {
    /// One of the seven classical yogas of a weekday and a tithi.
    pub enum VaraTithiYogaType {
        /// Auspicious.
        Siddha = "siddha",
        /// Auspicious.
        Amrita = "amrita",
        /// Inauspicious.
        Dagdha = "dagdha",
        /// Inauspicious.
        Visha = "visha",
        /// Inauspicious.
        Hutasana = "hutasana",
        /// Inauspicious.
        Krakacha = "krakacha",
        /// Inauspicious.
        Samvartaka = "samvartaka",
    }
}

string_enum! {
    /// Whether a yoga of a weekday and a tithi helps or hurts.
    pub enum VaraTithiYogaPolarity {
        /// The day gains by it.
        Auspicious = "auspicious",
        /// The day suffers by it.
        Inauspicious = "inauspicious",
    }
}

/// One combination yoga firing for a vara (0 = Sunday) and tithi pair, from `vara_tithi_yogas`. The
/// tithi is taken by number, index mod 15 plus 1, so both pakshas match alike.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct VaraTithiYoga {
    /// The yoga.
    pub r#type: VaraTithiYogaType,
    /// Auspicious for Siddha and Amrita, inauspicious otherwise.
    pub polarity: VaraTithiYogaPolarity,
}

json_object!(VaraTithiYoga {
    "type": r#type,
    "polarity": polarity,
});

/// Start from [`BuildMuhurtaTableOptions::new`].
#[derive(Clone, Debug, PartialEq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct BuildMuhurtaTableOptions {
    /// The rule to score. Its occasion must not be empty.
    pub rule: MuhurtaRule,
    /// The place every day is scored for, validated the same way the daily panchang validates its
    /// location.
    pub location: GeoLocation,
    /// Minutes east of UTC, e.g. 330 for IST; also groups days into local dates.
    pub timezone_offset_minutes: i32,
    /// Inclusive.
    pub start_year: i32,
    /// Inclusive.
    pub end_year: i32,
    /// Also store the days that do not pass. Default `false`.
    pub include_failures: bool,
    /// Defaults to `Lahiri`.
    pub ayanamsa: AyanamsaType,
    /// Defaults to `Purnimanta`.
    pub masa_system: MasaSystem,
    /// The language to score in. A table has no such texts, so this does not change it.
    pub language: Language,
    /// A name for the place, copied into the file.
    pub reference_location: String,
    /// Copied into the file. The library does not read the clock, so it stays empty unless it is set.
    pub generated_at: String,
    /// `None` is the text that explains the table.
    pub note: Option<String>,
}

impl BuildMuhurtaTableOptions {
    /// With the defaults for everything else.
    pub fn new(
        rule: MuhurtaRule,
        location: GeoLocation,
        timezone_offset_minutes: i32,
        start_year: i32,
        end_year: i32,
    ) -> BuildMuhurtaTableOptions {
        BuildMuhurtaTableOptions {
            rule,
            location,
            timezone_offset_minutes,
            start_year,
            end_year,
            include_failures: false,
            ayanamsa: AyanamsaType::Lahiri,
            masa_system: MasaSystem::Purnimanta,
            language: Language::En,
            reference_location: String::new(),
            generated_at: String::new(),
            note: None,
        }
    }
}
