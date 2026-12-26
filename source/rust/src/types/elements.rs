use super::{JsDate, MasaSystem, Text};
use crate::json_writer::{json_object, JsonWriter, WriteJson};

/// `start_local` / `end_local` are offset-carrying ISO 8601 in the result's timezone.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct TimePeriod {
    /// The UTC start instant.
    pub start: JsDate,
    /// The UTC end instant.
    pub end: JsDate,
    /// Start in the result's timezone as ISO 8601 with an explicit offset, for example
    /// "2026-09-11T06:12:34.000+05:30".
    pub start_local: String,
    /// End in the result's timezone as ISO 8601 with an explicit offset, in the same form as
    /// `start_local`.
    pub end_local: String,
}

json_object!(TimePeriod {
    "start": start,
    "end": end,
    "startLocal": start_local,
    "endLocal": end_local,
});

string_enum! {
    /// A half of the Hindu day, the span a `DurMuhurtaPeriod` is measured within.
    pub enum DayNightSegment {
        /// The half from sunrise to sunset.
        Day = "day",
        /// The half from sunset to the next sunrise.
        Night = "night",
    }
}

/// `segment` names the half the ordinal counts in (15 each). Only Tuesday's second window is a
/// night one.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct DurMuhurtaPeriod {
    /// The window start instant.
    pub start: JsDate,
    /// The window end instant, one fifteenth of the `segment` half after `start`.
    pub end: JsDate,
    /// Start as ISO 8601 with an explicit offset in the result's timezone.
    pub start_local: String,
    /// End as ISO 8601 with an explicit offset in the result's timezone.
    pub end_local: String,
    /// The half of the day the window's muhurta is counted in.
    pub segment: DayNightSegment,
}

json_object!(DurMuhurtaPeriod {
    "start": start,
    "end": end,
    "startLocal": start_local,
    "endLocal": end_local,
    "segment": segment,
});

/// The tithi at one instant, computed from the sidereal Moon minus Sun elongation in 12 degree
/// steps.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct TithiInfo {
    /// 0 to 29 over the lunar month: 0 = Shukla Pratipada, 14 = Purnima, 15 = Krishna Pratipada, 29
    /// = Amavasya.
    pub index: i32,
    /// The localized tithi name with its paksha, for example "Shukla Dwitiya"; Purnima and Amavasya
    /// carry no paksha prefix.
    pub name: Text,
    /// The localized half-month name: Shukla for `index` 0 to 14, Krishna for `index` 15 to 29.
    pub paksha: Text,
    /// The 1-based tithi within its paksha, 1 to 15: `index` + 1 in Shukla, `index` minus 14 in
    /// Krishna.
    pub number: i32,
    /// The elapsed fraction of the tithi's 12 degrees, 0 to 100, rounded to two decimals.
    pub completion_percentage: f64,
    /// When the tithi ends; `None` when end times were not asked for.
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

/// The nakshatra of a sidereal longitude, the ecliptic split into 27 equal arcs of 13 degrees 20
/// minutes.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct NakshatraInfo {
    /// 0 = Ashwini to 26 = Revati.
    pub index: i32,
    /// The localized nakshatra name.
    pub name: Text,
    /// The 1-based quarter of the nakshatra, 1 to 4, each 3 degrees 20 minutes wide.
    pub pada: i32,
    /// The longitude past the nakshatra's start, 0 to 13.3333 degrees, rounded to four decimals.
    pub degrees_in_nakshatra: f64,
    /// The elapsed fraction of the nakshatra, 0 to 100, rounded to two decimals.
    pub completion_percentage: f64,
    /// When the Moon leaves the nakshatra; `None` when end times were not asked for.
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

/// The nitya yoga at one instant, computed from the sum of the sidereal Sun and Moon longitudes in
/// 27 equal steps. `Session::instant_panchang` returns it in its angas; the daily result uses
/// `DailyYogaInfo`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct YogaInfo {
    /// 0 = Vishkambha to 26 = Vaidhriti.
    pub index: i32,
    /// The localized yoga name.
    pub name: Text,
    /// The elapsed fraction of the yoga, 0 to 100, rounded to two decimals.
    pub completion_percentage: f64,
    /// When the yoga ends; `None` when end times were not asked for.
    pub end_time: Option<JsDate>,
}

json_object!(YogaInfo {
    "index": index,
    "name": name,
    "completionPercentage": completion_percentage,
    "endTime": end_time,
});

