use super::{
    AnandadiYogaInfo, BhadraInfo, ChandraBalamInfo, ChandraMasaInfo, ChoghadiyaInfo,
    DailyEclipseInfo, DailyKaranaInfo, DailyNakshatraInfo, DailyTithiInfo, DailyYogaInfo,
    DoGhatiInfo, DurMuhurtaPeriod, FestivalInfo, GandaMulaInfo, GeoLocation, GowriInfo, HoraInfo,
    JsDate, KaranaInfo, NakshatraIndexInfo, NakshatraInfo, PanchakaInfo, RashiInfo, SamvatInfo,
    SpecialYogaInfo, TarabalaInfo, Text, TimePeriod, TithiInfo, VaraInfo, YogaInfo,
};
use crate::json_writer::json_object;

#[derive(Clone, Debug, PartialEq)]
pub struct MasaInfo {
    pub index: i32,
    pub name: Text,
}

json_object!(MasaInfo {
    "index": index,
    "name": name,
});

/// Resolved once per call from a reference date, so times after a same-day DST jump are shifted.
#[derive(Clone, Debug, PartialEq)]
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

#[derive(Clone, Debug, PartialEq)]
pub struct SunPosition {
    pub sidereal_longitude: f64,
    pub nakshatra: NakshatraIndexInfo,
}

json_object!(SunPosition {
    "siderealLongitude": sidereal_longitude,
    "nakshatra": nakshatra,
});

#[derive(Clone, Debug, PartialEq)]
pub struct MoonPosition {
    pub sidereal_longitude: f64,
    pub rashi: RashiInfo,
}

json_object!(MoonPosition {
    "siderealLongitude": sidereal_longitude,
    "rashi": rashi,
});

/// The Hindu day runs `rise` → `next_rise`, with `set` inside it; the `*_local` strings are
/// offset-carrying ISO 8601.
#[derive(Clone, Debug, PartialEq)]
pub struct DailySun {
    pub rise: JsDate,
    pub set: JsDate,
    pub next_rise: JsDate,
    pub rise_local: String,
    pub set_local: String,
    pub next_rise_local: String,
    pub day_duration_minutes: f64,
    pub night_duration_minutes: f64,
    /// Classical name for, and the same number as, `day_duration_minutes`.
    pub dinamana_minutes: f64,
    /// Classical name for, and the same number as, `night_duration_minutes`.
    pub ratrimana_minutes: f64,
    pub sidereal_longitude: f64,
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
pub struct DailyMoon {
    pub rise: Option<JsDate>,
    pub set: Option<JsDate>,
    pub rise_local: Option<String>,
    pub set_local: Option<String>,
    pub sidereal_longitude: f64,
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
pub struct DailyAngas {
    pub tithis: Vec<DailyTithiInfo>,
    pub nakshatras: Vec<DailyNakshatraInfo>,
    pub yogas: Vec<DailyYogaInfo>,
    pub karanas: Vec<DailyKaranaInfo>,
    pub vara: VaraInfo,
}

json_object!(DailyAngas {
    "tithis": tithis,
    "nakshatras": nakshatras,
    "yogas": yogas,
    "karanas": karanas,
    "vara": vara,
});

#[derive(Clone, Debug, PartialEq)]
pub struct InstantAngas {
    pub tithi: TithiInfo,
    pub nakshatra: NakshatraInfo,
    pub yoga: YogaInfo,
    pub karana: KaranaInfo,
    pub vara: VaraInfo,
}

json_object!(InstantAngas {
    "tithi": tithi,
    "nakshatra": nakshatra,
    "yoga": yoga,
    "karana": karana,
    "vara": vara,
});

#[derive(Clone, Debug, PartialEq)]
pub struct CalendarLabels {
    /// Lunar month.
    pub chandramasa: ChandraMasaInfo,
    pub samvat: SamvatInfo,
}

json_object!(CalendarLabels {
    "chandramasa": chandramasa,
    "samvat": samvat,
});

#[derive(Clone, Debug, PartialEq)]
pub struct DailyCalendarLabels {
    /// Solar month: the rashi the Sun occupies at sunrise.
    pub masa: MasaInfo,
    /// Lunar month.
    pub chandramasa: ChandraMasaInfo,
    pub samvat: SamvatInfo,
}

json_object!(DailyCalendarLabels {
    "masa": masa,
    "chandramasa": chandramasa,
    "samvat": samvat,
});

#[derive(Clone, Debug, PartialEq)]
pub struct MuhurtaWindows {
    /// The 8th of 15 day-muhurtas, on solar noon. `None` on Wednesday, held inauspicious.
    pub abhijit: Option<TimePeriod>,
    /// The 14th of 15 night-muhurtas: two to one night-muhurta before sunrise, the night being
    /// sunset to next sunrise; its midpoint is `pratah_sandhya.start`.
    pub brahma: TimePeriod,
    pub vijaya: TimePeriod,
    pub godhuli: TimePeriod,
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

#[derive(Clone, Debug, PartialEq)]
pub struct InauspiciousWindows {
    pub rahu_kalam: TimePeriod,
    pub gulika_kalam: TimePeriod,
    pub yamaganda: TimePeriod,
    /// One or two per weekday (Muhurta-Chintamani), tagged with its day/night segment.
    pub dur_muhurta: Vec<DurMuhurtaPeriod>,
    /// A nakshatra-transition day can carry two.
    pub varjyam: Vec<TimePeriod>,
    pub bhadra: Option<BhadraInfo>,
    pub ganda_mula: GandaMulaInfo,
    pub panchaka: bool,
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

#[derive(Clone, Debug, PartialEq)]
pub struct InstantInauspicious {
    pub panchaka: bool,
    pub panchaka_info: PanchakaInfo,
    pub ganda_mula: GandaMulaInfo,
}

json_object!(InstantInauspicious {
    "panchaka": panchaka,
    "panchakaInfo": panchaka_info,
    "gandaMula": ganda_mula,
});

#[derive(Clone, Debug, PartialEq)]
pub struct DayPeriods {
    pub choghadiya: ChoghadiyaInfo,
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
pub struct DailyPanchangResult {
    pub date: JsDate,
    pub location: GeoLocation,
    pub timezone: ResolvedTimezone,
    /// Ayanamsa at sunrise, in degrees.
    pub ayanamsa: f64,
    pub sun: DailySun,
    pub moon: DailyMoon,
    pub angas: DailyAngas,
    pub calendar: DailyCalendarLabels,
    pub muhurtas: MuhurtaWindows,
    pub inauspicious: InauspiciousWindows,
    pub periods: DayPeriods,
    pub special_yogas: Vec<SpecialYogaInfo>,
    pub anandadi_yoga: AnandadiYogaInfo,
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
pub struct InstantPanchangResult {
    pub timestamp: JsDate,
    pub location: GeoLocation,
    /// Ayanamsa at `timestamp`, in degrees.
    pub ayanamsa: f64,
    pub sun: SunPosition,
    pub moon: MoonPosition,
    pub angas: InstantAngas,
    pub calendar: CalendarLabels,
    pub inauspicious: InstantInauspicious,
    pub special_yogas: Vec<SpecialYogaInfo>,
    pub anandadi_yoga: AnandadiYogaInfo,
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
