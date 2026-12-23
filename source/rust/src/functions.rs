//! The public functions that need no [`Session`](crate::Session): no caches and no time zones.

use crate::astronomy::ayanamsa;
use crate::core::{
    anandadi_yoga, default_location, do_ghati, ganda_mula, gowri, inauspicious, muhurta, panchaka,
    panchaka_rahita, varjyam,
};
use crate::jyotish::{
    argala, arudha, ashtakavarga, aspects, chandra_balam, dasha, dignity, doshas, karakas,
    kp_sub_lord, matching, pathu_porutham, tarabala, yogas,
};
use crate::muhurta::rules::STOCK_MUHURTA_RULES;
use crate::muhurta::vara_tithi_yogas;
use crate::types::*;
use crate::utils::timezone;

pub use crate::core::default_location::{
    IST_OFFSET_MINUTES, IST_TIMEZONE, MODERN_REFERENCE, TRADITIONAL_REFERENCE,
};
pub use crate::jyotish::dasha::{
    ASHTOTTARI_ORDER, ASHTOTTARI_YEARS, CHARA_RASHI_YEARS, SAMA_PADA_RASHIS, VISHAMA_PADA_RASHIS,
    YOGINI_ORDER, YOGINI_PLANET, YOGINI_YEARS,
};
pub use crate::jyotish::planets::GRAHA_ABBR;
pub use crate::jyotish::sahams_tables::ALL_SAHAM_NAMES;

/// The reference point for a mode: `Traditional` is Ujjain, `Modern` is the Central Station.
pub fn reference_location(mode: ReferenceMode) -> GeoLocation {
    default_location::reference_location(mode)
}

/// Resolves a possibly-absent location and reports which frame the answer is in. A supplied
/// location comes back unchanged as `Practical`; an absent one falls back to `mode`. A location out
/// of range is an error, and latitude 0 with longitude 0 is the real place it is.
pub fn resolve_location(
    location: Option<&GeoLocation>,
    mode: ReferenceMode,
) -> Result<ResolvedLocation, PanchangError> {
    default_location::resolve_location(location, mode)
}

/// An instant as an ISO 8601 text with an offset, such as `2025-01-14T07:09:44.172+05:30`. An
/// offset of 100 hours or more gets as many hour digits as it needs. It differs from the text of a
/// [`JsDate`]: a year past 9999 has no sign, and a negative one is only padded.
pub fn format_in_zone(at: JsDate, offset_minutes: i32) -> Result<String, PanchangError> {
    timezone::format_in_zone(at.ms(), offset_minutes)
}

/// Precession offset in degrees, subtracted from a tropical longitude to get the sidereal one.
/// `INVALID_DATE` past the range of JavaScript's `Date`.
pub fn ayanamsa(at: JsDate, ayanamsa: AyanamsaType) -> Result<f64, PanchangError> {
    ayanamsa::compute_ayanamsa(at.ms(), ayanamsa)
}

/// Houses aspected by each graha: the universal 7th plus the special BPHS Ch. 26 aspects.
pub fn aspects(chart: &BirthChart, options: &AspectsOptions) -> AspectMap {
    aspects::compute_aspects(chart, options)
}

/// Per-bhava Argala (planets in the 2nd / 4th / 11th) and Virodhargala (3rd / 10th / 12th), primary
/// form only, per Jaimini *Upadesa Sutras* Ch. 1 and BPHS Ch. 51; all 9 grahas participate, with no
/// benefic / malefic filter.
///
/// `include_trikonargala` also fills `trikona` from the 5th (sources) and 9th (virodhakas), Ketu's
/// role reversed; the 5/9 trine, not Rath's competing 5/8 "Secondary Argala".
pub fn argala(chart: &BirthChart, options: ArgalaOptions) -> Vec<ArgalaPerBhava> {
    argala::compute_argala(chart, options)
}

/// The 12 Arudha padas, one per bhava (Jaimini *Upadesa Sutras* Ch. 1, Rath commentary). A lagna
/// rashi index of 12 or more wraps modulo 12. A negative one gives `INVALID_INPUT`, and so does a
/// chart that lacks one of the seven visible grahas or has it where a pada gets no rashi.
pub fn arudhas(chart: &BirthChart, lang: Language) -> Result<Vec<Arudha>, PanchangError> {
    arudha::compute_arudhas(chart, lang)
}

