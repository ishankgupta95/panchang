use super::{
    AnandadiYogaInfo, BhadraInfo, ChandraBalamInfo, ChandraMasaInfo, ChoghadiyaInfo,
    DailyEclipseInfo, DailyKaranaInfo, DailyNakshatraInfo, DailyTithiInfo, DailyYogaInfo,
    DoGhatiInfo, DurMuhurtaPeriod, FestivalInfo, GandaMulaInfo, GeoLocation, GowriInfo, HoraInfo,
    JsDate, KaranaInfo, NakshatraIndexInfo, NakshatraInfo, PanchakaInfo, RashiInfo, SamvatInfo,
    SpecialYogaInfo, TarabalaInfo, Text, TimePeriod, TithiInfo, VaraInfo, YogaInfo,
};
use crate::json_writer::json_object;

/// The solar month (saura masa) of a daily panchang result: the sidereal rashi the Sun occupies at
/// sunrise.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct MasaInfo {
    /// The rashi the Sun is in at sunrise, 0 = Mesha through 11 = Meena.
    pub index: i32,
    /// The rashi name for `index` in the requested language.
    pub name: Text,
}

json_object!(MasaInfo {
    "index": index,
    "name": name,
});

/// Resolved once per call from a reference date, so times after a same-day DST jump are shifted.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct ResolvedTimezone {
    /// Minutes east of UTC (e.g. `330` for IST).
    pub offset_minutes: i32,
    /// IANA zone name; `None`, and no key in JSON, when the caller supplied a raw numeric offset.
    pub zone: Option<String>,
}

json_object!(ResolvedTimezone {
    "offsetMinutes": offset_minutes,
    "zone"? zone,
});

/// The Sun section of an instant panchang result, taken at the requested instant.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct SunPosition {
    /// The Sun's geocentric apparent ecliptic longitude minus the ayanamsa, in degrees in [0, 360).
    pub sidereal_longitude: f64,
    /// The nakshatra containing `sidereal_longitude`.
    pub nakshatra: NakshatraIndexInfo,
}

json_object!(SunPosition {
    "siderealLongitude": sidereal_longitude,
    "nakshatra": nakshatra,
});

/// The Moon section of an instant panchang result, taken at the requested instant.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct MoonPosition {
    /// The Moon's geocentric apparent ecliptic longitude minus the ayanamsa, in degrees in [0,
    /// 360).
    pub sidereal_longitude: f64,
    /// The rashi containing `sidereal_longitude`, 0 = Mesha through 11 = Meena.
    pub rashi: RashiInfo,
}

json_object!(MoonPosition {
    "siderealLongitude": sidereal_longitude,
    "rashi": rashi,
});

/// The Hindu day runs `rise` → `next_rise`, with `set` inside it; the `*_local` strings are
/// offset-carrying ISO 8601.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct DailySun {
    /// The first sunrise at or after local midnight of the date, in the result's time zone.
    pub rise: JsDate,
    /// The first sunset after `rise`.
    pub set: JsDate,
    /// The first sunrise after `set`; the Hindu day ends here.
    pub next_rise: JsDate,
    /// Rise as ISO 8601 with the result timezone's offset, for example
    /// 2025-01-14T07:15:02.410+05:30.
    pub rise_local: String,
    /// Set as ISO 8601 with the result timezone's offset.
    pub set_local: String,
    /// `next_rise` as ISO 8601 with the result timezone's offset.
    pub next_rise_local: String,
    /// Set minus `rise`, rounded to whole minutes.
    pub day_duration_minutes: f64,
    /// `next_rise` minus `set`, rounded to whole minutes.
    pub night_duration_minutes: f64,
    /// Classical name for, and the same number as, `day_duration_minutes`.
    pub dinamana_minutes: f64,
    /// Classical name for, and the same number as, `night_duration_minutes`.
    pub ratrimana_minutes: f64,
    /// The Sun's sidereal longitude at `rise`, in degrees in [0, 360).
    pub sidereal_longitude: f64,
    /// The nakshatra containing `sidereal_longitude` at `rise`.
    pub nakshatra: NakshatraIndexInfo,
}

json_object!(DailySun {
    "rise": rise,
    "set": set,
    "nextRise": next_rise,
    "riseLocal": rise_local,
    "setLocal": set_local,
    "nextRiseLocal": next_rise_local,
    "dayDurationMinutes": day_duration_minutes,
    "nightDurationMinutes": night_duration_minutes,
    "dinamanaMinutes": dinamana_minutes,
    "ratrimanaMinutes": ratrimana_minutes,
    "siderealLongitude": sidereal_longitude,
    "nakshatra": nakshatra,
});

