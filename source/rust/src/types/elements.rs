use super::{JsDate, MasaSystem, Text};
use crate::json_writer::{json_object, JsonWriter, WriteJson};

/// `start_local` / `end_local` are offset-carrying ISO 8601 in the result's timezone.
#[derive(Clone, Debug, PartialEq)]
pub struct TimePeriod {
    pub start: JsDate,
    pub end: JsDate,
    pub start_local: String,
    pub end_local: String,
}

json_object!(TimePeriod {
    "start": start,
    "end": end,
    "startLocal": start_local,
    "endLocal": end_local,
});

string_enum! {
    pub enum DayNightSegment {
        Day = "day",
        Night = "night",
    }
}

/// `segment` names the half the ordinal counts in (15 each). Only Tuesday's second window is a
/// night one.
#[derive(Clone, Debug, PartialEq)]
pub struct DurMuhurtaPeriod {
    pub start: JsDate,
    pub end: JsDate,
    pub start_local: String,
    pub end_local: String,
    pub segment: DayNightSegment,
}

json_object!(DurMuhurtaPeriod {
    "start": start,
    "end": end,
    "startLocal": start_local,
    "endLocal": end_local,
    "segment": segment,
});

#[derive(Clone, Debug, PartialEq)]
pub struct TithiInfo {
    pub index: i32,
    pub name: Text,
    pub paksha: Text,
    pub number: i32,
    pub completion_percentage: f64,
    pub end_time: Option<JsDate>,
}

json_object!(TithiInfo {
    "index": index,
    "name": name,
    "paksha": paksha,
    "number": number,
    "completionPercentage": completion_percentage,
    "endTime": end_time,
});

#[derive(Clone, Debug, PartialEq)]
pub struct NakshatraInfo {
    pub index: i32,
    pub name: Text,
    pub pada: i32,
    pub degrees_in_nakshatra: f64,
    pub completion_percentage: f64,
    pub end_time: Option<JsDate>,
}

json_object!(NakshatraInfo {
    "index": index,
    "name": name,
    "pada": pada,
    "degreesInNakshatra": degrees_in_nakshatra,
    "completionPercentage": completion_percentage,
    "endTime": end_time,
});

#[derive(Clone, Debug, PartialEq)]
pub struct YogaInfo {
    pub index: i32,
    pub name: Text,
    pub completion_percentage: f64,
    pub end_time: Option<JsDate>,
}

json_object!(YogaInfo {
    "index": index,
    "name": name,
    "completionPercentage": completion_percentage,
    "endTime": end_time,
});

