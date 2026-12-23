use std::collections::BTreeMap;

use super::{HouseSystem, JsDate, NakshatraIndexInfo, NakshatraInfo, RashiInfo, Text};
use crate::json_writer::json_object;

string_enum! {
    /// A graha, in the order that lists of all nine have.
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

/// The sidereal position of one graha at one instant, one of the nine entries of
/// `PlanetaryPositions` that `Session::planetary_positions` returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct GrahaPosition {
    /// The graha.
    pub planet: GrahaName,
    /// The geocentric ecliptic longitude in degrees, 0 inclusive to 360 exclusive, with the
    /// ayanamsa already subtracted.
    pub sidereal_longitude: f64,
    /// The sign holding the longitude: 0 = Mesha to 11 = Meena. Its name is the index as text when
    /// no names were given.
    pub rashi: RashiInfo,
    /// The longitude within the sign, in degrees, 0 inclusive to 30 exclusive.
    pub degree_in_rashi: f64,
    /// The nakshatra and quarter holding the longitude. It has no end time.
    pub nakshatra: NakshatraInfo,
    /// True when the tropical longitude one hour after the instant is behind the longitude one hour
    /// before it. Always false for the Sun and Moon and always true for Rahu and Ketu.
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

/// The `GrahaPosition` of all nine grahas at one instant, as returned by
/// `Session::planetary_positions` and used as the natal basis of every birth chart.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct PlanetaryPositions {
    /// The position of the Sun; `is_retrograde` is always false.
    pub sun: GrahaPosition,
    /// The position of the Moon; `is_retrograde` is always false.
    pub moon: GrahaPosition,
    /// The position of Mars.
    pub mars: GrahaPosition,
    /// The position of Mercury.
    pub mercury: GrahaPosition,
    /// The position of Jupiter.
    pub jupiter: GrahaPosition,
    /// The position of Venus.
    pub venus: GrahaPosition,
    /// The position of Saturn.
    pub saturn: GrahaPosition,
    /// The ascending node, mean or true per the requested `NodeType`; `is_retrograde` is always
    /// true.
    pub rahu: GrahaPosition,
    /// The descending node, opposite Rahu: 180 degrees away up to floating-point rounding, since
    /// the ayanamsa is subtracted from each separately. `is_retrograde` is always true.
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
    /// One of the nine Vimshottari dasha lords, numbered in Vimshottari order: 0 Ketu, 1 Venus, 2
    /// Sun, 3 Moon, 4 Mars, 5 Rahu, 6 Jupiter, 7 Saturn, 8 Mercury.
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

/// One sub-period (antardasha, bhukti) of a `MahaDasha`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct AntarDasha {
    /// The lord of the antardasha.
    pub lord: DashaLord,
    /// The UTC instant the antardasha begins.
    pub start_date: JsDate,
    /// The UTC instant the antardasha ends and the next begins.
    pub end_date: JsDate,
}

json_object!(AntarDasha {
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
});

/// One of the sub-periods of an `AntarDasha` that `vimshottari_pratyantar` and
/// `vimshottari_pratyantar_in` return.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct PratyantarDasha {
    /// The lord of the pratyantardasha.
    pub lord: DashaLord,
    /// The UTC instant the pratyantardasha begins.
    pub start_date: JsDate,
    /// The UTC instant the pratyantardasha ends and the next begins.
    pub end_date: JsDate,
}

json_object!(PratyantarDasha {
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
});

/// One major period of a `VimshottariDashaResult`, with its antardashas. The first mahadasha of a
/// result is the one running at birth, so its dates cover only the balance remaining at birth.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct MahaDasha {
    /// The lord of the mahadasha.
    pub lord: DashaLord,
    /// When the mahadasha begins; for the first one, the birth.
    pub start_date: JsDate,
    /// The UTC instant the mahadasha ends and the next begins.
    pub end_date: JsDate,
    /// The lord's full mahadasha length in years (Vimshottari 6 to 20, Ashtottari 6 to 21). It
    /// stays the full length for the first entry, whose `start_date` to `end_date` span is only the
    /// balance at birth.
    pub years: f64,
    /// The sub-periods in order, the last ending exactly at `end_date`.
    pub antar_dashas: Vec<AntarDasha>,
}

json_object!(MahaDasha {
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
    "years": years,
    "antarDashas": antar_dashas,
});

/// The mahadasha sequence from birth that `vimshottari_dasha`,
/// `Session::vimshottari_dasha_from_birth` and `ashtottari_dasha` return: nine Vimshottari
/// mahadashas covering 120 years, or eight Ashtottari ones covering 108.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct VimshottariDashaResult {
    /// The lord of the current mahadasha.
    pub current_maha_dasha_lord: DashaLord,
    /// The 0-based position in `maha_dashas` of the period holding the as-of instant (`start_date`
    /// <= as-of < `end_date`). It is 0 when the instant falls outside every mahadasha.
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
    /// Whether the transiting Moon is strong or weak from the Moon sign of the birth.
    pub enum ChandraBalamQuality {
        /// Shubha: the transit Moon in house 1, 3, 6, 7, 10 or 11 from the janma rashi.
        Strong = "strong",
        /// Ashubha: the transit Moon in any other house.
        Weak = "weak",
    }
}

/// BPHS Ch. 3: Shubha in houses 1, 3, 6, 7, 10, 11 from the janma rashi.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct ChandraBalamInfo {
    /// The transit Moon rashi counted from the janma rashi, 1 when they coincide through 12.
    pub house: i32,
    /// Strong for `house` 1, 3, 6, 7, 10 or 11, otherwise weak.
    pub quality: ChandraBalamQuality,
    /// "Shubha" when `quality` is strong and "Ashubha" when weak, regardless of the requested
    /// language.
    pub english_name: Text,
    /// The same label in the requested language (Hindi gives "शुभ" or "अशुभ").
    pub name: Text,
}