/// The per-graha Bhinnashtaka grids and their Sarvashtaka sum (BPHS Ch. 66); Rahu and Ketu neither
/// receive nor contribute.
///
/// `reductions` adds the Trikona- and Ekadhipatya-Sodhana grids (BPHS Ch. 67, Santhanam recension).
/// A graha that the chart lacks contributes nothing.
pub fn ashtakavarga(chart: &BirthChart, options: AshtakavargaOptions) -> AshtakavargaResult {
    ashtakavarga::compute_ashtakavarga(chart, options)
}

/// Chara (movable) Jaimini Karakas, the 7-Karaka Parashara variant of BPHS Ch. 32: grahas ranked by
/// descending `degree_in_rashi`, highest first; Rahu and Ketu are not in it. `INVALID_INPUT` when
/// the chart lacks one of the seven.
pub fn jaimini_karakas(chart: &BirthChart) -> Result<JaiminiKarakas, PanchangError> {
    karakas::compute_jaimini_karakas(chart)
}

/// The 8-Karaka variant (Upadesa Sutras Ch. 1, per Sanjay Rath). It adds Rahu with its degree
/// reversed, 30 - deg, for its permanent retrogression, and makes Pitrukaraka the 5th role.
pub fn jaimini8_karakas(chart: &BirthChart) -> Result<Jaimini8Karakas, PanchangError> {
    karakas::compute_jaimini8_karakas(chart)
}

/// Named classical yogas present in a natal D1 chart; names are transliterated proper nouns, not
/// locale-resolved. A chart that lacks a graha, or a rashi index outside 0..11, gives
/// `INVALID_INPUT`.
pub fn yogas(
    chart: &BirthChart,
    options: &ComputeYogasOptions,
) -> Result<Vec<Yoga>, PanchangError> {
    yogas::compute_yogas(chart, options)
}

/// Mangal Dosha (Manglik) status: Mars in house 1, 2, 4, 7, 8 or 12 from the lagna, the Moon or
/// Venus, less the classical cancellations. `INVALID_INPUT` when the chart lacks one of the grahas
/// it reads.
pub fn mangal_dosha(chart: &BirthChart) -> Result<MangalDoshaInfo, PanchangError> {
    doshas::compute_mangal_dosha(chart)
}

/// Mangal Dosha for a couple: two Manglik natives cancel each other, so only a Manglik matched with
/// a non-Manglik carries the dosha. `INVALID_INPUT` as in [`mangal_dosha`].
pub fn mangal_compatibility(
    boy_chart: &BirthChart,
    girl_chart: &BirthChart,
) -> Result<MangalCompatibility, PanchangError> {
    doshas::compute_mangal_compatibility(boy_chart, girl_chart)
}

/// Kaal Sarp Dosha: all seven visible grahas inside one 180 deg arc bounded by Rahu and Ketu,
/// either direction; `partial` (exactly one graha outside) is informational and sets neither
/// `afflicted` nor `subtype`. `INVALID_INPUT` when the chart lacks a node, or Rahu's house has no
/// subtype.
pub fn kaal_sarp(chart: &BirthChart) -> Result<KaalSarpDoshaInfo, PanchangError> {
    doshas::compute_kaal_sarp(chart)
}

/// Pitru Dosha, on the pandit-consensus subset of triggers. `INVALID_INPUT` when the chart lacks a
/// graha it reads or the 9th house.
pub fn pitru_dosha(chart: &BirthChart) -> Result<PitruDoshaInfo, PanchangError> {
    doshas::compute_pitru_dosha(chart)
}

/// The 4-fold KP significators, keyed both by planet and by house. A planet longitude outside [0,
/// 360) is wrapped into it; a non-finite one gives that planet no star lord. `INVALID_INPUT` for a
/// chart with a house that is not one of the 12.
pub fn kp_significators(chart: &BirthChart) -> Result<KpSignificators, PanchangError> {
    kp_sub_lord::compute_kp_significators(chart)
}

/// KP-Paddhati sub-lord of a sidereal longitude: the nakshatra split into 9 sub-portions
/// proportional to the Vimshottari dasha years, starting from the nakshatra's own lord. A longitude
/// that is not finite gives `INVALID_INPUT`.
pub fn kp_sub_lord(sidereal_longitude: f64) -> Result<KpSubLordInfo, PanchangError> {
    kp_sub_lord::compute_kp_sub_lord(sidereal_longitude)
}