string_enum! {
    /// Whether a karana is one of the four fixed ones or of the seven that repeat.
    pub enum KaranaType {
        /// Karana index 0 (Kimstughna) and 57 to 59 (Shakuni, Chatushpada, Naga).
        Fixed = "fixed",
        /// Karana index 1 to 56, the seven names Bava to Vishti repeated eight times.
        Movable = "movable",
    }
}

/// The karana (half tithi) at one instant, computed from the sidereal Moon minus Sun elongation in
/// 6 degree steps. `Session::instant_panchang` returns it in its angas; the daily result uses
/// `DailyKaranaInfo`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct KaranaInfo {
    /// 0 to 59 over the lunar month. 0 and 57 to 59 are the fixed karanas; 1 to 56 cycle Bava,
    /// Balava, Kaulava, Taitila, Gara, Vanija, Vishti.
    pub index: i32,
    /// The localized karana name.
    pub name: Text,
    /// `KaranaType::Fixed` or `KaranaType::Movable`, decided by `index` alone.
    pub r#type: KaranaType,
    /// The elapsed fraction of the karana's 6 degrees, 0 to 100, rounded to two decimals.
    pub completion_percentage: f64,
    /// When the karana ends; `None` when end times were not asked for.
    pub end_time: Option<JsDate>,
}

json_object!(KaranaInfo {
    "index": index,
    "name": name,
    "type": r#type,
    "completionPercentage": completion_percentage,
    "endTime": end_time,
});