json_object!(ChandraBalamInfo {
    "house": house,
    "quality": quality,
    "englishName": english_name,
    "name": name,
});

/// A lagna (ascendant) at the birth instant: the rising point `Session::lagna` returns, and the
/// special lagnas `Session::hora_lagna`, `Session::ghati_lagna`, `Session::bhava_lagna` and
/// `Session::sripati_lagna` return.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct LagnaInfo {
    /// The lagna's sidereal ecliptic longitude in degrees, 0 (inclusive) to 360.
    pub sidereal_longitude: f64,
    /// The sign holding the lagna; index is 0 for Mesha through 11 for Meena and name is localized.
    pub rashi: RashiInfo,
    /// The lagna's offset into `rashi` in degrees, 0 to 30.
    pub degree_in_rashi: f64,
    /// The nakshatra holding the lagna, index and name only; its pada is in `pada`.
    pub nakshatra: NakshatraIndexInfo,
    /// The lagna's quarter of its nakshatra, 1 to 4.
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
#[non_exhaustive]
pub struct SripatiLagnaInfo {
    /// The lagna's sidereal longitude in degrees, 0 to 360.
    pub sidereal_longitude: f64,
    /// The sign holding the lagna.
    pub rashi: RashiInfo,
    /// The lagna's offset into its sign, 0 to 30.
    pub degree_in_rashi: f64,
    /// The nakshatra holding the lagna.
    pub nakshatra: NakshatraIndexInfo,
    /// The lagna's quarter of the nakshatra, 1 to 4.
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

/// One house of a `BhavaChart`: its cusp longitude and the rashi that longitude falls in.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct HouseInfo {
    /// The house number, 1 to 12.
    pub house: i32,
    /// The cusp's sidereal ecliptic longitude in degrees, 0 (inclusive) to 360, under the chart's
    /// ayanamsa.
    pub cusp_longitude: f64,
    /// The sign holding the cusp; index is 0 for Mesha through 11 for Meena and name is localized.
    pub rashi: RashiInfo,
    /// The cusp's offset into `rashi` in degrees, 0 to 30.
    pub degree_in_rashi: f64,
}

json_object!(HouseInfo {
    "house": house,
    "cuspLongitude": cusp_longitude,
    "rashi": rashi,
    "degreeInRashi": degree_in_rashi,
});

/// The twelve house cusps `Session::bhava` returns, and the bhava of a `BirthChart`. Angles are
/// sidereal degrees under the chart ayanamsa.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct BhavaChart {
    /// The house system the cusps were drawn with.
    pub system: HouseSystem,
    /// The twelve houses in order, Houses0 being house 1.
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
#[non_exhaustive]
pub struct PlanetPlacement {
    /// The graha placed.
    pub planet: GrahaName,
    /// The sidereal ecliptic longitude in degrees, 0 (inclusive) to 360: the natal longitude in D1,
    /// the varga longitude in a divisional chart.
    pub longitude: f64,
    /// The sign holding Longitude; index is 0 for Mesha through 11 for Meena and name is localized.
    pub rashi: RashiInfo,
    /// The offset of Longitude into `rashi` in degrees, 0 to 30.
    pub degree_in_rashi: f64,
    /// The house holding the graha, 1 to 12. In D1 it is found from the cusps of the chart's house
    /// system; in a divisional chart it is counted whole-sign from the divisional lagna rashi.
    pub house: i32,
    /// Reports retrograde motion at birth, copied from the natal position in every chart.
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

/// The natal D1 (rashi) chart: the sidereal lagna, the bhava cusps under a house system and all
/// nine grahas placed in houses. It is what the dosha, aspect and yoga functions take.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct BirthChart {
    /// Always `D1`.
    pub divisional: Text,
    /// The ascendant at birth, sidereal under the chart's ayanamsa.
    pub lagna: LagnaInfo,
    /// The twelve house cusps that the placements' house numbers are measured against.
    pub bhava: BhavaChart,
    /// One placement per graha, all nine, with house 1 to 12 found from the bhava cusps.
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
    /// A varga (divisional) chart that `Session::divisional_chart` can draw.
    pub enum Divisional {
        /// The Hora chart, two halves per rashi.
        D2 = "D2",
        /// The Drekkana chart, three parts of 10 degrees per rashi.
        D3 = "D3",
        /// The Saptamsa chart, seven parts per rashi.
        D7 = "D7",
        /// The Navamsa chart, nine parts per rashi.
        D9 = "D9",
        /// The Dasamsa chart, ten parts of 3 degrees per rashi.
        D10 = "D10",
        /// The Dwadasamsa chart, twelve parts per rashi.
        D12 = "D12",
        /// The Trimsamsa chart, five unequal parts per rashi.
        D30 = "D30",
    }
}

/// Always whole-sign anchored to the divisional lagna: vargas are not cuspal.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct DivisionalChart {
    /// The varga this chart was computed for.
    pub divisional: Divisional,
    /// The rashi of the transformed lagna: index 0 is Mesha, name is localized in the chart's
    /// language.
    pub lagna_rashi: RashiInfo,
    /// One placement per graha, all nine. Longitude and `degree_in_rashi` are in the divisional
    /// frame, and house is 1 to 12 counted whole-sign from `lagna_rashi`.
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
        /// No reference flags Mars.
        None = "none",
        /// Partial: one or two references flag Mars.
        Anshik = "anshik",
        /// Full: all three references flag Mars.
        Purna = "purna",
    }
}