/// Dignity of a graha in a rashi (0 = Mesha … 11 = Meena, and any other is an error); friend /
/// neutral / enemy come from the rashi lord's Naisargika Maitri (BPHS ch. 4).
pub fn dignity(graha: GrahaName, rashi: i32) -> Result<Dignity, PanchangError> {
    dignity::compute_dignity(graha, rashi)
}

/// Vimshottari Dasha from birth: 9 mahadashas over 120 years, the first being the balance of the
/// birth-nakshatra lord. `current_index` is as of `as_of`.
///
/// `moon_sidereal_lon` is the sidereal Moon longitude at birth in degrees, [0, 360). A finite value
/// outside that range is wrapped into it; NaN or an infinity gives `INVALID_INPUT`.
pub fn vimshottari_dasha(
    birth: JsDate,
    moon_sidereal_lon: f64,
    as_of: JsDate,
) -> Result<VimshottariDashaResult, PanchangError> {
    dasha::compute_vimshottari_dasha(birth.ms(), moon_sidereal_lon, as_of.ms())
}

/// The 9 pratyantar (third-level) dashas filling an antardasha, cycling from the antardasha lord.
///
/// The span given is split as if it were a whole antardasha, so the birth antardasha
/// (`maha_dashas[0].antar_dashas[0]`, clipped at birth) needs [`vimshottari_pratyantar_in`].
/// `INVALID_DATE` for an instant past the range of JavaScript's `Date`.
pub fn vimshottari_pratyantar(
    antardasha: &AntarDasha,
) -> Result<Vec<PratyantarDasha>, PanchangError> {
    dasha::compute_vimshottari_pratyantar(antardasha)
}

/// The pratyantars of an antardasha of `maha_dasha` (only its lord is read): the full antardasha,
/// ending at `antardasha.end_date`, is split and those over before `antardasha.start_date` dropped,
/// so the birth antardasha's list starts with the pratyantar running at birth. An antardasha within
/// a millisecond of its full length gets exactly [`vimshottari_pratyantar`]'s list. `INVALID_DATE`
/// for an instant past the range of JavaScript's `Date`.
pub fn vimshottari_pratyantar_in(
    maha_dasha: &MahaDasha,
    antardasha: &AntarDasha,
) -> Result<Vec<PratyantarDasha>, PanchangError> {
    dasha::compute_vimshottari_pratyantar_in(maha_dasha, antardasha)
}

/// Ashtottari Dasha from birth: a 108-year, 8-planet cycle prescribed for Krishna Paksha births.
/// `current_index` is as of `as_of`.
///
/// `moon_sidereal_lon` is the sidereal Moon longitude at birth in degrees, [0, 360). A finite value
/// outside that range is wrapped into it; NaN or an infinity gives `INVALID_INPUT`.
pub fn ashtottari_dasha(
    birth: JsDate,
    moon_sidereal_lon: f64,
    as_of: JsDate,
) -> Result<VimshottariDashaResult, PanchangError> {
    dasha::compute_ashtottari_dasha(birth.ms(), moon_sidereal_lon, as_of.ms())
}

/// Yogini Dasha from birth: a 36-year cycle of eight Yoginis (Sanjay Rath, *Yogini Dashas*).
/// `current_index` is as of `as_of`.
///
/// `moon_sidereal_lon` is the sidereal Moon longitude at birth in degrees, [0, 360). A finite value
/// outside that range is wrapped into it; NaN or an infinity gives `INVALID_INPUT`.
pub fn yogini_dasha(
    birth: JsDate,
    moon_sidereal_lon: f64,
    as_of: JsDate,
) -> Result<YoginiDashaResult, PanchangError> {
    dasha::compute_yogini_dasha(birth.ms(), moon_sidereal_lon, as_of.ms())
}

/// Ashtakoot Guna Milan: the 36-point compatibility test between groom (vara) and bride (vadhu),
/// scored from each native's natal Moon rashi and nakshatra. `INVALID_INPUT` for an index out of
/// its range.
pub fn ashtakoot(
    boy: &NatalMoon,
    girl: &NatalMoon,
    options: AshtakootOptions,
) -> Result<AshtakootResult, PanchangError> {
    matching::compute_ashtakoot(boy, girl, options)
}

/// Pathu Porutham, the Tamil 10-fold pass/fail marriage compatibility test; Dina, Mahendra and
/// Sthree Deergha count nakshatra distance girl to boy, per Tamil convention. `INVALID_INPUT` for
/// an index out of its range.
pub fn pathu_porutham(
    boy: &NatalMoon,
    girl: &NatalMoon,
) -> Result<PathuPoruthamResult, PanchangError> {
    pathu_porutham::compute_pathu_porutham(boy, girl)
}