/// The weekday of a panchang day. The day begins at sunrise, so `index` is the local weekday of
/// that sunrise, not of the civil date. Both `Session::daily_panchang` and
/// `Session::instant_panchang` return it in their angas.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct VaraInfo {
    /// 0 = Sunday to 6 = Saturday.
    pub index: i32,
    /// The localized weekday name, for example "Raviwara".
    pub name: Text,
    /// The localized short form, for example "Ravi".
    pub short_name: Text,
    /// The English weekday name, "Sunday" to "Saturday", whatever the language option.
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
#[non_exhaustive]
pub struct DailyTithiInfo {
    /// The tithi within the lunar month, 0 = Shukla Pratipada through 14 = Purnima and 15 = Krishna
    /// Pratipada through 29 = Amavasya, from the Moon minus Sun elongation in 12 degree steps.
    pub index: i32,
    /// The tithi name for `index` in the requested language.
    pub name: Text,
    /// The localized paksha name: Shukla when `index` is below 15, Krishna otherwise.
    pub paksha: Text,
    /// The tithi within its paksha, 1 to 15: `index`+1 in Shukla and `index`-14 in Krishna, so both
    /// Purnima and Amavasya are 15.
    pub number: i32,
    /// How much of the tithi had elapsed when the segment was sampled, 0 to 100 rounded to two
    /// decimals: at sunrise for the first entry, at the segment's start for later ones.
    pub completion_percentage: f64,
    /// When the tithi ends, clamped to next sunrise for the last segment so the segments tile the
    /// Hindu day. `None` when `compute_end_times` is false.
    pub end_time: Option<JsDate>,
    /// When the tithi began: the true boundary instant for the first entry, however far before
    /// sunrise, and the previous segment's end for later ones. `None` when `compute_end_times` is
    /// false.
    pub start_time: Option<JsDate>,
    /// True only for the first entry, the tithi current at sunrise.
    pub is_active_at_sunrise: bool,
    /// `start_time` as ISO 8601 with the result timezone's offset; `None` exactly when `start_time`
    /// is `None`.
    pub start_time_local: Option<String>,
    /// `end_time` as ISO 8601 with the result timezone's offset; `None` exactly when `end_time` is
    /// `None`.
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
#[non_exhaustive]
pub struct DailyNakshatraInfo {
    /// The nakshatra the Moon is in, 0 = Ashwini through 26 = Revati, each spanning 360/27 degrees
    /// of sidereal longitude.
    pub index: i32,
    /// The nakshatra name for `index` in the requested language.
    pub name: Text,
    /// The quarter of the nakshatra the Moon is in, 1 to 4.
    pub pada: i32,
    /// How far the Moon has travelled into the nakshatra, 0 to 13.3333 degrees, rounded to four
    /// decimals.
    pub degrees_in_nakshatra: f64,
    /// How much of the nakshatra had elapsed when the segment was sampled, 0 to 100 rounded to two
    /// decimals: at sunrise for the first entry, at the segment's start for later ones.
    pub completion_percentage: f64,
    /// When the nakshatra ends, clamped to next sunrise for the last segment. `None` when
    /// `compute_end_times` is false.
    pub end_time: Option<JsDate>,
    /// When the nakshatra began: the true boundary instant for the first entry, however far before
    /// sunrise, and the previous segment's end for later ones. `None` when `compute_end_times` is
    /// false.
    pub start_time: Option<JsDate>,
    /// True only for the first entry, the nakshatra current at sunrise.
    pub is_active_at_sunrise: bool,
    /// `start_time` as ISO 8601 with the result timezone's offset; `None` exactly when `start_time`
    /// is `None`.
    pub start_time_local: Option<String>,
    /// `end_time` as ISO 8601 with the result timezone's offset; `None` exactly when `end_time` is
    /// `None`.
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
#[non_exhaustive]
pub struct DailyYogaInfo {
    /// The yoga, 0 = Vishkambha through 26 = Vaidhriti, from the sum of the Sun's and Moon's
    /// sidereal longitudes in 360/27 degree steps.
    pub index: i32,
    /// The yoga name for `index` in the requested language.
    pub name: Text,
    /// How much of the yoga had elapsed when the segment was sampled, 0 to 100 rounded to two
    /// decimals: at sunrise for the first entry, at the segment's start for later ones.
    pub completion_percentage: f64,
    /// When the yoga ends, clamped to next sunrise for the last segment. `None` when
    /// `compute_end_times` is false.
    pub end_time: Option<JsDate>,
    /// When the yoga began: the true boundary instant for the first entry, however far before
    /// sunrise, and the previous segment's end for later ones. `None` when `compute_end_times` is
    /// false.
    pub start_time: Option<JsDate>,
    /// True only for the first entry, the yoga current at sunrise.
    pub is_active_at_sunrise: bool,
    /// `start_time` as ISO 8601 with the result timezone's offset; `None` exactly when `start_time`
    /// is `None`.
    pub start_time_local: Option<String>,
    /// `end_time` as ISO 8601 with the result timezone's offset; `None` exactly when `end_time` is
    /// `None`.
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
#[non_exhaustive]
pub struct DailyKaranaInfo {
    /// The karana within the lunar month, 0 to 59, from the Moon minus Sun elongation in 6 degree
    /// steps (two per tithi).
    pub index: i32,
    /// The karana name for `index` in the requested language.
    pub name: Text,
    /// `KaranaType::Fixed` for `index` 0 and 57 to 59, the four fixed karanas at the month's ends,
    /// and `KaranaType::Movable` otherwise.
    pub r#type: KaranaType,
    /// How much of the karana had elapsed when the segment was sampled, 0 to 100 rounded to two
    /// decimals: at sunrise for the first entry, at the segment's start for later ones.
    pub completion_percentage: f64,
    /// When the karana ends, clamped to next sunrise for the last segment. `None` when
    /// `compute_end_times` is false.
    pub end_time: Option<JsDate>,
    /// When the karana began: the true boundary instant for the first entry, however far before
    /// sunrise, and the previous segment's end for later ones. `None` when `compute_end_times` is
    /// false.
    pub start_time: Option<JsDate>,
    /// True only for the first entry, the karana current at sunrise.
    pub is_active_at_sunrise: bool,
    /// `start_time` as ISO 8601 with the result timezone's offset; `None` exactly when `start_time`
    /// is `None`.
    pub start_time_local: Option<String>,
    /// `end_time` as ISO 8601 with the result timezone's offset; `None` exactly when `end_time` is
    /// `None`.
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

/// A sidereal zodiac sign with its localized name: the Moon's rashi in the panchang results, and
/// the sign of each graha, lagna, bhava and divisional position in birth charts.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct RashiInfo {
    /// 0 = Mesha … 11 = Meena
    pub index: i32,
    /// The localized rashi name.
    pub name: Text,
}

json_object!(RashiInfo {
    "index": index,
    "name": name,
});

/// A nakshatra identified by index and localized name only, without pada or progress. The panchang
/// results use it for the Sun's nakshatra.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct NakshatraIndexInfo {
    /// 0 = Ashwini … 26 = Revati
    pub index: i32,
    /// The localized nakshatra name.
    pub name: Text,
}

json_object!(NakshatraIndexInfo {
    "index": index,
    "name": name,
});

/// The lunar month at one instant. Index and `name` follow the `MasaSystem` in `system`; the
/// `MasaSystem::Amanta` and `MasaSystem::Purnimanta` readings are both always filled.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct ChandraMasaInfo {
    /// 0 = Chaitra … 11 = Phalguna, in the active system
    pub index: i32,
    /// The localized month name, prefixed with the localized "Adhika" when `is_adhika` is true.
    pub name: Text,
    /// Leap month: two new moons fall in the same solar month
    pub is_adhika: bool,
    /// The `MasaSystem` that `index` and `name` follow, `MasaSystem::Purnimanta` unless the options
    /// asked for `MasaSystem::Amanta`.
    pub system: MasaSystem,
    /// The month by new-moon-to-new-moon reckoning, 0 = Chaitra: the rashi of the Sun at the
    /// previous new moon, plus one.
    pub amanta_index: i32,
    /// The localized name for `amanta_index`.
    pub amanta_name: Text,
    /// The month by full-moon-to-full-moon reckoning, 0 = Chaitra: `amanta_index` plus one during
    /// Krishna paksha of a non-adhika month, otherwise equal to `amanta_index`.
    pub purnimanta_index: i32,
    /// The localized name for `purnimanta_index`.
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
    /// The auspiciousness label the engine attaches to a choghadiya, Gowri, Do Ghati or Anandadi
    /// yoga slot.
    pub enum ChoghadiyaQuality {
        /// A favourable slot.
        Auspicious = "auspicious",
        /// An unfavourable slot.
        Inauspicious = "inauspicious",
        /// A slot that is neither favourable nor unfavourable.
        Neutral = "neutral",
    }
}

/// One choghadiya period of a day or night, with UTC instants and local strings. The daily panchang
/// result holds them in `periods.choghadiya`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct ChoghadiyaSlot {
    /// The UTC start instant.
    pub start: JsDate,
    /// The UTC end instant.
    pub end: JsDate,
    /// 0-6 within the 7-name Choghadiya cycle
    pub index: i32,
    /// The localized name for `index`.
    pub name: Text,
    /// Fixed by `index`: Labh, Amrit and Shubh are auspicious, Char is neutral, Udveg, Kaal and Rog
    /// are inauspicious.
    pub quality: ChoghadiyaQuality,
    /// The localized label for `quality`.
    pub quality_name: Text,
    /// Start in the result's timezone as ISO 8601 with an explicit offset.
    pub start_local: String,
    /// End in the result's timezone as ISO 8601 with an explicit offset.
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

/// The day's choghadiya table: eight equal slots from sunrise to sunset and eight from sunset to
/// the next sunrise. The daily panchang result carries it in periods.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct ChoghadiyaInfo {
    /// 8 equal slots from sunrise to sunset
    pub day: Vec<ChoghadiyaSlot>,
    /// The eight equal slots from sunset to the next sunrise.
    pub night: Vec<ChoghadiyaSlot>,
}

