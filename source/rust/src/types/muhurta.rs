//! What the muhurta engine and its table builder take and return.

use super::{
    AyanamsaType, DailyPanchangResult, GeoLocation, JsDate, Language, MasaSystem, MuhurtaFactor,
    Paksha, Text, Timezone,
};
use crate::json_writer::json_object;

string_enum! {
    /// What the karana Vishti does to a day.
    pub enum BhadraMode {
        Ignore = "ignore",
        /// 15 points off.
        Penalize = "penalize",
        /// Vetoes seven whole tithis.
        Exclude = "exclude",
    }
}

/// What makes a day fit for an occasion. Start from [`MuhurtaRule::new`], which asks for nothing.
///
/// Rule indices: tithi 0..29 (0 = Shukla Pratipada, 29 = Amavasya), nakshatra 0..26 (Ashwini = 0), vara
/// 0..6 (Sunday = 0), yoga 0..26 (Vishkambha = 0). An index outside these never matches. An empty list is
/// the same as none.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct MuhurtaRule {
    pub occasion: Text,
    pub name: Option<Text>,
    pub auspicious_tithis: Vec<i32>,
    pub inauspicious_tithis: Vec<i32>,
    pub auspicious_nakshatras: Vec<i32>,
    pub inauspicious_nakshatras: Vec<i32>,
    pub auspicious_varas: Vec<i32>,
    pub inauspicious_varas: Vec<i32>,
    pub auspicious_yogas: Vec<i32>,
    pub inauspicious_yogas: Vec<i32>,
    /// `None` is `Ignore`, unless `exclude_bhadra` is set.
    pub bhadra: Option<BhadraMode>,
    /// The older way to say `BhadraMode::Exclude`; when both are set, `bhadra` wins.
    pub exclude_bhadra: bool,
    /// Tithi 10 / 25 at sunrise.
    pub exclude_ekadashi: bool,
    pub require_paksha: Option<Paksha>,
    pub exclude_adhika_masa: bool,
    pub exclude_eclipse: bool,
    pub exclude_ganda_mula: bool,
    /// Only a Panchaka carrying a dosha vetoes; a Wednesday or Thursday spell ("Samanya") has none.
    pub exclude_panchaka: bool,
    /// Score the classical Vara x Tithi yogas at +10 / −15. Defaults to `true`.
    pub vara_tithi_yogas: bool,
}

impl MuhurtaRule {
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
            vara_tithi_yogas: true,
        }
    }
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct MuhurtaScore {
    pub date: JsDate,
    /// 0..100.
    pub score: i32,
    /// Clears every hard exclusion and scores ≥ 50.
    pub passes: bool,
    /// English diagnostics: unlocalized, not a stable format, branch on `factors`.
    pub reasons: Vec<String>,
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
pub struct MuhurtaDay {
    pub date: JsDate,
    /// 0..100.
    pub score: i32,
    /// Clears every hard exclusion and scores ≥ 50.
    pub passes: bool,
    /// English diagnostics: unlocalized, not a stable format, branch on `factors`.
    pub reasons: Vec<String>,
    pub factors: Vec<MuhurtaFactor>,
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
pub struct MuhurtaScoreOptions {
    pub timezone: Timezone,
    /// Defaults to `Lahiri`.
    pub ayanamsa: AyanamsaType,
    pub language: Language,
    /// Defaults to `Purnimanta`.
    pub masa_system: MasaSystem,
    /// Also list the days that do not pass. The score of one day does not look at it.
    pub include_failures: bool,
}

impl MuhurtaScoreOptions {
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
    pub enum VaraTithiYogaType {
        Siddha = "siddha",
        Amrita = "amrita",
        Dagdha = "dagdha",
        Visha = "visha",
        Hutasana = "hutasana",
        Krakacha = "krakacha",
        Samvartaka = "samvartaka",
    }
}

string_enum! {
    pub enum VaraTithiYogaPolarity {
        Auspicious = "auspicious",
        Inauspicious = "inauspicious",
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct VaraTithiYoga {
    pub r#type: VaraTithiYogaType,
    pub polarity: VaraTithiYogaPolarity,
}

json_object!(VaraTithiYoga {
    "type": r#type,
    "polarity": polarity,
});

/// Start from [`BuildMuhurtaTableOptions::new`].
#[derive(Clone, Debug, PartialEq)]
pub struct BuildMuhurtaTableOptions {
    pub rule: MuhurtaRule,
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
    pub language: Language,
    /// A name for the place, copied into the file.
    pub reference_location: String,
    /// Copied into the file. The library does not read the clock, so it stays empty unless it is set.
    pub generated_at: String,
    /// `None` is the text that explains the table.
    pub note: Option<String>,
}

impl BuildMuhurtaTableOptions {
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