/// The transit Moon's favorability from the native's janma rashi; both rashi indices are 0 = Mesha
/// … 11 = Meena, and any other is an error.
pub fn chandra_balam(
    janma_rashi_index: i32,
    transit_moon_rashi_index: i32,
    lang: Language,
) -> Result<ChandraBalamInfo, PanchangError> {
    chandra_balam::compute_chandra_balam(janma_rashi_index, transit_moon_rashi_index, lang)
}

/// The transit Moon's tara relative to the native's janma nakshatra. Both indices are 0 = Ashwini …
/// 26 = Revati, and any other is an error.
pub fn tarabala(
    janma_nakshatra_index: i32,
    transit_nakshatra_index: i32,
    lang: Language,
) -> Result<TarabalaInfo, PanchangError> {
    tarabala::compute_tarabala(janma_nakshatra_index, transit_nakshatra_index, lang)
}

/// Rahu Kalam: one of the 8 equal daytime slots, chosen by weekday (`vara_index` 0 = Sunday … 6 =
/// Saturday; any other value is `INVALID_INPUT`, an instant that is no date `INVALID_DATE`).
pub fn rahu_kalam(
    sunrise: JsDate,
    sunset: JsDate,
    vara_index: i32,
) -> Result<UtcWindow, PanchangError> {
    inauspicious::compute_rahu_kalam(sunrise.ms(), sunset.ms(), vara_index)
}

/// Gulika Kalam: the inauspicious period ruled by Saturn's son Gulika (`vara_index` 0 = Sunday … 6
/// = Saturday; any other value is `INVALID_INPUT`).
pub fn gulika_kalam(
    sunrise: JsDate,
    sunset: JsDate,
    vara_index: i32,
) -> Result<UtcWindow, PanchangError> {
    inauspicious::compute_gulika_kalam(sunrise.ms(), sunset.ms(), vara_index)
}

/// Yamaganda: the inauspicious period associated with Yama (`vara_index` 0 = Sunday … 6 = Saturday;
/// any other value is `INVALID_INPUT`).
pub fn yamaganda(
    sunrise: JsDate,
    sunset: JsDate,
    vara_index: i32,
) -> Result<UtcWindow, PanchangError> {
    inauspicious::compute_yamaganda(sunrise.ms(), sunset.ms(), vara_index)
}

/// Abhijit Muhurta: the 8th of 15 equal day-muhurtas, centred on local noon; `None` on Wednesday
/// (`vara_index` 3, counting 0 = Sunday), held inauspicious.
pub fn abhijit_muhurta(
    sunrise: JsDate,
    sunset: JsDate,
    vara_index: Option<i32>,
) -> Result<Option<UtcWindow>, PanchangError> {
    muhurta::compute_abhijit_muhurta(sunrise.ms(), sunset.ms(), vara_index)
}

/// Brahma Muhurta: the 14th of the 15 night-muhurtas, from two night-muhurtas to one before sunrise
/// (about 96 to 48 min at an equinox). With only these two instants the night is taken as 24 h
/// minus the daylight. [`daily_panchang`](crate::Session::daily_panchang) measures it from sunset
/// to the next sunrise instead, which moves the window by seconds.
pub fn brahma_muhurta(sunrise: JsDate, sunset: JsDate) -> Result<UtcWindow, PanchangError> {
    muhurta::compute_brahma_muhurta(sunrise.ms(), sunset.ms())
}

/// Vijaya Muhurta: the 11th of 15 equal day-muhurtas.
pub fn vijaya_muhurta(sunrise: JsDate, sunset: JsDate) -> Result<UtcWindow, PanchangError> {
    muhurta::compute_vijaya_muhurta(sunrise.ms(), sunset.ms())
}

/// Godhuli Muhurta: a fixed 48 min symmetric about sunset, the modern panchang convention.
pub fn godhuli_muhurta(sunset: JsDate) -> Result<UtcWindow, PanchangError> {
    muhurta::compute_godhuli_muhurta(sunset.ms())
}

/// Nishita Muhurta: the 8th of 15 night-muhurtas; Janmashtami anchors here.
pub fn nishita_muhurta(sunset: JsDate, next_sunrise: JsDate) -> Result<UtcWindow, PanchangError> {
    muhurta::compute_nishita_muhurta(sunset.ms(), next_sunrise.ms())
}