json_object!(ChoghadiyaInfo {
    "day": day,
    "night": night,
});

/// One of the fifteen equal Do Ghati Muhurta slots of a day or night half, as carried in
/// `DoGhatiInfo` under `muhurtas.do_ghati` of the daily panchang result `Session::daily_panchang`
/// returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct DoGhatiSlot {
    /// The slot start instant.
    pub start: JsDate,
    /// The slot end instant; the fifteenth slot ends exactly at sunset (day) or the next sunrise
    /// (night).
    pub end: JsDate,
    /// 0-29 global slot index: 0-14 daytime (Rudra…Bhaga), 15-29 night (Ishwara…Samirana).
    pub index: i32,
    /// The deity name for `index` in the requested language.
    pub name: Text,
    /// The fixed quality of the name: `ChoghadiyaQuality::Auspicious` or
    /// `ChoghadiyaQuality::Inauspicious`, never `ChoghadiyaQuality::Neutral`.
    pub quality: ChoghadiyaQuality,
    /// Quality rendered in the requested language.
    pub quality_name: Text,
    /// Start as ISO 8601 with an explicit offset in the result's timezone.
    pub start_local: String,
    /// End as ISO 8601 with an explicit offset in the result's timezone.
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

/// The Do Ghati Muhurta table of one day, thirty slots split into the day and night halves, under
/// `muhurtas.do_ghati` of the daily panchang result `Session::daily_panchang` returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct DoGhatiInfo {
    /// The fifteen equal slots from sunrise to sunset, in time order, with index 0 to 14.
    pub day: Vec<DoGhatiSlot>,
    /// The fifteen equal slots from sunset to the next sunrise, in time order, with index 15 to 29.
    pub night: Vec<DoGhatiSlot>,
}