/// `rise` is the first moonrise of the local calendar day; `set` is the first moonset after it, or
/// the day's own first moonset when there is no rise. Each is `None` on the ~one day a month the
/// Moon does not rise (or, with no rise, does not set) that day. `set` also needs the `MoonTimes`
/// section; `rise` is filled when `MoonTimes` or `Festivals` is requested.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct DailyMoon {
    /// The first moonrise at or after local midnight of the requested date.
    pub rise: Option<JsDate>,
    /// The first moonset after `rise`, or, when `rise` is `None`, the first moonset of the civil
    /// day itself.
    pub set: Option<JsDate>,
    /// Rise as ISO 8601 with the result timezone's offset; `None` exactly when `rise` is `None`.
    pub rise_local: Option<String>,
    /// Set as ISO 8601 with the result timezone's offset; `None` exactly when `set` is `None`.
    pub set_local: Option<String>,
    /// The Moon's sidereal longitude at sunrise, in degrees in [0, 360).
    pub sidereal_longitude: f64,
    /// The rashi containing `sidereal_longitude` at sunrise, 0 = Mesha through 11 = Meena.
    pub rashi: RashiInfo,
}

json_object!(DailyMoon {
    "rise": rise,
    "set": set,
    "riseLocal": rise_local,
    "setLocal": set_local,
    "siderealLongitude": sidereal_longitude,
    "rashi": rashi,
});

/// Index `0` is the anga active at sunrise, the one almanacs print; later entries are transitions
/// before the next sunrise.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct DailyAngas {
    /// The tithi sequence of the day, at most three entries.
    pub tithis: Vec<DailyTithiInfo>,
    /// The nakshatra sequence of the day, at most three entries.
    pub nakshatras: Vec<DailyNakshatraInfo>,
    /// The yoga sequence of the day, at most three entries.
    pub yogas: Vec<DailyYogaInfo>,
    /// The karana sequence of the day, at most five entries since a karana is half a tithi.
    pub karanas: Vec<DailyKaranaInfo>,
    /// The weekday of the day's sunrise in the result timezone, index 0 = Sunday through 6 =
    /// Saturday.
    pub vara: VaraInfo,
}

json_object!(DailyAngas {
    "tithis": tithis,
    "nakshatras": nakshatras,
    "yogas": yogas,
    "karanas": karanas,
    "vara": vara,
});

/// The five angas at the instant of an instant panchang result.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct InstantAngas {
    /// The tithi at the instant.
    pub tithi: TithiInfo,
    /// The Moon's nakshatra at the instant.
    pub nakshatra: NakshatraInfo,
    /// The yoga at the instant.
    pub yoga: YogaInfo,
    /// The karana at the instant.
    pub karana: KaranaInfo,
    /// The weekday of the last sunrise at or before the instant, taken in the location's local mean
    /// time (longitude times four minutes), not in a civil timezone. Index 0 = Sunday.
    pub vara: VaraInfo,
}

json_object!(InstantAngas {
    "tithi": tithi,
    "nakshatra": nakshatra,
    "yoga": yoga,
    "karana": karana,
    "vara": vara,
});

/// The lunar calendar position of an instant panchang result, taken at the requested instant.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct CalendarLabels {
    /// Lunar month.
    pub chandramasa: ChandraMasaInfo,
    /// The Vikram and Shaka year and their samvatsara names.
    pub samvat: SamvatInfo,
}

json_object!(CalendarLabels {
    "chandramasa": chandramasa,
    "samvat": samvat,
});

/// The calendar position of a daily panchang result, taken at sunrise: `CalendarLabels` plus the
/// solar month.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct DailyCalendarLabels {
    /// Solar month: the rashi the Sun occupies at sunrise.
    pub masa: MasaInfo,
    /// Lunar month.
    pub chandramasa: ChandraMasaInfo,
    /// The Vikram and Shaka year at sunrise and their samvatsara names.
    pub samvat: SamvatInfo,
}

json_object!(DailyCalendarLabels {
    "masa": masa,
    "chandramasa": chandramasa,
    "samvat": samvat,
});

/// The auspicious-window section of a daily panchang result.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct MuhurtaWindows {
    /// The 8th of 15 day-muhurtas, on solar noon. `None` on Wednesday, held inauspicious.
    pub abhijit: Option<TimePeriod>,
    /// The 14th of 15 night-muhurtas: two to one night-muhurta before sunrise, the night being
    /// sunset to next sunrise; its midpoint is `pratah_sandhya.start`.
    pub brahma: TimePeriod,
    /// The 11th of the 15 day-muhurtas, 10/15 to 11/15 of the daylight after sunrise.
    pub vijaya: TimePeriod,
    /// Sunset plus or minus 24 minutes.
    pub godhuli: TimePeriod,
    /// The 8th of the 15 night-muhurtas, 7/15 to 8/15 of the night after sunset, centred on the
    /// midpoint of sunset and next sunrise.
    pub nishita: TimePeriod,
    /// Nakshatra-anchored, like Varjyam; attributed to the day the window STARTS in.
    pub amrit_kala: Vec<TimePeriod>,
    /// Solar noon as a ±24-min window (one classical muhurta wide).
    pub madhyahna: TimePeriod,
    /// Dawn twilight. Asymmetric: ends *at* sunrise, width = `night_duration / 10`.
    pub pratah_sandhya: TimePeriod,
    /// Dusk twilight. Asymmetric: starts *at* sunset, width = `night_duration / 10`.
    pub sayahna_sandhya: TimePeriod,
    /// 15 daytime + 15 nighttime ~48-minute slots, each classically named and graded.
    pub do_ghati: DoGhatiInfo,
}