/// Mars counted from one of the three references.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct MangalReference {
    /// True when `house` is 1, 2, 4, 7, 8 or 12.
    pub afflicted: bool,
    /// Mars's house, 1 to 12, counted by rashi from the reference's rashi rather than from the D1
    /// cusps.
    pub house: i32,
}

json_object!(MangalReference {
    "afflicted": afflicted,
    "house": house,
});

/// Mars in houses 1, 2, 4, 7, 8 or 12 from lagna, Moon or Venus, unless a cancellation applies.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct MangalDoshaInfo {
    /// True when at least one reference flags Mars and no cancellation applies.
    pub afflicted: bool,
    /// Independent of cancellations, so `Anshik` can pair with `afflicted: false`.
    pub severity: MangalDoshaSeverity,
    /// Mars counted from the lagna's rashi.
    pub from_lagna: MangalReference,
    /// Mars counted from the Moon's rashi.
    pub from_moon: MangalReference,
    /// Mars counted from Venus's rashi.
    pub from_venus: MangalReference,
    /// Lists , in English, each rule that cleared the dosha: Mars in its own sign (Aries or
    /// Scorpio) or exalted in Capricorn, Mars in the same D1 house as Jupiter, the Moon or Venus,
    /// or Mars in the 5th, 7th or 9th rashi from Jupiter.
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

/// The pairwise Manglik verdict `mangal_compatibility` returns: each native's own `MangalDoshaInfo`
/// plus the mutual cancellation rule, under which two Manglik natives cancel each other.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct MangalCompatibility {
    /// The first chart's own verdict.
    pub boy: MangalDoshaInfo,
    /// The second chart's own verdict.
    pub girl: MangalDoshaInfo,
    /// True only when exactly one native is Manglik.
    pub afflicted: bool,
    /// The single entry "both natives Manglik, mutual cancellation" when both are afflicted, else
    /// empty.
    pub cancellations: Vec<Text>,
    /// A one-line English summary: which natives are Manglik, with their severity when any is, or
    /// that neither is.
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
#[non_exhaustive]
pub struct SadeSatiInfo {
    /// True while Saturn's rashi at the instant is one of the three arc rashis.
    pub active: bool,
    /// `None` when not active. Otherwise 1 is Saturn in the rashi before the Moon's (the 12th), 2
    /// in the Moon's rashi, 3 in the rashi after it (the 2nd).
    pub phase: Option<i32>,
    /// When Saturn entered the current arc, found to one day resolution. It is `None` when not
    /// active, and also `None` if the scan (12 years back in 7 day steps) finds no exit stable for
    /// 90 days.
    pub current_arc_start: Option<JsDate>,
    /// When Saturn leaves the current arc, found to one day resolution. It is `None` when not
    /// active, and also `None` if the scan (30 years forward in 7 day steps) finds no exit stable
    /// for 90 days.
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
    /// Says whether a tara is favourable. Vipat (2), Pratyari (4) and Vadha (6) are inauspicious;
    /// the other six are auspicious.
    pub enum TarabalaQuality {
        /// The six favourable taras.
        Auspicious = "auspicious",
        /// Vipat, Pratyari and Vadha.
        Inauspicious = "inauspicious",
    }
}