json_object!(DoGhatiInfo {
    "day": day,
    "night": night,
});

/// One of the eight equal Gowri Panchangam (Nalla Neram) slots of a day or night half, as carried
/// in `GowriInfo` under `periods.gowri` of the daily panchang result `Session::daily_panchang`
/// returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct GowriSlot {
    /// The slot start instant.
    pub start: JsDate,
    /// The slot end instant; the eighth slot ends exactly at sunset (day) or the next sunrise
    /// (night).
    pub end: JsDate,
    /// 0-7 within the 8-name Gowri cycle
    pub index: i32,
    /// The Gowri name for `index` in the requested language.
    pub name: Text,
    /// The fixed quality of the name: `ChoghadiyaQuality::Auspicious` or
    /// `ChoghadiyaQuality::Inauspicious`, never `ChoghadiyaQuality::Neutral`.
    pub quality: ChoghadiyaQuality,
    /// Quality rendered in the requested language.
    pub quality_name: Text,
    /// Start as ISO 8601 with an explicit offset in the result's timezone.
    pub start_local: String,
    /// End as ISO 8601 with an explicit offset in the result's timezone.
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

/// The Gowri Panchangam of one day, sixteen slots split into the day and night halves, under
/// `periods.gowri` of the daily panchang result `Session::daily_panchang` returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct GowriInfo {
    /// 8 equal slots from sunrise to sunset
    pub day: Vec<GowriSlot>,
    /// The eight equal slots from sunset to the next sunrise, in time order.
    pub night: Vec<GowriSlot>,
}

json_object!(GowriInfo {
    "day": day,
    "night": night,
});

/// One planetary hour of a day or night, with UTC instants and local strings. The daily panchang
/// result holds them in `periods.hora`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct HoraSlot {
    /// The UTC start instant.
    pub start: JsDate,
    /// The UTC end instant.
    pub end: JsDate,
    /// 0-6 in Chaldean order: Sun, Venus, Mercury, Moon, Saturn, Jupiter, Mars
    pub planet_index: i32,
    /// The localized graha name for `planet_index`.
    pub planet: Text,
    /// Start in the result's timezone as ISO 8601 with an explicit offset.
    pub start_local: String,
    /// End in the result's timezone as ISO 8601 with an explicit offset.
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

/// The day's planetary hours: twelve equal horas from sunrise to sunset and twelve from sunset to
/// the next sunrise, each ruled by a graha in Chaldean order.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct HoraInfo {
    /// 12 equal horas from sunrise to sunset
    pub day: Vec<HoraSlot>,
    /// The twelve equal horas from sunset to the next sunrise, continuing the Chaldean sequence
    /// from the day's twelfth.
    pub night: Vec<HoraSlot>,
}

json_object!(HoraInfo {
    "day": day,
    "night": night,
});

/// The Vikram and Shaka year numbers and their samvatsara names at one instant. Both eras turn over
/// at the year's Chaitra new moon, the new moon at which the sidereal Sun is in Meena.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct SamvatInfo {
    /// Increments at Chaitra Shukla Pratipada
    pub vikram_samvat: i32,
    /// Same new-year point, 135 years behind Vikram
    pub shaka_samvat: i32,
    /// 60-year Jovian cycle name
    pub vikram_samvatsara: Text,
    /// The samvatsara name by the Shaka count, which is offset from the Vikram count, so the two
    /// names differ.
    pub shaka_samvatsara: Text,
}

json_object!(SamvatInfo {
    "vikramSamvat": vikram_samvat,
    "shakaSamvat": shaka_samvat,
    "vikramSamvatsara": vikram_samvatsara,
    "shakaSamvatsara": shaka_samvatsara,
});