json_object!(MuhurtaWindows {
    "abhijit": abhijit,
    "brahma": brahma,
    "vijaya": vijaya,
    "godhuli": godhuli,
    "nishita": nishita,
    "amritKala": amrit_kala,
    "madhyahna": madhyahna,
    "pratahSandhya": pratah_sandhya,
    "sayahnaSandhya": sayahna_sandhya,
    "doGhati": do_ghati,
});

/// The inauspicious-period section of a daily panchang result. Instants are UTC; the *Local strings
/// inside each `TimePeriod` carry the result timezone's offset.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct InauspiciousWindows {
    /// One of the eight equal daylight slots, which one depending on the weekday.
    pub rahu_kalam: TimePeriod,
    /// One of the eight equal daylight slots, which one depending on the weekday.
    pub gulika_kalam: TimePeriod,
    /// One of the eight equal daylight slots, which one depending on the weekday.
    pub yamaganda: TimePeriod,
    /// One or two per weekday (Muhurta-Chintamani), tagged with its day/night segment.
    pub dur_muhurta: Vec<DurMuhurtaPeriod>,
    /// A nakshatra-transition day can carry two.
    pub varjyam: Vec<TimePeriod>,
    /// The Vishti karana that touches the Hindu day; `None` when there is none, or when neither the
    /// section for it nor that for festivals was asked for.
    pub bhadra: Option<BhadraInfo>,
    /// Whether the nakshatra at sunrise is one of the six Ganda Mula ones, and how severe it is.
    pub ganda_mula: GandaMulaInfo,
    /// True when the Moon's sidereal longitude at sunrise is 300 degrees or more, that is from the
    /// start of Kumbha to the end of Meena.
    pub panchaka: bool,
    /// The type of a Panchaka that is active, by the weekday it began on.
    pub panchaka_info: PanchakaInfo,
    /// Slices with the Moon OUTSIDE Panchaka: at most ONE, since the Moon moves monotonically.
    pub panchaka_rahita: Vec<TimePeriod>,
}

json_object!(InauspiciousWindows {
    "rahuKalam": rahu_kalam,
    "gulikaKalam": gulika_kalam,
    "yamaganda": yamaganda,
    "durMuhurta": dur_muhurta,
    "varjyam": varjyam,
    "bhadra": bhadra,
    "gandaMula": ganda_mula,
    "panchaka": panchaka,
    "panchakaInfo": panchaka_info,
    "panchakaRahita": panchaka_rahita,
});

/// The inauspicious section of an instant panchang result: the flags that hold at a moment rather
/// than over a day, taken at the requested instant.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct InstantInauspicious {
    /// True when the Moon's sidereal longitude at the instant is 300 degrees or more.
    pub panchaka: bool,
    /// The type of a Panchaka that is active, by the weekday it began on.
    pub panchaka_info: PanchakaInfo,
    /// Whether the nakshatra at the instant is one of the six Ganda Mula ones, and how severe it
    /// is.
    pub ganda_mula: GandaMulaInfo,
}

json_object!(InstantInauspicious {
    "panchaka": panchaka,
    "panchakaInfo": panchaka_info,
    "gandaMula": ganda_mula,
});

/// The day-division section of a daily panchang result: three schemes that split the daylight and
/// the night into equal slots keyed by the weekday.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct DayPeriods {
    /// The eight equal daylight and eight equal night choghadiyas.
    pub choghadiya: ChoghadiyaInfo,
    /// The twelve equal daylight and twelve equal night planetary hours.
    pub hora: HoraInfo,
    /// Gowri Panchangam (Nalla Neram): the Tamil day-division scheme.
    pub gowri: GowriInfo,
}

json_object!(DayPeriods {
    "choghadiya": choghadiya,
    "hora": hora,
    "gowri": gowri,
});