/// The tara `tarabala` returns for a transit nakshatra counted from the janma nakshatra, both given
/// 0-based (0 is Ashwini).
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct TarabalaInfo {
    /// 0..8 from the janma nakshatra, the 9-tara cycle repeating over the 27.
    pub tara_index: i32,
    /// The fixed English name for `tara_index`: Janma, Sampat, Vipat, Kshema, Pratyari, Sadhaka,
    /// Vadha, mitra, Ati-mitra.
    pub english_name: Text,
    /// The same tara in the requested language.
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
        /// A graha in its exaltation rashi.
        Exalted = "exalted",
        /// A graha in its moolatrikona rashi.
        Moolatrikona = "moolatrikona",
        /// A graha in a rashi it rules.
        Own = "own",
        /// A graha in a rashi ruled by a friend.
        Friend = "friend",
        /// A graha in a rashi ruled by a neutral, and Rahu or Ketu anywhere they are neither
        /// exalted nor debilitated.
        Neutral = "neutral",
        /// A graha in a rashi ruled by an enemy.
        Enemy = "enemy",
        /// A graha in its debilitation rashi.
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

/// The options of `aspects`.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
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
#[non_exhaustive]
pub struct PlanetShadbala {
    /// Positional strength: uchcha (exaltation arc) plus saptavargaja (dignity in D1, D2, D3, D7,
    /// D9, D12 and D30) plus ojha-yugma (odd or even rashi and navamsa) plus drekkana.
    pub sthana: f64,
    /// Directional strength, 0 to 60, from the graha's arc to the cusp of its strong house (the
    /// 1st, 4th, 7th or 10th, whole-sign from the lagna).
    pub dig: f64,
    /// Temporal strength: nathonatha plus paksha.
    pub kala: f64,
    /// Motional strength: 30 for the Sun and Moon, 60 when retrograde, 15 within 10 degrees of the
    /// Sun, otherwise 30.
    pub chesta: f64,
    /// The fixed natural strength: Sun 60, Moon 51.43, Venus 42.86, Jupiter 34.29, Mercury 25.71,
    /// Mars 17.14, Saturn 8.57.
    pub naisargika: f64,
    /// Net aspectual strength from the other visible grahas, benefic aspects positive and malefic
    /// negative, so it can be below zero. Its weights are 60 for the 7th and 45, 30 or 15 for the
    /// special aspects.
    pub drik: f64,
    /// The sum of the six components with a negative `drik` counted as zero, so `total` can exceed
    /// the raw sum by |`drik`|.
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
    /// The variant of a Kaal Sarp dosha, decided by the house Rahu occupies, 1 to 12 in this order.
    pub enum KaalSarpSubtype {
        /// The subtype for Rahu in house 1.
        Anant = "anant",
        /// The subtype for Rahu in house 2.
        Kulik = "kulik",
        /// The subtype for Rahu in house 3.
        Vasuki = "vasuki",
        /// The subtype for Rahu in house 4.
        Shankhpal = "shankhpal",
        /// The subtype for Rahu in house 5.
        Padma = "padma",
        /// The subtype for Rahu in house 6.
        Mahapadma = "mahapadma",
        /// The subtype for Rahu in house 7.
        Takshak = "takshak",
        /// The subtype for Rahu in house 8.
        Karkotak = "karkotak",
        /// The subtype for Rahu in house 9.
        Shankhachud = "shankhachud",
        /// The subtype for Rahu in house 10.
        Ghatak = "ghatak",
        /// The subtype for Rahu in house 11.
        Vishdhar = "vishdhar",
        /// The subtype for Rahu in house 12.
        Sheshnag = "sheshnag",
    }
}

/// What `kaal_sarp` reports for a D1 birth chart: whether every visible graha lies inside one 180
/// degree arc bounded by Rahu and Ketu, in either direction, and which variant that makes it.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct KaalSarpDoshaInfo {
    /// True only when all 7 visible planets are between Rahu and Ketu.
    pub afflicted: bool,
    /// The variant, decided by Rahu's house; `None` when there is no dosha.
    pub subtype: Option<KaalSarpSubtype>,
    /// Paritha: exactly one planet outside the axis.
    pub partial: bool,
    /// The bhava Rahu occupies in the chart, 1 to 12.
    pub rahu_house: i32,
    /// The bhava Ketu occupies in the chart, 1 to 12.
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
#[non_exhaustive]
pub struct PitruDoshaInfo {
    /// True when at least one trigger matched.
    pub afflicted: bool,
    /// One English line for each trigger that matched, in the order Sun with Rahu, Sun with Saturn,
    /// Rahu in the 9th, 9th lord with Rahu.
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
#[non_exhaustive]
pub struct AshtakavargaReduced {
    /// The cell-wise sum of the seven reduced `bhinnashtaka` grids; index 0 is Mesha.
    pub sarvashtaka: BhinnashtakaGrid,
    /// Each receiving graha's grid after both reductions.
    pub bhinnashtaka: BTreeMap<GrahaName, BhinnashtakaGrid>,
}

json_object!(AshtakavargaReduced {
    "sarvashtaka": sarvashtaka,
    "bhinnashtaka": bhinnashtaka,
});

/// What `ashtakavarga` returns for a D1 birth chart (BPHS Ch. 66): the seven `bhinnashtaka` grids,
/// their `sarvashtaka` sum, and the reduced grids when they were requested.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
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
    /// The family a yoga of the catalog belongs to.
    pub enum YogaType {
        /// The Pancha Mahapurusha family: Ruchaka, Bhadra, Hamsa, Malavya and Sasha.
        Mahapurusha = "mahapurusha",
        /// The Moon-anchored yogas: Gajakesari, Sunapha, Anapha, Durudhura and Kemadruma.
        Lunar = "lunar",
        /// The Sun-anchored yogas: Budha-Aditya, Veshi, Vasi and Ubhayachari.
        Solar = "solar",
        /// Raja Yoga, dharma-Karmadhipati, Vipareeta raja Yoga and Lakshmi Yoga.
        Raja = "raja",
        /// The wealth yogas: Dhana Yoga (2-11), Dhana Yoga (5-9) and Vasumati Yoga.
        Dhana = "dhana",
        /// Vargottama and Yogakaraka.
        Special = "special",
        /// Neecha bhanga.
        Cancellation = "cancellation",
        /// Daridra Yoga.
        Negative = "negative",
    }
}

string_enum! {
    /// Transliterated proper nouns, intentionally not locale-resolved.
    pub enum YogaName {
        /// Mars own, moolatrikona or exalted in a kendra house (1, 4, 7 or 10).
        Ruchaka = "Ruchaka",
        /// Mercury own, moolatrikona or exalted in a kendra house (1, 4, 7 or 10).
        Bhadra = "Bhadra",
        /// Jupiter own, moolatrikona or exalted in a kendra house (1, 4, 7 or 10).
        Hamsa = "Hamsa",
        /// Venus own, moolatrikona or exalted in a kendra house (1, 4, 7 or 10).
        Malavya = "Malavya",
        /// Saturn own, moolatrikona or exalted in a kendra house (1, 4, 7 or 10).
        Sasha = "Sasha",
        /// Jupiter in a kendra (1st, 4th, 7th or 10th) from the Moon.
        Gajakesari = "Gajakesari",
        /// Mars, Mercury, Jupiter, Venus or Saturn in the 2nd rashi from the Moon.
        Sunapha = "Sunapha",
        /// Mars, Mercury, Jupiter, Venus or Saturn in the 12th rashi from the Moon.
        Anapha = "Anapha",
        /// Sunapha and Anapha at once: one of Mars, Mercury, Jupiter, Venus or Saturn in each of
        /// the 2nd and 12th rashis from the Moon.
        Durudhura = "Durudhura",
        /// The Moon with no visible graha other than the Sun conjunct, 2nd or 12th from it: the
        /// case where none of Sunapha, Anapha and Durudhura forms.
        Kemadruma = "Kemadruma",
        /// The Sun and Mercury in the same rashi.
        BudhaAditya = "Budha-Aditya",
        /// Mars, Mercury, Jupiter, Venus or Saturn in the 2nd rashi from the Sun.
        Veshi = "Veshi",
        /// Mars, Mercury, Jupiter, Venus or Saturn in the 12th rashi from the Sun.
        Vasi = "Vasi",
        /// Veshi and Vasi at once: one of Mars, Mercury, Jupiter, Venus or Saturn in each of the
        /// 2nd and 12th rashis from the Sun.
        Ubhayachari = "Ubhayachari",
        /// A kendra lord and a trikona lord conjunct or in mutual aspect.
        RajaYoga = "Raja Yoga",
        /// The 9th and 10th lords, when distinct, conjunct or in mutual aspect.
        DharmaKarmadhipati = "Dharma-Karmadhipati",
        /// The distinct lords of houses 6, 8 and 12 all in one rashi, with the first of those lords
        /// placed in house 6, 8 or 12.
        VipareetaRajaYoga = "Vipareeta Raja Yoga",
        /// The 9th lord and Venus both own, moolatrikona or exalted.
        LakshmiYoga = "Lakshmi Yoga",
        /// The 2nd and 11th lords, when distinct, in one rashi.
        DhanaYoga2To11 = "Dhana Yoga (2-11)",
        /// The 5th and 9th lords, when distinct, in one rashi.
        DhanaYoga5To9 = "Dhana Yoga (5-9)",
        /// Every natural benefic in an upachaya house (3, 6, 10 or 11) from the lagna.
        VasumatiYoga = "Vasumati Yoga",
        /// A graha in the same rashi in D1 and D9. It needs `ComputeYogasOptions::navamsa` and is
        /// skipped silently without it.
        Vargottama = "Vargottama",
        /// The lagna's Yogakaraka graha, reported for lagnas that have one.
        Yogakaraka = "Yogakaraka",
        /// A debilitated graha whose debility is cancelled; type cancellation.
        NeechaBhanga = "Neecha Bhanga",
        /// The 11th lord in house 12, or the 2nd lord in house 6, 8 or 12.
        DaridraYoga = "Daridra Yoga",
    }
}

/// What cancels a yoga.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct YogaBhanga {
    /// True when at least one cancelling condition holds.
    pub applies: bool,
    /// One English line per cancelling condition: the yoga's graha conjunct the Sun or Moon
    /// (Mahapurusha), or Jupiter combust within 10 degrees of the Sun or debilitated (Gajakesari).
    /// Empty.
    pub reasons: Vec<Text>,
}