string_enum! {
    /// A yoga of the weekday, the nakshatra, the tithi, or the Moon's distance from the Sun in
    /// nakshatras.
    pub enum SpecialYogaType {
        /// The weekday paired with its own nakshatra: Sunday with Hasta, Monday Mrigashira, Tuesday
        /// Ashwini, Wednesday Anuradha, Thursday Pushya, Friday Revati, Saturday Rohini.
        AmritSiddhi = "amrit_siddhi",
        /// A weekday paired with one of its Sarvartha Siddhi nakshatras (three to seven per
        /// weekday).
        SarvarthaSiddhi = "sarvartha_siddhi",
        /// A Sunday with the Moon in Pushya.
        RaviPushya = "ravi_pushya",
        /// A Thursday with the Moon in Pushya.
        GuruPushya = "guru_pushya",
        /// A Sunday, Tuesday or Saturday on a Bhadra tithi (Dwitiya, Saptami or Dwadashi of either
        /// paksha) with the Moon in Mrigashira, Chitra or Dhanishtha.
        Dwipushkar = "dwipushkar",
        /// A Sunday, Tuesday or Saturday on a Bhadra tithi (Dwitiya, Saptami or Dwadashi of either
        /// paksha) with the Moon in Krittika, Punarvasu, Uttara Phalguni, Vishakha, Uttara Ashadha
        /// or Purva Bhadrapada.
        Tripushkar = "tripushkar",
        /// An inauspicious tithi and nakshatra pairing: Pratipada with Mula, Panchami with Bharani,
        /// Ashtami with Krittika, Navami with Rohini, Dashami with Ashlesha.
        Jwalamukhi = "jwalamukhi",
        /// Fixed by the Moon's nakshatra counted from the Sun's in the 28-star scheme that includes
        /// Abhijit.
        Aadal = "aadal",
        /// Fixed by the Moon's nakshatra counted from the Sun's in the 28-star scheme that includes
        /// Abhijit.
        Vidaal = "vidaal",
        /// Fixed by the Moon's nakshatra counted from the Sun's in the 27-star scheme.
        Ravi = "ravi",
    }
}

/// One special yoga in force.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct SpecialYogaInfo {
    /// The name of the yoga in the requested language.
    pub name: Text,
    /// The language-independent key; match on it, not on `name`.
    pub r#type: SpecialYogaType,
}

json_object!(SpecialYogaInfo {
    "name": name,
    "type": r#type,
});

string_enum! {
    /// The kind of a festival.
    pub enum FestivalType {
        /// A principal festival.
        Major = "major",
        /// A lesser or monthly observance, for example masik_shivaratri, vinayaka_chaturthi and
        /// masik_karthigai.
        Minor = "minor",
        /// The general Ekadashi entry, key ekadashi; description names the specific Ekadashi.
        Ekadashi = "ekadashi",
        /// The Smarta Ekadashi observance day, key smarta_ekadashi.
        SmartaEkadashi = "smarta_ekadashi",
        /// The Vaishnava Ekadashi observance day, key vaishnava_ekadashi.
        VaishnavaEkadashi = "vaishnava_ekadashi",
        /// A Pradosha day, key pradosha; description names the weekday variant.
        Pradosha = "pradosha",
        /// The Sun's entry into a rashi (key sankranti, description names the rashi) and the
        /// regional new-year days tied to it, such as baisakhi, vishu and pohela_boishakh.
        Sankranti = "sankranti",
        /// The eclipse entry (key surya_grahan or chandra_grahan) that the daily panchang prepends
        /// to festivals when an eclipse falls in the Hindu day.
        Eclipse = "eclipse",
    }
}

/// One entry of a panchang result's festivals list.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct FestivalInfo {
    /// Stable language-independent id; match on this, not the localized `name`.
    pub key: Text,
    /// The display name for `key` in the requested language.
    pub name: Text,
    /// The entry's classification.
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
        /// The new moon, elongation 0 degrees.
        New = "new",
        /// Elongation 90 degrees.
        FirstQuarter = "first_quarter",
        /// The full moon, elongation 180 degrees.
        Full = "full",
        /// Elongation 270 degrees.
        LastQuarter = "last_quarter",
    }
}

/// One principal phase, as `Session::moon_phases_in_range` and `Session::moon_phases_for_year`
/// return them, in time order.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct MoonPhaseEvent {
    /// Which of the four principal phases this instant is.
    pub phase: MoonPhaseName,
    /// UTC instant; only the calendar date it lands on is local.
    pub time: JsDate,
}

json_object!(MoonPhaseEvent {
    "phase": phase,
    "time": time,
});

