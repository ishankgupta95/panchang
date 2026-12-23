use super::Timezone;

string_enum! {
    /// Selects the sidereal zero point. The ayanamsa is a precession offset in degrees subtracted
    /// from a tropical longitude to give the sidereal one.
    pub enum AyanamsaType {
        /// 23.863801 degrees at J2000 plus IAU general precession; the default.
        Lahiri = "lahiri",
        /// `AyanamsaType::Lahiri` minus 1.453010 degrees.
        Raman = "raman",
        /// The KP ayanamsa, `AyanamsaType::Lahiri` minus 0.103561 degrees.
        Krishnamurti = "krishnamurti",
        /// True Chitrapaksha, which keeps the star Spica at 180 degrees: `AyanamsaType::Lahiri`
        /// minus 0.022444 degrees in 2000.
        TrueChitra = "true-chitra",
        /// `AyanamsaType::Lahiri` plus 0.018456 degrees, an offset for which no outside source is
        /// known.
        Thirukanitham = "thirukanitham",
    }
}

string_enum! {
    /// The language of the texts in a result.
    pub enum Language {
        /// English, the default.
        En = "en",
        /// Hindi.
        Hi = "hi",
    }
}

string_enum! {
    /// Selects the lunar month convention that fills the index and name of a `ChandraMasaInfo`;
    /// both the amanta and the purnimanta index are always computed and carried alongside.
    pub enum MasaSystem {
        /// Ends the masa at the full moon: in Krishna paksha the month is one ahead of the amanta
        /// one, except in an adhika masa.
        Purnimanta = "purnimanta",
        /// Ends the masa at the new moon: the month index is the sidereal rashi of the Sun at the
        /// preceding new moon plus one, so a new moon with the Sun in Meena opens Chaitra.
        Amanta = "amanta",
    }
}

string_enum! {
    /// Default `WholeSign`; beyond the polar circles (|φ| > about 66.56°) `PlacidusKp` can fail with
    /// `CIRCUMPOLAR` or `PLACIDUS_DIVERGED`.
    pub enum HouseSystem {
        /// Starts every house at a rashi boundary: cusp 1 is the start of the ascendant's rashi and
        /// each next cusp is 30 degrees on. It is the default.
        WholeSign = "whole-sign",
        /// Starts house 1 at the ascendant itself and each next cusp 30 degrees on.
        Equal = "equal",
        /// Computes Placidus cusps, the system KP uses.
        PlacidusKp = "placidus-kp",
    }
}

string_enum! {
    /// Rahu and Ketu: the mean node (Meeus polynomial) or the true one.
    pub enum NodeType {
        /// The mean lunar node. The default.
        Mean = "mean",
        /// The mean node with its largest periodic term, -1.4979 sin(2D - 2F) degrees.
        True = "true",
    }
}

/// What the chart functions can be told besides the birth and the place.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct BirthChartOptions {
    /// `None` is Lahiri; Krishnamurti for a prashna chart and for the KP cusps.
    pub ayanamsa: Option<AyanamsaType>,
    /// Defaults to `En`.
    pub language: Language,
    /// `None` is whole-sign; Placidus for a prashna chart.
    pub house_system: Option<HouseSystem>,
    /// Defaults to `Mean`.
    pub node_type: NodeType,
}

impl Default for BirthChartOptions {
    fn default() -> BirthChartOptions {
        BirthChartOptions {
            ayanamsa: None,
            language: Language::En,
            house_system: None,
            node_type: NodeType::Mean,
        }
    }
}

string_enum! {
    /// Default `All`; a narrower value keeps that region's festivals plus pan-Indian ones, and
    /// `sankranti` always. The TypeScript's deprecated names are not here.
    pub enum FestivalRegion {
        /// No filter: every festival is reported.
        All = "all",
        /// The festivals of Tamil Nadu.
        TamilNadu = "tamil-nadu",
        /// The festivals of Kerala.
        Kerala = "kerala",
        /// The festivals of Karnataka.
        Karnataka = "karnataka",
        /// The festivals of Andhra Pradesh.
        AndhraPradesh = "andhra-pradesh",
        /// The festivals of Telangana.
        Telangana = "telangana",
        /// The festivals of West Bengal.
        WestBengal = "west-bengal",
        /// The festivals of Odisha.
        Odisha = "odisha",
        /// The festivals of Assam.
        Assam = "assam",
        /// The festivals of Bihar.
        Bihar = "bihar",
        /// The festivals of Jharkhand.
        Jharkhand = "jharkhand",
        /// The festivals of Gujarat.
        Gujarat = "gujarat",
        /// The festivals of Maharashtra.
        Maharashtra = "maharashtra",
        /// The festivals of Goa.
        Goa = "goa",
        /// The festivals of Rajasthan.
        Rajasthan = "rajasthan",
        /// The festivals of Punjab.
        Punjab = "punjab",
        /// The festivals of Haryana.
        Haryana = "haryana",
        /// The festivals of Himachal Pradesh.
        HimachalPradesh = "himachal-pradesh",
        /// The festivals of Uttarakhand.
        Uttarakhand = "uttarakhand",
        /// The festivals of Uttar Pradesh.
        UttarPradesh = "uttar-pradesh",
        /// The festivals of Madhya Pradesh.
        MadhyaPradesh = "madhya-pradesh",
        /// The festivals of Nepal.
        Nepal = "nepal",
    }
}