json_object!(YogaBhanga {
    "applies": applies,
    "reasons": reasons,
});

/// One matched entry of the yoga catalog, as `yogas` returns them for a D1 birth chart.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct Yoga {
    /// The catalog yoga that matched.
    pub name: YogaName,
    /// The family of `name`.
    pub r#type: YogaType,
    /// Holds at least one English line saying which placements satisfied the rule.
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
        /// Rank 1, the graha with the highest degree in rashi.
        Atmakaraka = "Atmakaraka",
        /// Rank 2, the graha with the second highest degree in rashi.
        Amatyakaraka = "Amatyakaraka",
        /// Rank 3, the graha with the third highest degree in rashi.
        Bhratrukaraka = "Bhratrukaraka",
        /// Rank 4, the graha with the fourth highest degree in rashi.
        Matrukaraka = "Matrukaraka",
        /// Rank 5, the graha with the fifth highest degree in rashi.
        Putrakaraka = "Putrakaraka",
        /// Rank 6, the graha with the sixth highest degree in rashi.
        Gnatikaraka = "Gnatikaraka",
        /// Rank 7, the graha with the lowest degree in rashi.
        Darakaraka = "Darakaraka",
    }
}

/// What `jaimini_karakas` returns: the seven visible grahas (Ketu and Rahu excluded) assigned to
/// the Chara Karaka roles by descending degree within rashi, ties kept in Sun through Saturn order.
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
#[non_exhaustive]
pub struct BhavaBalaPerHouse {
    /// The Shadbala total of the lord of the rashi on the house cusp.
    pub bhavadhipati: f64,
    /// A fixed value for the house number: 60, 40, 20, 0, 5, 10, 15, 20, 25, 30, 40 and 50 for
    /// houses 1 to 12.
    pub dik: f64,
    /// Sums the aspects of the seven visible grahas on the house, benefics positive and malefics
    /// negative, then floors the sum at 0.
    pub drik: f64,
    /// Sums the naisargika bala of the visible grahas occupying the house, benefics positive and
    /// malefics negative. It is not floored, so it can be negative.
    pub sthana: f64,
    /// Bhavadhipati + `dik` + `drik` + `sthana`.
    pub total: f64,
}

json_object!(BhavaBalaPerHouse {
    "bhavadhipati": bhavadhipati,
    "dik": dik,
    "drik": drik,
    "sthana": sthana,
    "total": total,
});

/// What `Session::bhava_bala` returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct BhavaBalaResult {
    /// Twelve entries, house 1 first (index 0 is house 1).
    pub houses: Vec<BhavaBalaPerHouse>,
}

json_object!(BhavaBalaResult {
    "houses": houses,
});