string_enum! {
    /// Which body is eclipsed.
    pub enum EclipseKind {
        /// A solar eclipse, the Moon covering the Sun.
        Solar = "solar",
        /// A lunar eclipse, the Moon entering Earth's shadow.
        Lunar = "lunar",
    }
}

string_enum! {
    /// The kind of an eclipse. Annular is only for a solar one and penumbral only for a lunar one.
    pub enum EclipseSubtype {
        /// Part of the disc: umbral magnitude between 0 and 1 for a lunar eclipse; for a solar one,
        /// the Moon never covers or rings the Sun while the Sun is up at the location.
        Partial = "partial",
        /// The whole disc: a lunar eclipse is total when its umbral magnitude reaches 1, a solar
        /// one when the Moon's disc is at least as large as the Sun's and the local separation at
        /// the deepest phase seen with the Sun up falls inside the difference of the two
        /// semidiameters.
        Total = "total",
        /// A solar eclipse where the Moon sits inside the Sun's disc and leaves a ring; solar only.
        Annular = "annular",
        /// A lunar eclipse that touches only Earth's penumbra: umbral magnitude at or below 0, and
        /// no sutak.
        Penumbral = "penumbral",
    }
}

/// An eclipse by itself. [`DailyEclipseInfo`] is one in a day's result, with local times.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct EclipseInfo {
    /// `EclipseKind::Solar` or `EclipseKind::Lunar`.
    pub kind: EclipseKind,
    /// Lunar: by umbral magnitude. Solar: as seen from the location, so a total or annular phase
    /// entirely below the horizon reads `Partial`.
    pub subtype: EclipseSubtype,
    /// First contact: the local partial phase begins for a solar eclipse, the penumbral phase for a
    /// lunar one.
    pub start: JsDate,
    /// Greatest eclipse: least apparent separation, topocentric for solar, geocentric for lunar.
    pub peak: JsDate,
    /// Last contact: the local partial phase ends for a solar eclipse, the penumbral phase for a
    /// lunar one.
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

/// The longitudes an eclipse of a day is looked for with, when the caller already has them. A search
/// starts only where they pass a new or a full moon.
#[derive(Clone, Copy)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct SyzygyLongitudes<'a> {
    /// The Moon's tropical longitude at an instant, in degrees.
    pub tropical_moon: &'a dyn Fn(JsDate) -> f64,
    /// The Sun's tropical longitude at an instant, in degrees.
    pub tropical_sun: &'a dyn Fn(JsDate) -> f64,
}

/// [`EclipseInfo`] with the times in the result's timezone.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct DailyEclipseInfo {
    /// Solar or lunar.
    pub kind: EclipseKind,
    /// Lunar: by umbral magnitude. Solar: as seen from the location, so a total or annular phase
    /// entirely below the horizon reads `Partial`.
    pub subtype: EclipseSubtype,
    /// First contact: where the partial phase begins as seen from the location for a solar eclipse,
    /// penumbral first contact for a lunar one.
    pub start: JsDate,
    /// The instant of greatest eclipse, the least separation of the discs, as seen from the
    /// location for a solar eclipse.
    pub peak: JsDate,
    /// Last contact: where the partial phase ends as seen from the location for a solar eclipse,
    /// penumbral last contact for a lunar one.
    pub end: JsDate,
    /// Start as ISO 8601 with the result timezone's offset.
    pub start_local: String,
    /// Peak as ISO 8601 with the result timezone's offset.
    pub peak_local: String,
    /// End as ISO 8601 with the result timezone's offset.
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
    /// `sutak_start` as ISO 8601 with the result timezone's offset; `None` exactly when
    /// `sutak_start` is `None`.
    pub sutak_start_local: Option<String>,
    /// `sutak_end` as ISO 8601 with the result timezone's offset; `None` exactly when `sutak_end`
    /// is `None`.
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
    /// The loka (vasa) a Bhadra, the Vishti karana, is reckoned to occupy, fixed by the Moon's
    /// rashi: heaven in Mesha, Vrishabha, Mithuna and Vrischika; earth in Karka, Simha, Kumbha and
    /// Meena; paatal in Kanya, Tula, Dhanu and Makara.
    pub enum BhadraLocation {
        /// The vasa while the Moon is in Karka, Simha, Kumbha or Meena.
        Earth = "earth",
        /// The vasa while the Moon is in Mesha, Vrishabha, Mithuna or Vrischika.
        Heaven = "heaven",
        /// The vasa while the Moon is in Kanya, Tula, Dhanu or Makara.
        Paatal = "paatal",
    }
}