/// The full Panchang for one sunrise-to-sunrise Hindu day.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct DailyPanchangResult {
    /// The requested instant, echoed back unchanged. The Hindu day computed is the one whose
    /// sunrise follows local midnight of this instant's civil date in `timezone`.
    pub date: JsDate,
    /// The requested location, echoed back unchanged.
    pub location: GeoLocation,
    /// The offset every *Local string in the result uses.
    pub timezone: ResolvedTimezone,
    /// Ayanamsa at sunrise, in degrees.
    pub ayanamsa: f64,
    /// The day's sunrise, sunset and next sunrise, the day and night lengths, and the Sun's
    /// position at sunrise.
    pub sun: DailySun,
    /// The day's moonrise and moonset, when any, and the Moon's position at sunrise.
    pub moon: DailyMoon,
    /// Every tithi, nakshatra, yoga and karana of the day, plus the weekday.
    pub angas: DailyAngas,
    /// The solar month, lunar month and samvat at sunrise.
    pub calendar: DailyCalendarLabels,
    /// The day's auspicious windows.
    pub muhurtas: MuhurtaWindows,
    /// The day's inauspicious periods and flags.
    pub inauspicious: InauspiciousWindows,
    /// The choghadiya, Hora and Gowri divisions of the day and night.
    pub periods: DayPeriods,
    /// The special yogas (Amrit Siddhi, Sarvartha Siddhi and the rest) that the weekday forms with
    /// any tithi and nakshatra pair overlapping during the day, each type at most once, in the
    /// order found.
    pub special_yogas: Vec<SpecialYogaInfo>,
    /// The Anandadi yoga formed by the weekday and the nakshatra at sunrise.
    pub anandadi_yoga: AnandadiYogaInfo,
    /// The day's festivals and observances for the requested region.
    pub festivals: Vec<FestivalInfo>,
    /// A lunar eclipse peaking in the day, or a solar eclipse first seen in it (see
    /// `get_eclipse_during_day`); `None` when none or the `Eclipse` section was skipped.
    pub eclipse: Option<DailyEclipseInfo>,
    /// `None` unless `options.janma_rashi` was provided.
    pub chandra_balam: Option<ChandraBalamInfo>,
    /// `None` unless `options.janma_nakshatra` was provided.
    pub tarabala: Option<TarabalaInfo>,
}

json_object!(DailyPanchangResult {
    "date": date,
    "location": location,
    "timezone": timezone,
    "ayanamsa": ayanamsa,
    "sun": sun,
    "moon": moon,
    "angas": angas,
    "calendar": calendar,
    "muhurtas": muhurtas,
    "inauspicious": inauspicious,
    "periods": periods,
    "specialYogas": special_yogas,
    "anandadiYoga": anandadi_yoga,
    "festivals": festivals,
    "eclipse": eclipse,
    "chandraBalam": chandra_balam,
    "tarabala": tarabala,
});

/// [`DailyPanchangResult`] minus what belongs to a day rather than a moment: no rise/set,
/// `muhurtas` or `periods`.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct InstantPanchangResult {
    /// The requested instant, echoed back unchanged.
    pub timestamp: JsDate,
    /// The requested location, echoed back unchanged.
    pub location: GeoLocation,
    /// Ayanamsa at `timestamp`, in degrees.
    pub ayanamsa: f64,
    /// The Sun's sidereal longitude and nakshatra at `timestamp`.
    pub sun: SunPosition,
    /// The Moon's sidereal longitude and rashi at `timestamp`.
    pub moon: MoonPosition,
    /// The five angas at `timestamp`.
    pub angas: InstantAngas,
    /// The lunar month and samvat at `timestamp`.
    pub calendar: CalendarLabels,
    /// The Panchaka and Ganda Mula state at `timestamp`.
    pub inauspicious: InstantInauspicious,
    /// The special yogas formed by the weekday, tithi, nakshatra and Sun's nakshatra at
    /// `timestamp`. Empty when none.
    pub special_yogas: Vec<SpecialYogaInfo>,
    /// The Anandadi yoga formed by the weekday and the Moon's nakshatra at `timestamp`.
    pub anandadi_yoga: AnandadiYogaInfo,
    /// The festivals whose rules match the angas at `timestamp` for the requested region. Empty
    /// when none.
    pub festivals: Vec<FestivalInfo>,
    /// `None` unless `options.janma_rashi` was provided.
    pub chandra_balam: Option<ChandraBalamInfo>,
    /// `None` unless `options.janma_nakshatra` was provided.
    pub tarabala: Option<TarabalaInfo>,
}

json_object!(InstantPanchangResult {
    "timestamp": timestamp,
    "location": location,
    "ayanamsa": ayanamsa,
    "sun": sun,
    "moon": moon,
    "angas": angas,
    "calendar": calendar,
    "inauspicious": inauspicious,
    "specialYogas": special_yogas,
    "anandadiYoga": anandadi_yoga,
    "festivals": festivals,
    "chandraBalam": chandra_balam,
    "tarabala": tarabala,
});