/// Madhyahna: solar noon ±24 min (one muhurta); Ganesh Chaturthi anchors here.
pub fn madhyahna(sunrise: JsDate, sunset: JsDate) -> Result<UtcWindow, PanchangError> {
    muhurta::compute_madhyahna(sunrise.ms(), sunset.ms())
}

/// Pratah Sandhya: a tenth of the night ending exactly at sunrise; asymmetric by convention.
pub fn pratah_sandhya(
    sunrise: JsDate,
    sunset: JsDate,
    next_sunrise: JsDate,
) -> Result<UtcWindow, PanchangError> {
    muhurta::compute_pratah_sandhya(sunrise.ms(), sunset.ms(), next_sunrise.ms())
}

/// Sayahna Sandhya: a tenth of the night starting exactly at sunset; asymmetric by convention.
pub fn sayahna_sandhya(sunset: JsDate, next_sunrise: JsDate) -> Result<UtcWindow, PanchangError> {
    muhurta::compute_sayahna_sandhya(sunset.ms(), next_sunrise.ms())
}

/// The 30 Do Ghati Muhurta slots for a Hindu day, day and night each split into 15 equal slots.
/// `name_fn` gives the translated muhurta name for index 0-29.
pub fn do_ghati(
    sunrise: JsDate,
    sunset: JsDate,
    next_sunrise: JsDate,
    name_fn: &dyn Fn(i32) -> Text,
    quality_name_fn: &dyn Fn(ChoghadiyaQuality) -> Text,
) -> Result<UnlocalizedInfo<UnlocalizedDoGhatiSlot>, PanchangError> {
    do_ghati::compute_do_ghati(
        sunrise.ms(),
        sunset.ms(),
        next_sunrise.ms(),
        name_fn,
        quality_name_fn,
    )
}

/// The 16 Gowri Panchangam (Gowri Nalla Neram) slots for a day, 8 per half; `vara_index` 0 = Sunday
/// … 6 = Saturday (any other value is `INVALID_INPUT`, an instant that is no date `INVALID_DATE`),
/// `name_fn` names slot index 0-7.
pub fn gowri_panchangam(
    sunrise: JsDate,
    sunset: JsDate,
    next_sunrise: JsDate,
    vara_index: i32,
    name_fn: &dyn Fn(i32) -> Text,
    quality_name_fn: &dyn Fn(ChoghadiyaQuality) -> Text,
) -> Result<UnlocalizedInfo<UnlocalizedGowriSlot>, PanchangError> {
    gowri::compute_gowri_panchangam(
        sunrise.ms(),
        sunset.ms(),
        next_sunrise.ms(),
        vara_index,
        name_fn,
        quality_name_fn,
    )
}

/// Amrit Kala windows of a Hindu day, anchored at each nakshatra's OWN start and belonging to the
/// day their START falls in. `get_moon` returns degrees in [0, 360); a nakshatra read outside 0..26
/// from an unwrapped value contributes none.
pub fn amrit_kala_windows(
    sunrise: JsDate,
    next_sunrise: JsDate,
    get_moon: &dyn Fn(JsDate) -> f64,
) -> Result<Vec<UtcWindow>, PanchangError> {
    muhurta::compute_amrit_kala_windows(sunrise.ms(), next_sunrise.ms(), &|ms| {
        get_moon(JsDate::from_ms(ms))
    })
}

/// Varjyam (Nakshatra Thyajyam): the earliest forbidden window overlapping the Hindu day, 4
/// ghatikas of the nakshatra active at sunrise. `current_nakshatra_index` (0..26) must be that
/// nakshatra, as `get_moon` gives it at `sunrise`; any other index gives `None`. For every spell of
/// the day, including later nakshatras', use [`varjyam_windows`].
pub fn varjyam(
    current_nakshatra_index: i32,
    sunrise: JsDate,
    next_sunrise: JsDate,
    get_moon: &dyn Fn(JsDate) -> f64,
) -> Result<Option<UtcWindow>, PanchangError> {
    varjyam::compute_varjyam(
        current_nakshatra_index,
        sunrise.ms(),
        next_sunrise.ms(),
        &|ms| get_moon(JsDate::from_ms(ms)),
    )
}