/// The vasa follows the Moon's rashi, so a rashi transition splits the Bhadra window.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct BhadraVasaSegment {
    /// The segment start instant.
    pub start: JsDate,
    /// The segment end instant: the Moon's entry into the next rashi, or the Bhadra end for the
    /// last segment.
    pub end: JsDate,
    /// The vasa for the Moon's rashi during the segment.
    pub location: BhadraLocation,
    /// Location rendered in the requested language.
    pub location_name: Text,
    /// Start as ISO 8601 with an explicit offset in the result's timezone.
    pub start_local: String,
    /// End as ISO 8601 with an explicit offset in the result's timezone.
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

/// The Bhadra window of a day: the span of the Vishti karana that is running at sunrise or begins
/// before the next sunrise, with the vasa the Moon's rashi gives it.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct BhadraInfo {
    /// The Vishti karana start instant; it is not clamped to the day and can fall before sunrise.
    pub start: JsDate,
    /// The Vishti karana end instant; it is not clamped to the day and can fall after the next
    /// sunrise.
    pub end: JsDate,
    /// Start as ISO 8601 with an explicit offset in the result's timezone.
    pub start_local: String,
    /// End as ISO 8601 with an explicit offset in the result's timezone.
    pub end_local: String,
    /// Keyed on the Moon's rashi **at the window's start**; `vasa` has the breakdown.
    pub location: BhadraLocation,
    /// Location rendered in the requested language.
    pub location_name: Text,
    /// One segment per Moon rashi the window spans, in time order, tiling [start, end].
    pub vasa: Vec<BhadraVasaSegment>,
    /// True when the Vishti karana is already running at sunrise.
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
    /// Grades a Ganda Mula nakshatra. Ashwini, Ashlesha, Magha and Revati are mild; Jyeshtha and
    /// Mula are severe.
    pub enum GandaMulaSeverity {
        /// Ashwini, Ashlesha, Magha and Revati.
        Mild = "mild",
        /// Jyeshtha and Mula.
        Severe = "severe",
    }
}

/// Ashwini (0), Ashlesha (8), Magha (9), Jyeshtha (17), Mula (18), Revati (26), per
/// Muhurta-chintamani / BPHS. Mula and Jyeshtha, spanning the Vrischika/Dhanus boundary, are severe.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub enum GandaMulaInfo {
    /// In JSON only `"active": false`.
    Inactive,
    /// The nakshatra is one of the six.
    #[non_exhaustive]
    Active {
        /// Its name in the requested language.
        nakshatra_name: Text,
        /// Mild or severe.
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
        /// The spell that began on a Sunday (illness).
        Roga = "roga",
        /// The spell that began on a Monday (royalty).
        Raja = "raja",
        /// The spell that began on a Tuesday (fire).
        Agni = "agni",
        /// The spell that began on a Friday (theft).
        Chora = "chora",
        /// The spell that began on a Saturday (death).
        Mrityu = "mrityu",
        /// The spell that began on a Wednesday or Thursday; it is not a dosha.
        Samanya = "samanya",
    }
}

/// Moon from Dhanishtha 3rd pada through Revati; the type is fixed by the weekday the spell *began* on
/// and holds for the whole spell.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub enum PanchakaInfo {
    /// In JSON only `"active": false`.
    Inactive,
    /// The Moon is in the spell.
    #[non_exhaustive]
    Active {
        /// The type of the spell.
        r#type: PanchakaType,
        /// The name of the type in the requested language.
        name: Text,
        /// Whether the type does harm: every one but `Samanya`.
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
#[non_exhaustive]
pub struct AnandadiYogaInfo {
    /// 0 = Ananda … 27 = Vardhamana.
    pub index: i32,
    /// The yoga name for `index` in the requested language.
    pub name: Text,
    /// The fixed quality of the name: `ChoghadiyaQuality::Auspicious` or
    /// `ChoghadiyaQuality::Inauspicious`, never `ChoghadiyaQuality::Neutral`.
    pub quality: ChoghadiyaQuality,
}

json_object!(AnandadiYogaInfo {
    "index": index,
    "name": name,
    "quality": quality,
});