/// Upadesa Sutras Ch. 1: count from the bhava as many houses as the bhava is from its lord.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct Arudha {
    /// The house number, 1 to 12.
    pub bhava: i32,
    /// The pada's rashi as a 0-based index, 0 = Mesha.
    pub arudha_rashi: i32,
    /// That rashi's name in the language passed to `arudhas`.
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

/// Places one of the seven Upagrahas.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct UpagrahaPosition {
    /// The sidereal longitude in degrees, 0 inclusive to 360 exclusive.
    pub longitude: f64,
    /// The 0-based rashi index, 0 = Mesha.
    pub rashi: i32,
    /// The rashi's name in the request's language.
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

/// The seven shadowy sub-planets of a birth, which `Session::upagrahas` returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct Upagrahas {
    /// Start of Saturn's eighth of the day or of the night (BPHS Ch. 5).
    pub gulika: UpagrahaPosition,
    /// Midpoint of that same eighth.
    pub mandi: UpagrahaPosition,
    /// The Sun's sidereal longitude plus 133 degrees 20 minutes.
    pub dhuma: UpagrahaPosition,
    /// 360 degrees minus Dhuma.
    pub vyatipata: UpagrahaPosition,
    /// Vyatipata plus 180 degrees.
    pub parivesha: UpagrahaPosition,
    /// 360 degrees minus `parivesha`.
    pub indrachapa: UpagrahaPosition,
    /// Indrachapa plus 16 degrees 40 minutes.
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
#[non_exhaustive]
pub struct ArgalaTrikona {
    /// The placements in the 5th from the bhava, except Ketu, which counts here from the 9th
    /// instead.
    pub sources: Vec<PlanetPlacement>,
    /// The placements in the 9th from the bhava, plus Ketu when it is in the 5th.
    pub virodhakas: Vec<PlanetPlacement>,
}

json_object!(ArgalaTrikona {
    "sources": sources,
    "virodhakas": virodhakas,
});

/// The primary Argala of one bhava (Upadesa Sutras Ch. 1, BPHS Ch. 51). All nine grahas take part,
/// with no benefic or malefic filter, listed in the order of the chart's planets.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct ArgalaPerBhava {
    /// The house number, 1 to 12.
    pub bhava: i32,
    /// The planets in the 2nd, 4th and 11th houses from the bhava.
    pub argala: Vec<PlanetPlacement>,
    /// The planets in the 3rd, 10th and 12th houses from the bhava.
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
        /// Ruled by the Moon, 1 year.
        Mangala = "Mangala",
        /// Ruled by the Sun, 2 years.
        Pingala = "Pingala",
        /// Ruled by Jupiter, 3 years.
        Dhanya = "Dhanya",
        /// Ruled by Mars, 4 years.
        Bhramari = "Bhramari",
        /// Ruled by Mercury, 5 years.
        Bhadrika = "Bhadrika",
        /// Ruled by Saturn, 6 years.
        Ulka = "Ulka",
        /// Ruled by Venus, 7 years.
        Siddha = "Siddha",
        /// Ruled by Rahu, 8 years.
        Sankata = "Sankata",
    }
}

/// One sub-period inside a `YoginiMahaDasha`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct YoginiAntarDasha {
    /// The sub-period's Yogini.
    pub yogini: YoginiName,
    /// That Yogini's planet, as in `YoginiMahaDasha::lord`.
    pub lord: DashaLord,
    /// The sub-period's start as a UTC instant; the first one starts with its mahadasha, at birth
    /// in the first mahadasha.
    pub start_date: JsDate,
    /// The sub-period's end, the next sub-period's `start_date`.
    pub end_date: JsDate,
}

json_object!(YoginiAntarDasha {
    "yogini": yogini,
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
});

/// One of the eight mahadashas of a Yogini dasha.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct YoginiMahaDasha {
    /// The ruling Yogini.
    pub yogini: YoginiName,
    /// The Yogini's planet: Moon, Sun, Jupiter, Mars, Mercury, Saturn, Venus and Rahu for the eight
    /// Yoginis in cycle order.
    pub lord: DashaLord,
    /// The period's start as a UTC instant; the first period starts at birth.
    pub start_date: JsDate,
    /// The period's end, which is the next period's `start_date`.
    pub end_date: JsDate,
    /// The Yogini's full table length, 1 for Mangala through 8 for Sankata, even for the first
    /// period, whose dates only span the unexpired balance at birth.
    pub years: f64,
    /// The sub-periods cycling onward from this Yogini, each lasting its own `years`/36 of the full
    /// period, the last ending exactly at `end_date`.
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

/// What `yogini_dasha` returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct YoginiDashaResult {
    /// The yogini of the current period.
    pub current_yogini: YoginiName,
    /// The index in `maha_dashas` of the period whose `start_date` is at or before the as-of
    /// instant and whose `end_date` is after it, or 0 when no period holds it.
    pub current_index: i32,
    /// Holds eight periods, the first being the Yogini running at birth (chosen from the Moon's
    /// nakshatra) and starting at birth.
    pub maha_dashas: Vec<YoginiMahaDasha>,
}

json_object!(YoginiDashaResult {
    "currentYogini": current_yogini,
    "currentIndex": current_index,
    "mahaDashas": maha_dashas,
});

/// One rashi period of the Jaimini Chara dasha.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct CharaMahaDasha {
    /// 0 = Mesha … 11 = Meena
    pub rashi: i32,
    /// The rashi's ruling planet as a `DashaLord`: Mars for Mesha and Vrischika, Venus for
    /// Vrishabha and Tula, Mercury for Mithuna and Kanya, Moon for Karka, Sun for Simha, Jupiter
    /// for Dhanus and Meena, Saturn for Makara and Kumbha.
    pub lord: DashaLord,
    /// The period's start as a UTC instant; the first period starts at birth.
    pub start_date: JsDate,
    /// The period's end, the next period's `start_date`.
    pub end_date: JsDate,
    /// Fixed by the rashi's modality whatever the chart: 9 for a movable, 8 for a fixed and 7 for a
    /// dual sign, not the Jaimini count to the sign's lord. The dates span `years` times 365.25
    /// days.
    pub years: f64,
}

