use std::collections::BTreeMap;

use super::{HouseSystem, JsDate, NakshatraIndexInfo, NakshatraInfo, RashiInfo, Text};
use crate::json_writer::json_object;

string_enum! {
    pub enum GrahaName {
        Sun = "Sun",
        Moon = "Moon",
        Mars = "Mars",
        Mercury = "Mercury",
        Jupiter = "Jupiter",
        Venus = "Venus",
        Saturn = "Saturn",
        Rahu = "Rahu",
        Ketu = "Ketu",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct GrahaPosition {
    pub planet: GrahaName,
    pub sidereal_longitude: f64,
    pub rashi: RashiInfo,
    pub degree_in_rashi: f64,
    pub nakshatra: NakshatraInfo,
    pub is_retrograde: bool,
}

json_object!(GrahaPosition {
    "planet": planet,
    "siderealLongitude": sidereal_longitude,
    "rashi": rashi,
    "degreeInRashi": degree_in_rashi,
    "nakshatra": nakshatra,
    "isRetrograde": is_retrograde,
});

#[derive(Clone, Debug, PartialEq)]
pub struct PlanetaryPositions {
    pub sun: GrahaPosition,
    pub moon: GrahaPosition,
    pub mars: GrahaPosition,
    pub mercury: GrahaPosition,
    pub jupiter: GrahaPosition,
    pub venus: GrahaPosition,
    pub saturn: GrahaPosition,
    pub rahu: GrahaPosition,
    pub ketu: GrahaPosition,
}

json_object!(PlanetaryPositions {
    "sun": sun,
    "moon": moon,
    "mars": mars,
    "mercury": mercury,
    "jupiter": jupiter,
    "venus": venus,
    "saturn": saturn,
    "rahu": rahu,
    "ketu": ketu,
});

string_enum! {
    pub enum DashaLord {
        Ketu = "Ketu",
        Venus = "Venus",
        Sun = "Sun",
        Moon = "Moon",
        Mars = "Mars",
        Rahu = "Rahu",
        Jupiter = "Jupiter",
        Saturn = "Saturn",
        Mercury = "Mercury",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct AntarDasha {
    pub lord: DashaLord,
    pub start_date: JsDate,
    pub end_date: JsDate,
}

json_object!(AntarDasha {
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
});

#[derive(Clone, Debug, PartialEq)]
pub struct PratyantarDasha {
    pub lord: DashaLord,
    pub start_date: JsDate,
    pub end_date: JsDate,
}

json_object!(PratyantarDasha {
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
});

#[derive(Clone, Debug, PartialEq)]
pub struct MahaDasha {
    pub lord: DashaLord,
    pub start_date: JsDate,
    pub end_date: JsDate,
    pub years: f64,
    pub antar_dashas: Vec<AntarDasha>,
}

json_object!(MahaDasha {
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
    "years": years,
    "antarDashas": antar_dashas,
});

#[derive(Clone, Debug, PartialEq)]
pub struct VimshottariDashaResult {
    pub current_maha_dasha_lord: DashaLord,
    pub current_index: i32,
    /// 120 years from birth; the first entry may start mid-cycle.
    pub maha_dashas: Vec<MahaDasha>,
}

json_object!(VimshottariDashaResult {
    "currentMahaDashaLord": current_maha_dasha_lord,
    "currentIndex": current_index,
    "mahaDashas": maha_dashas,
});

string_enum! {
    pub enum ChandraBalamQuality {
        Strong = "strong",
        Weak = "weak",
    }
}

/// BPHS Ch. 3: Shubha in houses 1, 3, 6, 7, 10, 11 from the janma rashi.
#[derive(Clone, Debug, PartialEq)]
pub struct ChandraBalamInfo {
    pub house: i32,
    pub quality: ChandraBalamQuality,
    pub english_name: Text,
    pub name: Text,
}

json_object!(ChandraBalamInfo {
    "house": house,
    "quality": quality,
    "englishName": english_name,
    "name": name,
});

#[derive(Clone, Debug, PartialEq)]
pub struct LagnaInfo {
    pub sidereal_longitude: f64,
    pub rashi: RashiInfo,
    pub degree_in_rashi: f64,
    pub nakshatra: NakshatraIndexInfo,
    pub pada: i32,
}

json_object!(LagnaInfo {
    "siderealLongitude": sidereal_longitude,
    "rashi": rashi,
    "degreeInRashi": degree_in_rashi,
    "nakshatra": nakshatra,
    "pada": pada,
});

/// [`LagnaInfo`] and the twelve cusps.
#[derive(Clone, Debug, PartialEq)]
pub struct SripatiLagnaInfo {
    pub sidereal_longitude: f64,
    pub rashi: RashiInfo,
    pub degree_in_rashi: f64,
    pub nakshatra: NakshatraIndexInfo,
    pub pada: i32,
    /// `cusps[i]` is the bhava madhya of bhava `i+1`.
    pub cusps: Vec<f64>,
}

json_object!(SripatiLagnaInfo {
    "siderealLongitude": sidereal_longitude,
    "rashi": rashi,
    "degreeInRashi": degree_in_rashi,
    "nakshatra": nakshatra,
    "pada": pada,
    "cusps": cusps,
});

#[derive(Clone, Debug, PartialEq)]
pub struct HouseInfo {
    pub house: i32,
    pub cusp_longitude: f64,
    pub rashi: RashiInfo,
    pub degree_in_rashi: f64,
}

json_object!(HouseInfo {
    "house": house,
    "cuspLongitude": cusp_longitude,
    "rashi": rashi,
    "degreeInRashi": degree_in_rashi,
});

#[derive(Clone, Debug, PartialEq)]
pub struct BhavaChart {
    pub system: HouseSystem,
    pub houses: Vec<HouseInfo>,
    /// Equals `houses[0].cusp_longitude` under `Equal` only.
    pub ascendant_longitude: f64,
    /// The true MC, the same under all three systems; the 10th cusp only under `PlacidusKp`.
    pub mc_longitude: f64,
}

json_object!(BhavaChart {
    "system": system,
    "houses": houses,
    "ascendantLongitude": ascendant_longitude,
    "mcLongitude": mc_longitude,
});

/// In a divisional chart the longitude/degree fields are the transformed ones.
#[derive(Clone, Debug, PartialEq)]
pub struct PlanetPlacement {
    pub planet: GrahaName,
    pub longitude: f64,
    pub rashi: RashiInfo,
    pub degree_in_rashi: f64,
    pub house: i32,
    pub is_retrograde: bool,
}

json_object!(PlanetPlacement {
    "planet": planet,
    "longitude": longitude,
    "rashi": rashi,
    "degreeInRashi": degree_in_rashi,
    "house": house,
    "isRetrograde": is_retrograde,
});

#[derive(Clone, Debug, PartialEq)]
pub struct BirthChart {
    /// Always `D1`.
    pub divisional: Text,
    pub lagna: LagnaInfo,
    pub bhava: BhavaChart,
    pub planets: Vec<PlanetPlacement>,
    /// The same placements as `planets`.
    pub by_planet: BTreeMap<GrahaName, PlanetPlacement>,
}

json_object!(BirthChart {
    "divisional": divisional,
    "lagna": lagna,
    "bhava": bhava,
    "planets": planets,
    "byPlanet": by_planet,
});

string_enum! {
    pub enum Divisional {
        D2 = "D2",
        D3 = "D3",
        D7 = "D7",
        D9 = "D9",
        D10 = "D10",
        D12 = "D12",
        D30 = "D30",
    }
}

/// Always whole-sign anchored to the divisional lagna: vargas are not cuspal.
#[derive(Clone, Debug, PartialEq)]
pub struct DivisionalChart {
    pub divisional: Divisional,
    pub lagna_rashi: RashiInfo,
    pub planets: Vec<PlanetPlacement>,
}

json_object!(DivisionalChart {
    "divisional": divisional,
    "lagnaRashi": lagna_rashi,
    "planets": planets,
});

string_enum! {
    /// How many of Lagna, Moon and Venus flag Mars: `Anshik` = 1 or 2, `Purna` = 3.
    pub enum MangalDoshaSeverity {
        None = "none",
        Anshik = "anshik",
        Purna = "purna",
    }
}

/// Mars counted from one of the three references.
#[derive(Clone, Debug, PartialEq)]
pub struct MangalReference {
    pub afflicted: bool,
    pub house: i32,
}

json_object!(MangalReference {
    "afflicted": afflicted,
    "house": house,
});

/// Mars in houses 1, 2, 4, 7, 8 or 12 from lagna, Moon or Venus, unless a cancellation applies.
#[derive(Clone, Debug, PartialEq)]
pub struct MangalDoshaInfo {
    pub afflicted: bool,
    /// Independent of cancellations, so `Anshik` can pair with `afflicted: false`.
    pub severity: MangalDoshaSeverity,
    pub from_lagna: MangalReference,
    pub from_moon: MangalReference,
    pub from_venus: MangalReference,
    pub cancellations: Vec<Text>,
}

json_object!(MangalDoshaInfo {
    "afflicted": afflicted,
    "severity": severity,
    "fromLagna": from_lagna,
    "fromMoon": from_moon,
    "fromVenus": from_venus,
    "cancellations": cancellations,
});

#[derive(Clone, Debug, PartialEq)]
pub struct MangalCompatibility {
    pub boy: MangalDoshaInfo,
    pub girl: MangalDoshaInfo,
    /// True only when exactly one native is Manglik.
    pub afflicted: bool,
    pub cancellations: Vec<Text>,
    pub description: Text,
}

json_object!(MangalCompatibility {
    "boy": boy,
    "girl": girl,
    "afflicted": afflicted,
    "cancellations": cancellations,
    "description": description,
});

/// Transit Saturn through the 12th (phase 1), 1st (2) and 2nd (3) rashis from the natal Moon.
#[derive(Clone, Debug, PartialEq)]
pub struct SadeSatiInfo {
    pub active: bool,
    pub phase: Option<i32>,
    pub current_arc_start: Option<JsDate>,
    pub current_arc_end: Option<JsDate>,
    /// Only set when not currently active: Saturn's next entry into any of the three arc rashis, a
    /// retrograde return into the 2nd from the Moon included.
    pub next_arc_start: Option<JsDate>,
}

json_object!(SadeSatiInfo {
    "active": active,
    "phase": phase,
    "currentArcStart": current_arc_start,
    "currentArcEnd": current_arc_end,
    "nextArcStart": next_arc_start,
});

string_enum! {
    pub enum TarabalaQuality {
        Auspicious = "auspicious",
        Inauspicious = "inauspicious",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct TarabalaInfo {
    /// 0..8 from the janma nakshatra, the 9-tara cycle repeating over the 27.
    pub tara_index: i32,
    pub english_name: Text,
    pub name: Text,
    /// 'inauspicious' for Vipat (2) / Pratyari (4) / Vadha (6); 'auspicious' otherwise
    pub quality: TarabalaQuality,
}

json_object!(TarabalaInfo {
    "taraIndex": tara_index,
    "englishName": english_name,
    "name": name,
    "quality": quality,
});

string_enum! {
    /// Planetary dignity, strongest to weakest.
    pub enum Dignity {
        Exalted = "exalted",
        Moolatrikona = "moolatrikona",
        Own = "own",
        Friend = "friend",
        Neutral = "neutral",
        Enemy = "enemy",
        Debilitated = "debilitated",
    }
}

string_enum! {
    /// Which houses Rahu and Ketu aspect.
    pub enum NodeAspects {
        /// As in BPHS.
        SevenOnly = "7-only",
        /// BV Raman / KP.
        FiveAndNine = "5-and-9",
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct AspectsOptions {
    /// Default `SevenOnly`.
    pub node_aspects: NodeAspects,
}

impl Default for AspectsOptions {
    fn default() -> AspectsOptions {
        AspectsOptions {
            node_aspects: NodeAspects::SevenOnly,
        }
    }
}

/// Aspected houses counted from the graha's own house, not from the lagna (BPHS Ch. 26).
pub type AspectMap = BTreeMap<GrahaName, Vec<i32>>;

/// BPHS Ch. 27, in Virupas (1 Rupa = 60 Virupas).
#[derive(Clone, Debug, PartialEq)]
pub struct PlanetShadbala {
    pub sthana: f64,
    pub dig: f64,
    pub kala: f64,
    pub chesta: f64,
    pub naisargika: f64,
    pub drik: f64,
    pub total: f64,
}

json_object!(PlanetShadbala {
    "sthana": sthana,
    "dig": dig,
    "kala": kala,
    "chesta": chesta,
    "naisargika": naisargika,
    "drik": drik,
    "total": total,
});

/// Sun to Saturn: the nodes have no Shadbala.
pub type ShadbalaResult = BTreeMap<GrahaName, PlanetShadbala>;

string_enum! {
    pub enum KaalSarpSubtype {
        Anant = "anant",
        Kulik = "kulik",
        Vasuki = "vasuki",
        Shankhpal = "shankhpal",
        Padma = "padma",
        Mahapadma = "mahapadma",
        Takshak = "takshak",
        Karkotak = "karkotak",
        Shankhachud = "shankhachud",
        Ghatak = "ghatak",
        Vishdhar = "vishdhar",
        Sheshnag = "sheshnag",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct KaalSarpDoshaInfo {
    /// True only when all 7 visible planets are between Rahu and Ketu.
    pub afflicted: bool,
    pub subtype: Option<KaalSarpSubtype>,
    /// Paritha: exactly one planet outside the axis.
    pub partial: bool,
    pub rahu_house: i32,
    pub ketu_house: i32,
}

json_object!(KaalSarpDoshaInfo {
    "afflicted": afflicted,
    "subtype": subtype,
    "partial": partial,
    "rahuHouse": rahu_house,
    "ketuHouse": ketu_house,
});

/// Triggers: Sun conjunct Rahu or Saturn, Rahu in the 9th, or the 9th lord conjunct Rahu.
#[derive(Clone, Debug, PartialEq)]
pub struct PitruDoshaInfo {
    pub afflicted: bool,
    pub reasons: Vec<Text>,
}

json_object!(PitruDoshaInfo {
    "afflicted": afflicted,
    "reasons": reasons,
});

/// 12 cells (0 = Mesha … 11 = Meena), 0..8 bindus each from the 8 contributors.
pub type BhinnashtakaGrid = [i32; 12];

/// The grids after Trikona and Ekadhipatya Sodhana.
#[derive(Clone, Debug, PartialEq)]
pub struct AshtakavargaReduced {
    pub sarvashtaka: BhinnashtakaGrid,
    pub bhinnashtaka: BTreeMap<GrahaName, BhinnashtakaGrid>,
}

json_object!(AshtakavargaReduced {
    "sarvashtaka": sarvashtaka,
    "bhinnashtaka": bhinnashtaka,
});

#[derive(Clone, Debug, PartialEq)]
pub struct AshtakavargaResult {
    /// Cell-wise sum of the 7 Bhinnashtakas, 0..56.
    pub sarvashtaka: BhinnashtakaGrid,
    /// 12 cells (0 = Mesha … 11 = Meena) for each of Sun to Saturn, 0..8 bindus each from the 8
    /// contributors.
    pub bhinnashtaka: BTreeMap<GrahaName, BhinnashtakaGrid>,
    /// Trikona + Ekadhipatya Sodhana (BPHS Ch. 67); only with `{ reductions: true }`, and else no
    /// key in JSON.
    pub reduced: Option<AshtakavargaReduced>,
}

json_object!(AshtakavargaResult {
    "sarvashtaka": sarvashtaka,
    "bhinnashtaka": bhinnashtaka,
    "reduced"? reduced,
});

string_enum! {
    pub enum YogaType {
        Mahapurusha = "mahapurusha",
        Lunar = "lunar",
        Solar = "solar",
        Raja = "raja",
        Dhana = "dhana",
        Special = "special",
        Cancellation = "cancellation",
        Negative = "negative",
    }
}

string_enum! {
    /// Transliterated proper nouns, intentionally not locale-resolved.
    pub enum YogaName {
        Ruchaka = "Ruchaka",
        Bhadra = "Bhadra",
        Hamsa = "Hamsa",
        Malavya = "Malavya",
        Sasha = "Sasha",
        Gajakesari = "Gajakesari",
        Sunapha = "Sunapha",
        Anapha = "Anapha",
        Durudhura = "Durudhura",
        Kemadruma = "Kemadruma",
        BudhaAditya = "Budha-Aditya",
        Veshi = "Veshi",
        Vasi = "Vasi",
        Ubhayachari = "Ubhayachari",
        RajaYoga = "Raja Yoga",
        DharmaKarmadhipati = "Dharma-Karmadhipati",
        VipareetaRajaYoga = "Vipareeta Raja Yoga",
        LakshmiYoga = "Lakshmi Yoga",
        DhanaYoga2To11 = "Dhana Yoga (2-11)",
        DhanaYoga5To9 = "Dhana Yoga (5-9)",
        VasumatiYoga = "Vasumati Yoga",
        Vargottama = "Vargottama",
        Yogakaraka = "Yogakaraka",
        NeechaBhanga = "Neecha Bhanga",
        DaridraYoga = "Daridra Yoga",
    }
}

/// What cancels a yoga.
#[derive(Clone, Debug, PartialEq)]
pub struct YogaBhanga {
    pub applies: bool,
    pub reasons: Vec<Text>,
}

json_object!(YogaBhanga {
    "applies": applies,
    "reasons": reasons,
});

#[derive(Clone, Debug, PartialEq)]
pub struct Yoga {
    pub name: YogaName,
    pub r#type: YogaType,
    pub reasons: Vec<Text>,
    /// Only on the Mahapurusha yogas and Gajakesari; a matched yoga can still have `applies: true`.
    /// No key in JSON on the others.
    pub bhanga: Option<YogaBhanga>,
}

json_object!(Yoga {
    "name": name,
    "type": r#type,
    "reasons": reasons,
    "bhanga"? bhanga,
});

string_enum! {
    /// The 7 Chara Karakas, Parashara variant, ranked from the highest degree-in-rashi down.
    pub enum KarakaName {
        Atmakaraka = "Atmakaraka",
        Amatyakaraka = "Amatyakaraka",
        Bhratrukaraka = "Bhratrukaraka",
        Matrukaraka = "Matrukaraka",
        Putrakaraka = "Putrakaraka",
        Gnatikaraka = "Gnatikaraka",
        Darakaraka = "Darakaraka",
    }
}

pub type JaiminiKarakas = BTreeMap<KarakaName, GrahaName>;

string_enum! {
    /// Jaimini variant: Pitrukaraka inserted at rank 5, between Matrukaraka and Putrakaraka.
    pub enum Karaka8Name {
        Atmakaraka = "Atmakaraka",
        Amatyakaraka = "Amatyakaraka",
        Bhratrukaraka = "Bhratrukaraka",
        Matrukaraka = "Matrukaraka",
        Pitrukaraka = "Pitrukaraka",
        Putrakaraka = "Putrakaraka",
        Gnatikaraka = "Gnatikaraka",
        Darakaraka = "Darakaraka",
    }
}

/// Adds Rahu, whose effective degree is `30 − degree_in_rashi` because it is permanently retrograde.
pub type Jaimini8Karakas = BTreeMap<Karaka8Name, GrahaName>;

/// BPHS Ch. 27 house strength in Virupas; `drik` is clamped to ≥ 0.
#[derive(Clone, Debug, PartialEq)]
pub struct BhavaBalaPerHouse {
    pub bhavadhipati: f64,
    pub dik: f64,
    pub drik: f64,
    pub sthana: f64,
    pub total: f64,
}

json_object!(BhavaBalaPerHouse {
    "bhavadhipati": bhavadhipati,
    "dik": dik,
    "drik": drik,
    "sthana": sthana,
    "total": total,
});

#[derive(Clone, Debug, PartialEq)]
pub struct BhavaBalaResult {
    pub houses: Vec<BhavaBalaPerHouse>,
}

json_object!(BhavaBalaResult {
    "houses": houses,
});

/// Upadesa Sutras Ch. 1: count from the bhava as many houses as the bhava is from its lord.
#[derive(Clone, Debug, PartialEq)]
pub struct Arudha {
    pub bhava: i32,
    pub arudha_rashi: i32,
    pub arudha_rashi_name: Text,
    /// Never Rahu or Ketu.
    pub arudha_lord: GrahaName,
}

json_object!(Arudha {
    "bhava": bhava,
    "arudhaRashi": arudha_rashi,
    "arudhaRashiName": arudha_rashi_name,
    "arudhaLord": arudha_lord,
});

string_enum! {
    /// Rates from sunrise: `Hora` 30°/h, `Ghati` 75°/h, `Bhava` 15°/h.
    pub enum SpecialLagnaKind {
        Hora = "hora",
        Ghati = "ghati",
        Bhava = "bhava",
        Sripati = "sripati",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct UpagrahaPosition {
    pub longitude: f64,
    pub rashi: i32,
    pub rashi_name: Text,
    /// Whole-sign house 1..12 from the natal lagna.
    pub house: i32,
}

json_object!(UpagrahaPosition {
    "longitude": longitude,
    "rashi": rashi,
    "rashiName": rashi_name,
    "house": house,
});

#[derive(Clone, Debug, PartialEq)]
pub struct Upagrahas {
    /// Start of Saturn's eighth of the day or of the night (BPHS Ch. 5).
    pub gulika: UpagrahaPosition,
    /// Midpoint of that same eighth.
    pub mandi: UpagrahaPosition,
    pub dhuma: UpagrahaPosition,
    pub vyatipata: UpagrahaPosition,
    pub parivesha: UpagrahaPosition,
    pub indrachapa: UpagrahaPosition,
    pub upaketu: UpagrahaPosition,
}

json_object!(Upagrahas {
    "gulika": gulika,
    "mandi": mandi,
    "dhuma": dhuma,
    "vyatipata": vyatipata,
    "parivesha": parivesha,
    "indrachapa": indrachapa,
    "upaketu": upaketu,
});

/// Argala from the trines.
#[derive(Clone, Debug, PartialEq)]
pub struct ArgalaTrikona {
    pub sources: Vec<PlanetPlacement>,
    pub virodhakas: Vec<PlanetPlacement>,
}

json_object!(ArgalaTrikona {
    "sources": sources,
    "virodhakas": virodhakas,
});

#[derive(Clone, Debug, PartialEq)]
pub struct ArgalaPerBhava {
    pub bhava: i32,
    pub argala: Vec<PlanetPlacement>,
    pub virodhargala: Vec<PlanetPlacement>,
    /// The 5/9 trine variant, only under `{ include_trikonargala: true }`, and else no key in JSON;
    /// Ketu's role is reversed.
    pub trikona: Option<ArgalaTrikona>,
}

json_object!(ArgalaPerBhava {
    "bhava": bhava,
    "argala": argala,
    "virodhargala": virodhargala,
    "trikona"? trikona,
});

string_enum! {
    /// The 8 Yoginis, in classical order.
    pub enum YoginiName {
        Mangala = "Mangala",
        Pingala = "Pingala",
        Dhanya = "Dhanya",
        Bhramari = "Bhramari",
        Bhadrika = "Bhadrika",
        Ulka = "Ulka",
        Siddha = "Siddha",
        Sankata = "Sankata",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct YoginiAntarDasha {
    pub yogini: YoginiName,
    pub lord: DashaLord,
    pub start_date: JsDate,
    pub end_date: JsDate,
}

json_object!(YoginiAntarDasha {
    "yogini": yogini,
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
});

#[derive(Clone, Debug, PartialEq)]
pub struct YoginiMahaDasha {
    pub yogini: YoginiName,
    pub lord: DashaLord,
    pub start_date: JsDate,
    pub end_date: JsDate,
    pub years: f64,
    pub antar_dashas: Vec<YoginiAntarDasha>,
}

json_object!(YoginiMahaDasha {
    "yogini": yogini,
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
    "years": years,
    "antarDashas": antar_dashas,
});

#[derive(Clone, Debug, PartialEq)]
pub struct YoginiDashaResult {
    pub current_yogini: YoginiName,
    pub current_index: i32,
    pub maha_dashas: Vec<YoginiMahaDasha>,
}

json_object!(YoginiDashaResult {
    "currentYogini": current_yogini,
    "currentIndex": current_index,
    "mahaDashas": maha_dashas,
});

#[derive(Clone, Debug, PartialEq)]
pub struct CharaMahaDasha {
    /// 0 = Mesha … 11 = Meena
    pub rashi: i32,
    pub lord: DashaLord,
    pub start_date: JsDate,
    pub end_date: JsDate,
    pub years: f64,
}

json_object!(CharaMahaDasha {
    "rashi": rashi,
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
    "years": years,
});

#[derive(Clone, Debug, PartialEq)]
pub struct CharaDashaResult {
    pub current_index: i32,
    pub current_rashi: i32,
    pub maha_dashas: Vec<CharaMahaDasha>,
}

json_object!(CharaDashaResult {
    "currentIndex": current_index,
    "currentRashi": current_rashi,
    "mahaDashas": maha_dashas,
});

string_enum! {
    /// Which way round the zodiac the dashas run.
    pub enum NarayanDirection {
        Forward = "forward",
        Backward = "backward",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct NarayanMahaDasha {
    /// 0 = Mesha … 11 = Meena
    pub rashi: i32,
    pub lord: DashaLord,
    pub start_date: JsDate,
    pub end_date: JsDate,
    pub years: f64,
}

json_object!(NarayanMahaDasha {
    "rashi": rashi,
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
    "years": years,
});

#[derive(Clone, Debug, PartialEq)]
pub struct NarayanDashaResult {
    pub direction: NarayanDirection,
    /// Lagna's rashi: the first dasha begins here.
    pub starting_rashi: i32,
    pub current_index: i32,
    pub current_rashi: i32,
    pub maha_dashas: Vec<NarayanMahaDasha>,
}

json_object!(NarayanDashaResult {
    "direction": direction,
    "startingRashi": starting_rashi,
    "currentIndex": current_index,
    "currentRashi": current_rashi,
    "mahaDashas": maha_dashas,
});

/// A native's Moon at birth, for matching.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct NatalMoon {
    /// Moon's rashi at birth (0 = Mesha … 11 = Meena).
    pub rashi: i32,
    /// Moon's nakshatra at birth (0 = Ashwini … 26 = Revati).
    pub nakshatra: i32,
    /// Lagna rashi, 0..11. Enables the same-lagna-lord and same-7th-lord Bhakoot cancellations when BOTH
    /// natives carry it.
    pub lagna_rashi: Option<i32>,
    /// Moon's Navamsa (D9) rashi, 0..11. Enables the same-Navamsa-lord Bhakoot cancellation when BOTH
    /// natives carry it.
    pub navamsa_rashi: Option<i32>,
    /// Nakshatra pada, 1..4. Checked but not used in scoring.
    pub nakshatra_pada: Option<i32>,
}

/// Every flag defaults off.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct AshtakootOptions {
    /// Restore a doshic Gana score (≤ 1) to 6 when the rashi-lords are the same graha or mutual friends;
    /// the reference almanac applies no Gana cancellation.
    pub gana_cancellation: bool,
}

string_enum! {
    pub enum KootName {
        Varna = "Varna",
        Vashya = "Vashya",
        Tara = "Tara",
        Yoni = "Yoni",
        GrahaMaitri = "Graha Maitri",
        Gana = "Gana",
        Bhakoot = "Bhakoot",
        Nadi = "Nadi",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct KootScore {
    pub name: KootName,
    pub score: f64,
    pub max_score: i32,
    pub description: Text,
}

json_object!(KootScore {
    "name": name,
    "score": score,
    "maxScore": max_score,
    "description": description,
});

#[derive(Clone, Debug, PartialEq)]
pub struct AshtakootResult {
    /// Sum of the 8 koot scores, 0..36.
    pub total_score: f64,
    /// In canonical Brihat-Samhita order.
    pub koots: Vec<KootScore>,
    /// Cancellations that were *applied* (raised a 0 to full marks).
    pub cancellations: Vec<Text>,
}

json_object!(AshtakootResult {
    "totalScore": total_score,
    "koots": koots,
    "cancellations": cancellations,
});

string_enum! {
    pub enum PoruthamName {
        Dina = "Dina",
        Gana = "Gana",
        Mahendra = "Mahendra",
        SthreeDeergha = "SthreeDeergha",
        Yoni = "Yoni",
        Rashi = "Rashi",
        Rashyathipathi = "Rashyathipathi",
        Vasya = "Vasya",
        Rajju = "Rajju",
        Vedha = "Vedha",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct PoruthamScore {
    pub name: PoruthamName,
    pub passes: bool,
    pub description: Text,
    /// Present only when this koot is a strong veto (Yoni / Rajju / Vedha) and failed.
    pub veto: Option<bool>,
}

json_object!(PoruthamScore {
    "name": name,
    "passes": passes,
    "description": description,
    "veto"? veto,
});

#[derive(Clone, Debug, PartialEq)]
pub struct PathuPoruthamResult {
    pub total_passes: i32,
    /// True iff no veto-level koot failed and at least 5 pass.
    pub recommended: bool,
    pub poruthams: Vec<PoruthamScore>,
}

json_object!(PathuPoruthamResult {
    "totalPasses": total_passes,
    "recommended": recommended,
    "poruthams": poruthams,
});

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct AshtakavargaOptions {
    /// Add the Trikona- and Ekadhipatya-Sodhana grids. Default false.
    pub reductions: bool,
}

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct ArgalaOptions {
    /// Add the 5/9 trine variant. Default false.
    pub include_trikonargala: bool,
}

/// The default evaluates the whole catalog, without Vargottama.
#[derive(Clone, Copy, Debug)]
pub struct ComputeYogasOptions<'a> {
    /// Leave empty to evaluate the whole catalog.
    pub types: &'a [YogaType],
    /// D9 chart for the Vargottama rule; without it Vargottama is silently skipped.
    pub navamsa: Option<&'a DivisionalChart>,
    /// Defaults to BPHS-literal `SevenOnly`.
    pub node_aspects: NodeAspects,
}

impl Default for ComputeYogasOptions<'_> {
    fn default() -> Self {
        ComputeYogasOptions {
            types: &[],
            navamsa: None,
            node_aspects: NodeAspects::SevenOnly,
        }
    }
}

string_enum! {
    /// Tajik Sahams, as in Neelakantha's Tajika Neelakanthi (1587).
    pub enum SahamName {
        Punya = "Punya",
        Vidya = "Vidya",
        Yasas = "Yasas",
        Mitra = "Mitra",
        Karma = "Karma",
        Vivaha = "Vivaha",
        Putra = "Putra",
        Roga = "Roga",
        Marana = "Marana",
        Rajya = "Rajya",
        Raja = "Raja",
        Bandhu = "Bandhu",
        Dharma = "Dharma",
        Gnati = "Gnati",
        Apamrityu = "Apamrityu",
        Bhratri = "Bhratri",
        Matri = "Matri",
        Pitri = "Pitri",
        Sama = "Sama",
        Bandhana = "Bandhana",
        Karyasiddhi = "Karyasiddhi",
        Vyapara = "Vyapara",
        Sastra = "Sastra",
        Asha = "Asha",
        Labha = "Labha",
        Susha = "Susha",
        Tapas = "Tapas",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct SahamPosition {
    pub longitude: f64,
    /// 0..11.
    pub rashi: i32,
    pub rashi_name: Text,
    /// 1..12, whole-sign from the varsha lagna.
    pub house: i32,
}

json_object!(SahamPosition {
    "longitude": longitude,
    "rashi": rashi,
    "rashiName": rashi_name,
    "house": house,
});

/// Muntha: anchored at the natal lagna's rashi, advanced one rashi per year of age.
#[derive(Clone, Debug, PartialEq)]
pub struct MunthaInfo {
    /// 0..11.
    pub rashi: i32,
    pub lord: GrahaName,
    /// 1..12, whole-sign from the varsha lagna.
    pub house: i32,
}

json_object!(MunthaInfo {
    "rashi": rashi,
    "lord": lord,
    "house": house,
});

/// Varshaphala (Tajik annual) chart, cast at the solar-return instant.
#[derive(Clone, Debug, PartialEq)]
pub struct VarshaphalaChart {
    pub solar_return_instant: JsDate,
    pub varsha_lagna: LagnaInfo,
    pub muntha: MunthaInfo,
    /// Varsha Pati: strongest of the four classical candidates by Shadbala.
    pub year_lord: GrahaName,
    pub sahams: BTreeMap<SahamName, SahamPosition>,
    pub is_day_birth: bool,
    pub planets: Vec<PlanetPlacement>,
    pub bhava: BhavaChart,
}

json_object!(VarshaphalaChart {
    "solarReturnInstant": solar_return_instant,
    "varshaLagna": varsha_lagna,
    "muntha": muntha,
    "yearLord": year_lord,
    "sahams": sahams,
    "isDayBirth": is_day_birth,
    "planets": planets,
    "bhava": bhava,
});

/// Tithi-Pravesha (annual soli-lunar return) chart, cast at the PVR Narasimha Rao redefinition moment:
/// the Sun-Moon separation back at its natal value, at the match near the solar return that has the
/// sidereal Sun in its natal sign. When two matches qualify the one nearer the solar return is taken;
/// when neither does (the Sun can stay in a sign for less than the ~29.5 days between matches, e.g.
/// Vrischika, Dhanu, Makara), the nearer one is taken and the Sun is in an adjacent sign.
#[derive(Clone, Debug, PartialEq)]
pub struct TithiPraveshaChart {
    pub pravesh_instant: JsDate,
    /// 0..29: Shukla 1..15 → 0..14, Krishna 1..15 → 15..29.
    pub natal_tithi: i32,
    /// Equals `natalTithi` except when the natal separation lies within about 1e-4° (under a second of
    /// time) of a tithi boundary, the tolerance the match is found to.
    pub pravesh_tithi: i32,
    pub varsha_lagna: LagnaInfo,
    pub planets: Vec<PlanetPlacement>,
    pub bhava: BhavaChart,
}

json_object!(TithiPraveshaChart {
    "praveshInstant": pravesh_instant,
    "natalTithi": natal_tithi,
    "praveshTithi": pravesh_tithi,
    "varshaLagna": varsha_lagna,
    "planets": planets,
    "bhava": bhava,
});

/// Sign lord, star (nakshatra) lord and KP sub-lord of one longitude.
#[derive(Clone, Debug, PartialEq)]
pub struct KpSubLordInfo {
    /// Sidereal longitude in degrees, [0, 360).
    pub longitude: f64,
    /// Rashi index 0..11.
    pub rashi: i32,
    /// Nakshatra index 0..26.
    pub nakshatra: i32,
    pub sign_lord: GrahaName,
    pub star_lord: DashaLord,
    pub sub_lord: DashaLord,
}

json_object!(KpSubLordInfo {
    "longitude": longitude,
    "rashi": rashi,
    "nakshatra": nakshatra,
    "signLord": sign_lord,
    "starLord": star_lord,
    "subLord": sub_lord,
});

#[derive(Clone, Debug, PartialEq)]
pub struct KpCuspalSubLords {
    /// 12 cusps in order: index 0 = cusp 1 = ascendant.
    pub cusps: Vec<KpSubLordInfo>,
}

json_object!(KpCuspalSubLords {
    "cusps": cusps,
});

/// Houses each planet signifies: the union of the houses occupied and owned by the planet and by its
/// star-lord.
#[derive(Clone, Debug, PartialEq)]
pub struct KpSignificators {
    pub by_planet: BTreeMap<GrahaName, Vec<i32>>,
    /// By house, 1..12.
    pub by_house: BTreeMap<i32, Vec<GrahaName>>,
}

json_object!(KpSignificators {
    "byPlanet": by_planet,
    "byHouse": by_house,
});