/// All Varjyam windows whose START falls in the Hindu day, in start order; ends are unclamped.
/// `get_moon` returns degrees in [0, 360); a nakshatra read outside 0..26 from an unwrapped value
/// contributes no window.
pub fn varjyam_windows(
    sunrise: JsDate,
    next_sunrise: JsDate,
    get_moon: &dyn Fn(JsDate) -> f64,
) -> Result<Vec<UtcWindow>, PanchangError> {
    varjyam::compute_varjyam_windows(sunrise.ms(), next_sunrise.ms(), &|ms| {
        get_moon(JsDate::from_ms(ms))
    })
}

/// Half-open `[start, end)` windows of the Hindu day with the Moon OUTSIDE Panchaka, i.e. sidereal
/// longitude in [0°, 300°).
pub fn panchaka_rahita(
    sunrise: JsDate,
    next_sunrise: JsDate,
    get_moon: &dyn Fn(JsDate) -> f64,
) -> Result<Vec<UtcWindow>, PanchangError> {
    panchaka_rahita::compute_panchaka_rahita(sunrise.ms(), next_sunrise.ms(), &|ms| {
        get_moon(JsDate::from_ms(ms))
    })
}

/// Panchaka: the Moon in the last five nakshatras, Dhanishtha's 3rd pada to the 360° wrap.
pub fn panchaka(sidereal_moon: f64) -> bool {
    panchaka::compute_panchaka(sidereal_moon)
}

/// Classify a Panchaka spell from the vara of the Hindu day it began on, 0 = Sunday.
pub fn classify_panchaka(onset_vara_index: i32) -> Result<PanchakaType, PanchangError> {
    panchaka::classify_panchaka(onset_vara_index)
}

/// Whether a Panchaka type carries a dosha: false only for `Samanya`.
pub fn is_panchaka_dosha(panchaka_type: PanchakaType) -> bool {
    panchaka::is_panchaka_dosha(panchaka_type)
}

/// The instant the running Panchaka spell began; `None` when it was not active at `reference`.
pub fn find_panchaka_onset(
    reference: JsDate,
    get_moon: &dyn Fn(JsDate) -> f64,
) -> Result<Option<JsDate>, PanchangError> {
    panchaka::find_panchaka_onset(reference.ms(), &|ms| get_moon(JsDate::from_ms(ms)))
        .map(|found| found.map(JsDate::from_ms))
}

/// Whether the Moon sits in a Ganda Mula nakshatra, with its severity.
pub fn ganda_mula(
    current_nakshatra_index: i32,
    lang: Language,
) -> Result<GandaMulaInfo, PanchangError> {
    ganda_mula::compute_ganda_mula(current_nakshatra_index, lang)
}

/// Anandadi Yoga: the 28-name weekday × nakshatra cycle of Muhurta-chintamani Ch. 4, reduced to 27
/// nakshatras by eliding Abhijit. `vara_index` is 0 = Sunday … 6 = Saturday, `nakshatra_index` 0 =
/// Ashwini … 26 = Revati, and any other is an error.
pub fn anandadi_yoga(
    vara_index: i32,
    nakshatra_index: i32,
    lang: Language,
) -> Result<AnandadiYogaInfo, PanchangError> {
    anandadi_yoga::compute_anandadi_yoga(vara_index, nakshatra_index, lang)
}

/// Every Vara x Tithi yoga formed by a weekday and a tithi, auspicious first. `vara_index` is 0 =
/// Sunday … 6 = Saturday, `tithi_index` 0..29 (0 = Shukla Pratipada … 29 = Amavasya).
pub fn vara_tithi_yogas(
    vara_index: i32,
    tithi_index: i32,
) -> Result<Vec<VaraTithiYoga>, PanchangError> {
    vara_tithi_yogas::compute_vara_tithi_yogas(vara_index, tithi_index)
}

/// The stock muhurta rules, one for each occasion. Each is a copy, free to change.
pub fn stock_muhurta_rules() -> Vec<MuhurtaRule> {
    let stock = STOCK_MUHURTA_RULES.iter();
    stock.map(|(_, rule)| MuhurtaRule::from(*rule)).collect()
}

/// The stock muhurta rule of an occasion, such as `vivah` or `grihaPravesh`, or `None` for one that has none.
/// [`stock_muhurta_rules`] lists them.
pub fn stock_muhurta_rule(occasion: &str) -> Option<MuhurtaRule> {
    let mut stock = STOCK_MUHURTA_RULES.iter();
    let found = stock.find(|(name, _)| *name == occasion);
    found.map(|(_, rule)| MuhurtaRule::from(*rule))
}