json_object!(CharaMahaDasha {
    "rashi": rashi,
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
    "years": years,
});

/// What `Session::chara_dasha` returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct CharaDashaResult {
    /// The index in `maha_dashas` of the period holding the as-of instant (`start_date` at or
    /// before it, `end_date` after it), or 0 when none does.
    pub current_index: i32,
    /// The rashi of the current period, 0-based.
    pub current_rashi: i32,
    /// Twelve periods, forward from the lagna rashi.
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
        /// Chosen when the lagna rashi is vishama pada: Mesha, Vrishabha, Mithuna, Tula, Vrischika
        /// or Dhanus.
        Forward = "forward",
        /// Chosen for the sama pada rashis: Karka, Simha, Kanya, Makara, Kumbha or Meena.
        Backward = "backward",
    }
}

/// One rashi period of a Narayan dasha.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct NarayanMahaDasha {
    /// 0 = Mesha … 11 = Meena
    pub rashi: i32,
    /// The rashi's ruling planet as a `DashaLord`, the same table as `CharaMahaDasha::lord`.
    pub lord: DashaLord,
    /// The period's start as a UTC instant; the first period starts at birth.
    pub start_date: JsDate,
    /// The period's end, the next period's `start_date`.
    pub end_date: JsDate,
    /// 9, 8 or 7 by the rashi's modality (movable, fixed, dual) from `Session::narayan_dasha`, or
    /// the variable-duration value from `Session::narayan_dasha_variable`. The dates span `years`
    /// times 365.25 days.
    pub years: f64,
}

json_object!(NarayanMahaDasha {
    "rashi": rashi,
    "lord": lord,
    "startDate": start_date,
    "endDate": end_date,
    "years": years,
});

/// What `Session::narayan_dasha` and `Session::narayan_dasha_variable` return.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct NarayanDashaResult {
    /// The walk chosen from the lagna rashi's pada, see `NarayanDirection::Forward` and
    /// `NarayanDirection::Backward`.
    pub direction: NarayanDirection,
    /// Lagna's rashi: the first dasha begins here.
    pub starting_rashi: i32,
    /// The index in `maha_dashas` of the period holding the as-of instant (`start_date` at or
    /// before it, `end_date` after it), or 0 when none does.
    pub current_index: i32,
    /// The rashi of the current period, 0-based.
    pub current_rashi: i32,
    /// Twelve periods, one per rashi, walked in `direction` from `starting_rashi`.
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
#[allow(clippy::exhaustive_structs)] // the caller builds it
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

impl NatalMoon {
    /// The Moon alone. The cancellations that need the lagna or the Navamsa are not looked for.
    pub const fn new(rashi: i32, nakshatra: i32) -> NatalMoon {
        NatalMoon {
            rashi,
            nakshatra,
            lagna_rashi: None,
            navamsa_rashi: None,
            nakshatra_pada: None,
        }
    }
}

/// Every flag defaults off.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct AshtakootOptions {
    /// Restore a doshic Gana score (≤ 1) to 6 when the rashi-lords are the same graha or mutual friends;
    /// the reference almanac applies no Gana cancellation.
    pub gana_cancellation: bool,
}

string_enum! {
    /// One of the eight Ashtakoot kootas, in scoring order: their full scores are 1 to 8, 36 in
    /// all.
    pub enum KootName {
        /// Compares the varna rank of the two Moon rashis, worth 0 or 1.
        Varna = "Varna",
        /// Scores the vashya classes of the Moon rashis, at most 2.
        Vashya = "Vashya",
        /// Awards 1.5 per auspicious nakshatra-count direction, at most 3.
        Tara = "Tara",
        /// Scores the yoni animals of the Moon nakshatras, at most 4.
        Yoni = "Yoni",
        /// Scores the friendship of the Moon rashi lords, at most 5.
        GrahaMaitri = "Graha Maitri",
        /// Scores the gana classes of the Moon nakshatras, at most 6.
        Gana = "Gana",
        /// 7, or 0 for a doshic rashi distance unless cancelled.
        Bhakoot = "Bhakoot",
        /// 8, or 0 when both nadis match unless cancelled.
        Nadi = "Nadi",
    }
}

/// One koota's line in an `AshtakootResult`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct KootScore {
    /// The koota this score belongs to.
    pub name: KootName,
    /// Float64 because three kootas award halves or one-and-a-halves: Vashya and Graha Maitri have
    /// 0.5 entries in their tables, and Tara awards 1.5 per auspicious direction. Yoni and Gana
    /// score whole numbers.
    pub score: f64,
    /// The koota's full score, 1 to 8 by koota.
    pub max_score: i32,
    /// Explains the score in English; it is not localized and ends with the cancellation reason
    /// when one fired.
    pub description: Text,
}

json_object!(KootScore {
    "name": name,
    "score": score,
    "maxScore": max_score,
    "description": description,
});