/// The options of `Session::instant_panchang`. All have defaults.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct InstantPanchangOptions {
    /// Defaults to `Lahiri`.
    pub ayanamsa: AyanamsaType,
    /// Defaults to `En`.
    pub language: Language,
    /// Default `true`. `false` leaves every anga `end_time` null and each daily anga list at its
    /// sunrise entry; the daily `special_yogas` still cover every tithi and nakshatra of the day.
    pub compute_end_times: bool,
    /// Default `Purnimanta` (North Indian).
    pub masa_system: MasaSystem,
    /// Janma Moon rashi, 0 = Mesha … 11 = Meena. `None` skips `chandra_balam`.
    pub janma_rashi: Option<i32>,
    /// Janma nakshatra, 0 = Ashwini … 26 = Revati. `None` skips `tarabala`.
    pub janma_nakshatra: Option<i32>,
    /// Defaults to `All`.
    pub region: FestivalRegion,
}

impl Default for InstantPanchangOptions {
    fn default() -> InstantPanchangOptions {
        InstantPanchangOptions {
            ayanamsa: AyanamsaType::Lahiri,
            language: Language::En,
            compute_end_times: true,
            masa_system: MasaSystem::Purnimanta,
            janma_rashi: None,
            janma_nakshatra: None,
            region: FestivalRegion::All,
        }
    }
}

string_enum! {
    /// An optional block of the daily result. A skipped section leaves its own fields at their empty
    /// value (null or an empty list), with these couplings: `Festivals` also fills `moon.rise` and
    /// `inauspicious.bhadra`, which it needs, and `Eclipse` adds its grahan entry to `festivals` even
    /// when `Festivals` is off (so `Festivals` alone lists no grahan).
    pub enum PanchangSection {
        /// Fills festivals; off, the list holds only the eclipse entry the eclipse section may add.
        Festivals = "festivals",
        /// Fills eclipse and its festival entry; off, eclipse is `None`.
        Eclipse = "eclipse",
        /// Fills `moon.set`, `None` when off. `moon.rise` is also found for festivals, so it is
        /// `None` only when both sections are off.
        MoonTimes = "moonTimes",
        /// Fills varjyam and `panchaka_rahita`, empty when off, and Bhadra, which festivals also
        /// need; Bhadra is `None` when both sections are off.
        LunarWindows = "lunarWindows",
    }
}

/// [`InstantPanchangOptions`] and what a whole day needs besides. Start from [`PanchangOptions::new`]:
/// a day has no default time zone.
#[derive(Clone, Debug, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct PanchangOptions {
    /// Defaults to `AyanamsaType::Lahiri`.
    pub ayanamsa: AyanamsaType,
    /// The language of the names. Defaults to English.
    pub language: Language,
    /// Find when each anga starts and ends. Default true.
    pub compute_end_times: bool,
    /// Which lunar month the main index and name go by. Defaults to `MasaSystem::Purnimanta`.
    pub masa_system: MasaSystem,
    /// The rashi of the birth Moon, 0 to 11. With it the result has `chandra_balam`.
    pub janma_rashi: Option<i32>,
    /// The nakshatra of the birth Moon, 0 to 26. With it the result has tarabala.
    pub janma_nakshatra: Option<i32>,
    /// The region whose festivals are listed. Defaults to all.
    pub region: FestivalRegion,
    /// Fixes the local calendar day the date falls in, and the offset of every local time in the
    /// result. It has no default.
    pub timezone: Timezone,
    /// `None` is all of them. A narrowed call's values equal the full call's to the millisecond, except
    /// that `festivals` lacks the grahan entry unless `Eclipse` is requested too.
    pub sections: Option<Vec<PanchangSection>>,
}

impl PanchangOptions {
    /// With the defaults for everything else.
    pub fn new(timezone: impl Into<Timezone>) -> PanchangOptions {
        let InstantPanchangOptions {
            ayanamsa,
            language,
            compute_end_times,
            masa_system,
            janma_rashi,
            janma_nakshatra,
            region,
        } = InstantPanchangOptions::default();
        PanchangOptions {
            ayanamsa,
            language,
            compute_end_times,
            masa_system,
            janma_rashi,
            janma_nakshatra,
            region,
            timezone: timezone.into(),
            sections: None,
        }
    }
}
