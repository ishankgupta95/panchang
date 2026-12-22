use super::Timezone;

string_enum! {
    pub enum AyanamsaType {
        Lahiri = "lahiri",
        Raman = "raman",
        Krishnamurti = "krishnamurti",
        TrueChitra = "true-chitra",
        Thirukanitham = "thirukanitham",
    }
}

string_enum! {
    pub enum Language {
        En = "en",
        Hi = "hi",
    }
}

string_enum! {
    pub enum MasaSystem {
        Purnimanta = "purnimanta",
        Amanta = "amanta",
    }
}

string_enum! {
    /// Default `WholeSign`; beyond the polar circles (|φ| > about 66.56°) `PlacidusKp` can fail with
    /// `CIRCUMPOLAR` or `PLACIDUS_DIVERGED`.
    pub enum HouseSystem {
        WholeSign = "whole-sign",
        Equal = "equal",
        PlacidusKp = "placidus-kp",
    }
}

string_enum! {
    /// Rahu and Ketu: the mean node (Meeus polynomial) or the true one.
    pub enum NodeType {
        Mean = "mean",
        True = "true",
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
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
        All = "all",
        TamilNadu = "tamil-nadu",
        Kerala = "kerala",
        Karnataka = "karnataka",
        AndhraPradesh = "andhra-pradesh",
        Telangana = "telangana",
        WestBengal = "west-bengal",
        Odisha = "odisha",
        Assam = "assam",
        Bihar = "bihar",
        Jharkhand = "jharkhand",
        Gujarat = "gujarat",
        Maharashtra = "maharashtra",
        Goa = "goa",
        Rajasthan = "rajasthan",
        Punjab = "punjab",
        Haryana = "haryana",
        HimachalPradesh = "himachal-pradesh",
        Uttarakhand = "uttarakhand",
        UttarPradesh = "uttar-pradesh",
        MadhyaPradesh = "madhya-pradesh",
        Nepal = "nepal",
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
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
        Festivals = "festivals",
        Eclipse = "eclipse",
        MoonTimes = "moonTimes",
        LunarWindows = "lunarWindows",
    }
}

/// [`InstantPanchangOptions`] and what a whole day needs besides. Start from [`PanchangOptions::new`]:
/// a day has no default time zone.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct PanchangOptions {
    pub ayanamsa: AyanamsaType,
    pub language: Language,
    pub compute_end_times: bool,
    pub masa_system: MasaSystem,
    pub janma_rashi: Option<i32>,
    pub janma_nakshatra: Option<i32>,
    pub region: FestivalRegion,
    pub timezone: Timezone,
    /// `None` is all of them. A narrowed call's values equal the full call's to the millisecond, except
    /// that `festivals` lacks the grahan entry unless `Eclipse` is requested too.
    pub sections: Option<Vec<PanchangSection>>,
}

impl PanchangOptions {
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