/// The 36-point Ashtakoot Guna Milan that `ashtakoot` returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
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
    /// One of the ten Tamil poruthams, in scoring order.
    pub enum PoruthamName {
        /// Passes when the girl-to-boy nakshatra count modulo 9 is 0, 2, 4, 6 or 8.
        Dina = "Dina",
        /// Fails only for a Manushya and Rakshasa pairing.
        Gana = "Gana",
        /// Passes when the girl-to-boy nakshatra count is 4, 7, 10, 13, 16, 19, 22 or 25.
        Mahendra = "Mahendra",
        /// Passes when the girl-to-boy nakshatra count exceeds 13.
        SthreeDeergha = "SthreeDeergha",
        /// Fails, as a veto, only when the yoni animals are one of the seven enemy pairs; it does
        /// not read the Ashtakoot Yoni score.
        Yoni = "Yoni",
        /// Fails on a doshic pair of rashi distances.
        Rashi = "Rashi",
        /// Fails when either Moon rashi lord holds the other as an enemy.
        Rashyathipathi = "Rashyathipathi",
        /// Passes on an Ashtakoot Vashya score above 0.
        Vasya = "Vasya",
        /// Fails, as a veto, when both nakshatras share a rajju.
        Rajju = "Rajju",
        /// Fails, as a veto, when the nakshatras are vedha partners.
        Vedha = "Vedha",
    }
}

/// One porutham's line in a `PathuPoruthamResult`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct PoruthamScore {
    /// The porutham this line scores.
    pub name: PoruthamName,
    /// Reports whether the porutham is satisfied.
    pub passes: bool,
    /// Explains the outcome in English; it is not localized.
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

/// The ten-fold pass/fail match that `pathu_porutham` returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct PathuPoruthamResult {
    /// Counts the poruthams that passed, 0 to 10.
    pub total_passes: i32,
    /// True iff no veto-level koot failed and at least 5 pass.
    pub recommended: bool,
    /// The ten poruthams in scoring order, Dina first and Vedha last.
    pub poruthams: Vec<PoruthamScore>,
}

json_object!(PathuPoruthamResult {
    "totalPasses": total_passes,
    "recommended": recommended,
    "poruthams": poruthams,
});

/// The options of `ashtakavarga`.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct AshtakavargaOptions {
    /// Add the Trikona- and Ekadhipatya-Sodhana grids. Default false.
    pub reductions: bool,
}

/// The options of `argala`.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct ArgalaOptions {
    /// Add the 5/9 trine variant. Default false.
    pub include_trikonargala: bool,
}

/// The default evaluates the whole catalog, without Vargottama.
#[derive(Clone, Copy, Debug)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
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

/// Places one saham in a `VarshaphalaChart`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct SahamPosition {
    /// The saham's sidereal longitude in degrees, 0 to 360.
    pub longitude: f64,
    /// 0..11.
    pub rashi: i32,
    /// Rashi's name in the chart's language.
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
#[non_exhaustive]
pub struct MunthaInfo {
    /// 0..11.
    pub rashi: i32,
    /// The lord of the muntha's rashi.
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
#[non_exhaustive]
pub struct VarshaphalaChart {
    /// When the sidereal Sun returns to its natal longitude.
    pub solar_return_instant: JsDate,
    /// The lagna at `solar_return_instant` for the given location.
    pub varsha_lagna: LagnaInfo,
    /// The Muntha for the year; see `MunthaInfo`.
    pub muntha: MunthaInfo,
    /// Varsha Pati: strongest of the four classical candidates by Shadbala.
    pub year_lord: GrahaName,
    /// The 27 sahams computed from this chart.
    pub sahams: BTreeMap<SahamName, SahamPosition>,
    /// True when the Sun is above the horizon at `solar_return_instant` at the location. A night
    /// return picks the night Triraashi Pati and swaps X and Y in the sahams flagged for it.
    pub is_day_birth: bool,
    /// The D1 placements at the return, all nine.
    pub planets: Vec<PlanetPlacement>,
    /// The house chart at `solar_return_instant` in the requested house system.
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
#[non_exhaustive]
pub struct TithiPraveshaChart {
    /// The instant of the return.
    pub pravesh_instant: JsDate,
    /// 0..29: Shukla 1..15 → 0..14, Krishna 1..15 → 15..29.
    pub natal_tithi: i32,
    /// Equals `natalTithi` except when the natal separation lies within about 1e-4° (under a second of
    /// time) of a tithi boundary, the tolerance the match is found to.
    pub pravesh_tithi: i32,
    /// The lagna at `pravesh_instant` for the given location.
    pub varsha_lagna: LagnaInfo,
    /// The D1 placements at the return, all nine.
    pub planets: Vec<PlanetPlacement>,
    /// The house chart at `pravesh_instant` in the requested house system.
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
#[non_exhaustive]
pub struct KpSubLordInfo {
    /// Sidereal longitude in degrees, [0, 360).
    pub longitude: f64,
    /// Rashi index 0..11.
    pub rashi: i32,
    /// Nakshatra index 0..26.
    pub nakshatra: i32,
    /// The visible graha ruling `rashi`.
    pub sign_lord: GrahaName,
    /// The Vimshottari lord of Nakshatra.
    pub star_lord: DashaLord,
    /// Rules the part of the nakshatra that holds the longitude: nine parts sized by the
    /// Vimshottari years, starting from `star_lord` and following the Vimshottari order.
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

/// What `Session::kp_cuspal_sub_lords` returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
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
#[non_exhaustive]
pub struct KpSignificators {
    /// Each graha's signified houses.
    pub by_planet: BTreeMap<GrahaName, Vec<i32>>,
    /// By house, 1..12.
    pub by_house: BTreeMap<i32, Vec<GrahaName>>,
}

json_object!(KpSignificators {
    "byPlanet": by_planet,
    "byHouse": by_house,
});