string_enum! {
    pub enum KaranaType {
        Fixed = "fixed",
        Movable = "movable",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct KaranaInfo {
    pub index: i32,
    pub name: Text,
    pub r#type: KaranaType,
    pub completion_percentage: f64,
    pub end_time: Option<JsDate>,
}

json_object!(KaranaInfo {
    "index": index,
    "name": name,
    "type": r#type,
    "completionPercentage": completion_percentage,
    "endTime": end_time,
});

#[derive(Clone, Debug, PartialEq)]
pub struct VaraInfo {
    pub index: i32,
    pub name: Text,
    pub short_name: Text,
    pub english_name: Text,
}

json_object!(VaraInfo {
    "index": index,
    "name": name,
    "shortName": short_name,
    "englishName": english_name,
});

/// The first `start_time` is the true boundary instant however far before sunrise; a trailing
/// `end_time` is clamped to next sunrise so the segments tile [sunrise, nextSunrise].
#[derive(Clone, Debug, PartialEq)]
pub struct DailyTithiInfo {
    pub index: i32,
    pub name: Text,
    pub paksha: Text,
    pub number: i32,
    pub completion_percentage: f64,
    pub end_time: Option<JsDate>,
    pub start_time: Option<JsDate>,
    pub is_active_at_sunrise: bool,
    pub start_time_local: Option<String>,
    pub end_time_local: Option<String>,
}

json_object!(DailyTithiInfo {
    "index": index,
    "name": name,
    "paksha": paksha,
    "number": number,
    "completionPercentage": completion_percentage,
    "endTime": end_time,
    "startTime": start_time,
    "isActiveAtSunrise": is_active_at_sunrise,
    "startTimeLocal": start_time_local,
    "endTimeLocal": end_time_local,
});

/// Its times are bounded as in [`DailyTithiInfo`].
#[derive(Clone, Debug, PartialEq)]
pub struct DailyNakshatraInfo {
    pub index: i32,
    pub name: Text,
    pub pada: i32,
    pub degrees_in_nakshatra: f64,
    pub completion_percentage: f64,
    pub end_time: Option<JsDate>,
    pub start_time: Option<JsDate>,
    pub is_active_at_sunrise: bool,
    pub start_time_local: Option<String>,
    pub end_time_local: Option<String>,
}

json_object!(DailyNakshatraInfo {
    "index": index,
    "name": name,
    "pada": pada,
    "degreesInNakshatra": degrees_in_nakshatra,
    "completionPercentage": completion_percentage,
    "endTime": end_time,
    "startTime": start_time,
    "isActiveAtSunrise": is_active_at_sunrise,
    "startTimeLocal": start_time_local,
    "endTimeLocal": end_time_local,
});

/// Its times are bounded as in [`DailyTithiInfo`].
#[derive(Clone, Debug, PartialEq)]
pub struct DailyYogaInfo {
    pub index: i32,
    pub name: Text,
    pub completion_percentage: f64,
    pub end_time: Option<JsDate>,
    pub start_time: Option<JsDate>,
    pub is_active_at_sunrise: bool,
    pub start_time_local: Option<String>,
    pub end_time_local: Option<String>,
}

json_object!(DailyYogaInfo {
    "index": index,
    "name": name,
    "completionPercentage": completion_percentage,
    "endTime": end_time,
    "startTime": start_time,
    "isActiveAtSunrise": is_active_at_sunrise,
    "startTimeLocal": start_time_local,
    "endTimeLocal": end_time_local,
});

/// Its times are bounded as in [`DailyTithiInfo`].
#[derive(Clone, Debug, PartialEq)]
pub struct DailyKaranaInfo {
    pub index: i32,
    pub name: Text,
    pub r#type: KaranaType,
    pub completion_percentage: f64,
    pub end_time: Option<JsDate>,
    pub start_time: Option<JsDate>,
    pub is_active_at_sunrise: bool,
    pub start_time_local: Option<String>,
    pub end_time_local: Option<String>,
}

json_object!(DailyKaranaInfo {
    "index": index,
    "name": name,
    "type": r#type,
    "completionPercentage": completion_percentage,
    "endTime": end_time,
    "startTime": start_time,
    "isActiveAtSunrise": is_active_at_sunrise,
    "startTimeLocal": start_time_local,
    "endTimeLocal": end_time_local,
});

#[derive(Clone, Debug, PartialEq)]
pub struct RashiInfo {
    /// 0 = Mesha … 11 = Meena
    pub index: i32,
    pub name: Text,
}

json_object!(RashiInfo {
    "index": index,
    "name": name,
});

#[derive(Clone, Debug, PartialEq)]
pub struct NakshatraIndexInfo {
    /// 0 = Ashwini … 26 = Revati
    pub index: i32,
    pub name: Text,
}

json_object!(NakshatraIndexInfo {
    "index": index,
    "name": name,
});

#[derive(Clone, Debug, PartialEq)]
pub struct ChandraMasaInfo {
    /// 0 = Chaitra … 11 = Phalguna, in the active system
    pub index: i32,
    pub name: Text,
    /// Leap month: two new moons fall in the same solar month
    pub is_adhika: bool,
    pub system: MasaSystem,
    pub amanta_index: i32,
    pub amanta_name: Text,
    pub purnimanta_index: i32,
    pub purnimanta_name: Text,
}

json_object!(ChandraMasaInfo {
    "index": index,
    "name": name,
    "isAdhika": is_adhika,
    "system": system,
    "amantaIndex": amanta_index,
    "amantaName": amanta_name,
    "purnimantaIndex": purnimanta_index,
    "purnimantaName": purnimanta_name,
});

string_enum! {
    pub enum ChoghadiyaQuality {
        Auspicious = "auspicious",
        Inauspicious = "inauspicious",
        Neutral = "neutral",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct ChoghadiyaSlot {
    pub start: JsDate,
    pub end: JsDate,
    /// 0-6 within the 7-name Choghadiya cycle
    pub index: i32,
    pub name: Text,
    pub quality: ChoghadiyaQuality,
    pub quality_name: Text,
    pub start_local: String,
    pub end_local: String,
}

json_object!(ChoghadiyaSlot {
    "start": start,
    "end": end,
    "index": index,
    "name": name,
    "quality": quality,
    "qualityName": quality_name,
    "startLocal": start_local,
    "endLocal": end_local,
});

#[derive(Clone, Debug, PartialEq)]
pub struct ChoghadiyaInfo {
    /// 8 equal slots from sunrise to sunset
    pub day: Vec<ChoghadiyaSlot>,
    pub night: Vec<ChoghadiyaSlot>,
}

json_object!(ChoghadiyaInfo {
    "day": day,
    "night": night,
});

#[derive(Clone, Debug, PartialEq)]
pub struct DoGhatiSlot {
    pub start: JsDate,
    pub end: JsDate,
    /// 0-29 global slot index: 0-14 daytime (Rudra…Bhaga), 15-29 night (Ishwara…Samirana).
    pub index: i32,
    pub name: Text,
    pub quality: ChoghadiyaQuality,
    pub quality_name: Text,
    pub start_local: String,
    pub end_local: String,
}

json_object!(DoGhatiSlot {
    "start": start,
    "end": end,
    "index": index,
    "name": name,
    "quality": quality,
    "qualityName": quality_name,
    "startLocal": start_local,
    "endLocal": end_local,
});

#[derive(Clone, Debug, PartialEq)]
pub struct DoGhatiInfo {
    pub day: Vec<DoGhatiSlot>,
    pub night: Vec<DoGhatiSlot>,
}

json_object!(DoGhatiInfo {
    "day": day,
    "night": night,
});

#[derive(Clone, Debug, PartialEq)]
pub struct GowriSlot {
    pub start: JsDate,
    pub end: JsDate,
    /// 0-7 within the 8-name Gowri cycle
    pub index: i32,
    pub name: Text,
    pub quality: ChoghadiyaQuality,
    pub quality_name: Text,
    pub start_local: String,
    pub end_local: String,
}

json_object!(GowriSlot {
    "start": start,
    "end": end,
    "index": index,
    "name": name,
    "quality": quality,
    "qualityName": quality_name,
    "startLocal": start_local,
    "endLocal": end_local,
});

#[derive(Clone, Debug, PartialEq)]
pub struct GowriInfo {
    /// 8 equal slots from sunrise to sunset
    pub day: Vec<GowriSlot>,
    pub night: Vec<GowriSlot>,
}

json_object!(GowriInfo {
    "day": day,
    "night": night,
});

#[derive(Clone, Debug, PartialEq)]
pub struct HoraSlot {
    pub start: JsDate,
    pub end: JsDate,
    /// 0-6 in Chaldean order: Sun, Venus, Mercury, Moon, Saturn, Jupiter, Mars
    pub planet_index: i32,
    pub planet: Text,
    pub start_local: String,
    pub end_local: String,
}

json_object!(HoraSlot {
    "start": start,
    "end": end,
    "planetIndex": planet_index,
    "planet": planet,
    "startLocal": start_local,
    "endLocal": end_local,
});

#[derive(Clone, Debug, PartialEq)]
pub struct HoraInfo {
    /// 12 equal horas from sunrise to sunset
    pub day: Vec<HoraSlot>,
    pub night: Vec<HoraSlot>,
}

json_object!(HoraInfo {
    "day": day,
    "night": night,
});

#[derive(Clone, Debug, PartialEq)]
pub struct SamvatInfo {
    /// Increments at Chaitra Shukla Pratipada
    pub vikram_samvat: i32,
    /// Same new-year point, 135 years behind Vikram
    pub shaka_samvat: i32,
    /// 60-year Jovian cycle name
    pub vikram_samvatsara: Text,
    pub shaka_samvatsara: Text,
}

json_object!(SamvatInfo {
    "vikramSamvat": vikram_samvat,
    "shakaSamvat": shaka_samvat,
    "vikramSamvatsara": vikram_samvatsara,
    "shakaSamvatsara": shaka_samvatsara,
});

string_enum! {
    pub enum SpecialYogaType {
        AmritSiddhi = "amrit_siddhi",
        SarvarthaSiddhi = "sarvartha_siddhi",
        RaviPushya = "ravi_pushya",
        GuruPushya = "guru_pushya",
        Dwipushkar = "dwipushkar",
        Tripushkar = "tripushkar",
        Jwalamukhi = "jwalamukhi",
        Aadal = "aadal",
        Vidaal = "vidaal",
        Ravi = "ravi",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct SpecialYogaInfo {
    pub name: Text,
    pub r#type: SpecialYogaType,
}

json_object!(SpecialYogaInfo {
    "name": name,
    "type": r#type,
});

string_enum! {
    pub enum FestivalType {
        Major = "major",
        Minor = "minor",
        Ekadashi = "ekadashi",
        SmartaEkadashi = "smarta_ekadashi",
        VaishnavaEkadashi = "vaishnava_ekadashi",
        Pradosha = "pradosha",
        Sankranti = "sankranti",
        Eclipse = "eclipse",
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct FestivalInfo {
    /// Stable language-independent id; match on this, not the localized `name`.
    pub key: Text,
    pub name: Text,
    pub r#type: FestivalType,
    /// No key in JSON when there is none.
    pub description: Option<Text>,
}

json_object!(FestivalInfo {
    "key": key,
    "name": name,
    "type": r#type,
    "description"? description,
});

string_enum! {
    /// The four principal lunar phases: precise instants, not the ~24 h tithi windows.
    pub enum MoonPhaseName {
        New = "new",
        FirstQuarter = "first_quarter",
        Full = "full",
        LastQuarter = "last_quarter",
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct MoonPhaseEvent {
    pub phase: MoonPhaseName,
    /// UTC instant; only the calendar date it lands on is local.
    pub time: JsDate,
}

json_object!(MoonPhaseEvent {
    "phase": phase,
    "time": time,
});

string_enum! {
    pub enum EclipseKind {
        Solar = "solar",
        Lunar = "lunar",
    }
}

string_enum! {
    pub enum EclipseSubtype {
        Partial = "partial",
        Total = "total",
        Annular = "annular",
        Penumbral = "penumbral",
    }
}

/// An eclipse by itself. [`DailyEclipseInfo`] is one in a day's result, with local times.
#[derive(Clone, Debug, PartialEq)]
pub struct EclipseInfo {
    pub kind: EclipseKind,
    /// Lunar: by umbral magnitude. Solar: as seen from the location, so a total or annular phase
    /// entirely below the horizon reads `Partial`.
    pub subtype: EclipseSubtype,
    pub start: JsDate,
    pub peak: JsDate,
    pub end: JsDate,
    /// Body above the horizon at peak.
    pub visible_from_location: bool,
    /// Fraction of the disc's **area** covered at peak, [0, 1], even when the body is below the
    /// horizon then; umbral, so penumbral lunar reads 0.
    pub obscuration: f64,
    /// Fraction of the **diameter** covered at peak, horizon or not: >1 for a total peak, negative
    /// for a penumbral lunar.
    pub magnitude: f64,
    /// Pre-eclipse impurity window start; null when no sutak applies (penumbral lunar).
    pub sutak_start: Option<JsDate>,
    /// Umbral last contact (moksha); null for penumbral lunar.
    pub sutak_end: Option<JsDate>,
    /// Subtype, kind, obscuration and visibility; a solar eclipse whose peak is below the horizon
    /// is described at the deepest phase seen, at sunrise or sunset.
    pub description: Text,
}

json_object!(EclipseInfo {
    "kind": kind,
    "subtype": subtype,
    "start": start,
    "peak": peak,
    "end": end,
    "visibleFromLocation": visible_from_location,
    "obscuration": obscuration,
    "magnitude": magnitude,
    "sutakStart": sutak_start,
    "sutakEnd": sutak_end,
    "description": description,
});

/// [`EclipseInfo`] with the times in the result's timezone.
#[derive(Clone, Debug, PartialEq)]
pub struct DailyEclipseInfo {
    pub kind: EclipseKind,
    /// Lunar: by umbral magnitude. Solar: as seen from the location, so a total or annular phase
    /// entirely below the horizon reads `Partial`.
    pub subtype: EclipseSubtype,
    pub start: JsDate,
    pub peak: JsDate,
    pub end: JsDate,
    pub start_local: String,
    pub peak_local: String,
    pub end_local: String,
    /// Body above the horizon at peak.
    pub visible_from_location: bool,
    /// Fraction of the disc's **area** covered at peak, [0, 1], even when the body is below the
    /// horizon then; umbral, so penumbral lunar reads 0.
    pub obscuration: f64,
    /// Fraction of the **diameter** covered at peak, horizon or not: >1 for a total peak, negative
    /// for a penumbral lunar.
    pub magnitude: f64,
    /// Pre-eclipse impurity window start; null when no sutak applies (penumbral lunar).
    pub sutak_start: Option<JsDate>,
    /// Umbral last contact (moksha); null for penumbral lunar.
    pub sutak_end: Option<JsDate>,
    pub sutak_start_local: Option<String>,
    pub sutak_end_local: Option<String>,
    /// Subtype, kind, obscuration and visibility; a solar eclipse whose peak is below the horizon
    /// is described at the deepest phase seen, at sunrise or sunset.
    pub description: Text,
}

json_object!(DailyEclipseInfo {
    "kind": kind,
    "subtype": subtype,
    "start": start,
    "peak": peak,
    "end": end,
    "startLocal": start_local,
    "peakLocal": peak_local,
    "endLocal": end_local,
    "visibleFromLocation": visible_from_location,
    "obscuration": obscuration,
    "magnitude": magnitude,
    "sutakStart": sutak_start,
    "sutakEnd": sutak_end,
    "sutakStartLocal": sutak_start_local,
    "sutakEndLocal": sutak_end_local,
    "description": description,
});

string_enum! {
    pub enum BhadraLocation {
        Earth = "earth",
        Heaven = "heaven",
        Paatal = "paatal",
    }
}

/// The vasa follows the Moon's rashi, so a rashi transition splits the Bhadra window.
#[derive(Clone, Debug, PartialEq)]
pub struct BhadraVasaSegment {
    pub start: JsDate,
    pub end: JsDate,
    pub location: BhadraLocation,
    pub location_name: Text,
    pub start_local: String,
    pub end_local: String,
}

json_object!(BhadraVasaSegment {
    "start": start,
    "end": end,
    "location": location,
    "locationName": location_name,
    "startLocal": start_local,
    "endLocal": end_local,
});

#[derive(Clone, Debug, PartialEq)]
pub struct BhadraInfo {
    pub start: JsDate,
    pub end: JsDate,
    pub start_local: String,
    pub end_local: String,
    /// Keyed on the Moon's rashi **at the window's start**; `vasa` has the breakdown.
    pub location: BhadraLocation,
    pub location_name: Text,
    /// One segment per Moon rashi the window spans, in time order, tiling [start, end].
    pub vasa: Vec<BhadraVasaSegment>,
    pub is_active: bool,
}

json_object!(BhadraInfo {
    "start": start,
    "end": end,
    "startLocal": start_local,
    "endLocal": end_local,
    "location": location,
    "locationName": location_name,
    "vasa": vasa,
    "isActive": is_active,
});

string_enum! {
    pub enum GandaMulaSeverity {
        Mild = "mild",
        Severe = "severe",
    }
}

/// Ashwini (0), Ashlesha (8), Magha (9), Jyeshtha (17), Mula (18), Revati (26), per
/// Muhurta-chintamani / BPHS. Mula and Jyeshtha, spanning the Vrischika/Dhanus boundary, are severe.
#[derive(Clone, Debug, PartialEq)]
pub enum GandaMulaInfo {
    /// In JSON only `"active": false`.
    Inactive,
    Active {
        nakshatra_name: Text,
        severity: GandaMulaSeverity,
    },
}

impl WriteJson for GandaMulaInfo {
    fn write_json(&self, out: &mut JsonWriter) {
        out.begin_object();
        out.key("active");
        match self {
            GandaMulaInfo::Inactive => out.boolean(false),
            GandaMulaInfo::Active {
                nakshatra_name,
                severity,
            } => {
                out.boolean(true);
                out.key("nakshatraName");
                nakshatra_name.write_json(out);
                out.key("severity");
                severity.write_json(out);
            }
        }
        out.end_object();
    }
}

string_enum! {
    /// `Samanya` covers a spell begun on a Wednesday or Thursday, which carries no affliction.
    pub enum PanchakaType {
        Roga = "roga",
        Raja = "raja",
        Agni = "agni",
        Chora = "chora",
        Mrityu = "mrityu",
        Samanya = "samanya",
    }
}

/// Moon from Dhanishtha 3rd pada through Revati; the type is fixed by the weekday the spell *began* on
/// and holds for the whole spell.
#[derive(Clone, Debug, PartialEq)]
pub enum PanchakaInfo {
    /// In JSON only `"active": false`.
    Inactive,
    Active {
        r#type: PanchakaType,
        name: Text,
        is_dosha: bool,
        /// 0 = Sunday; the vara that fixed the type.
        onset_vara: i32,
    },
}

impl WriteJson for PanchakaInfo {
    fn write_json(&self, out: &mut JsonWriter) {
        out.begin_object();
        out.key("active");
        match self {
            PanchakaInfo::Inactive => out.boolean(false),
            PanchakaInfo::Active {
                r#type,
                name,
                is_dosha,
                onset_vara,
            } => {
                out.boolean(true);
                out.key("type");
                r#type.write_json(out);
                out.key("name");
                name.write_json(out);
                out.key("isDosha");
                is_dosha.write_json(out);
                out.key("onsetVara");
                onset_vara.write_json(out);
            }
        }
        out.end_object();
    }
}

/// The 28-name vara × nakshatra cycle, per Muhurta-chintamani Ch. 4.
#[derive(Clone, Debug, PartialEq)]
pub struct AnandadiYogaInfo {
    /// 0 = Ananda … 27 = Vardhamana.
    pub index: i32,
    pub name: Text,
    pub quality: ChoghadiyaQuality,
}

json_object!(AnandadiYogaInfo {
    "index": index,
    "name": name,
    "quality": quality,
});
