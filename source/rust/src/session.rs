use std::fmt;
use std::sync::Arc;

use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::{eclipse, moon, moon_phase, moonrise, sun, sunrise};
use crate::calendar::{
    build_eclipses_table, build_festivals_table, build_moon_phases_table, convert, yearly,
};
use crate::core::{panchang, samvat};
use crate::jyotish::{
    bhava, charts, dasha, divisionals, kp_sub_lord, lagna, planets, prashna, sade_sati, shadbala,
    tithi_pravesha, upagrahas, varshaphala,
};
use crate::muhurta::{build_muhurta_table, engine};
use crate::types::*;
use crate::utils::zones::Zones;

/// Where the calculations are made. It keeps what several of them need, such as the Moon's path over a
/// month, so days near each other are faster on one session than on one each. What it keeps never changes
/// a result, and it stops growing at a few megabytes.
///
/// Threads can share one by reference: it needs no lock around it.
///
/// ```
/// use panchang::types::*;
/// use panchang::Session;
///
/// let session = Session::new();
/// let pune = GeoLocation { latitude: 18.52, longitude: 73.86, elevation: None };
/// // 4 July 2025, on a clock 330 minutes ahead of UTC.
/// let date = JsDate::from_ms(1_751_587_200_000);
/// let day = session.daily_panchang(date, &pune, &PanchangOptions::new(330))?;
/// // `None` is a day with no sunrise, near the poles.
/// let day = day.expect("Pune has a sunrise every day");
/// assert_eq!(day.angas.tithis[0].name, "Shukla Navami");
/// # Ok::<(), PanchangError>(())
/// ```
#[derive(Clone)]
pub struct Session {
    ephemeris: Arc<Ephemeris>,
    zones: Arc<Zones>,
    should_stop: Arc<dyn Fn() -> bool + Send + Sync>,
}

impl Default for Session {
    fn default() -> Session {
        Session::new()
    }
}

impl fmt::Debug for Session {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.write_str("Session")
    }
}

/// The name of a nakshatra or a rashi when the caller has none.
fn index_as_text(index: i32) -> Text {
    index.to_string().into()
}

impl Session {
    /// With the time zones of the system.
    pub fn new() -> Session {
        Session {
            ephemeris: Arc::new(Ephemeris::new()),
            zones: Arc::new(Zones::system()),
            should_stop: Arc::new(|| false),
        }
    }

    /// The same session, whose long calls end with `CANCELLED` once `should_stop` is true. It shares what this one
    /// keeps, and this one is not changed.
    ///
    /// It is asked before each civil day and each eclipse of a listing, a muhurta search or a table, so it must be
    /// quick. The Moon's phases, and every call for a single day or chart, take too little time to ask.
    ///
    /// ```
    /// use std::sync::atomic::{AtomicBool, Ordering};
    /// use std::sync::Arc;
    /// use panchang::types::*;
    /// use panchang::Session;
    ///
    /// let session = Session::new();
    /// let stop = Arc::new(AtomicBool::new(false));
    /// let seen = Arc::clone(&stop);
    /// let guarded = session.stopping_when(move || seen.load(Ordering::Relaxed));
    ///
    /// // Another thread would do this.
    /// stop.store(true, Ordering::Relaxed);
    /// let pune = GeoLocation::new(18.52, 73.86);
    /// let error = guarded.festivals_for_year(2026, &pune, &YearlyListingOptions::new(330)).unwrap_err();
    /// assert_eq!(error.code(), PanchangErrorCode::Cancelled);
    /// ```
    pub fn stopping_when(&self, should_stop: impl Fn() -> bool + Send + Sync + 'static) -> Session {
        Session {
            should_stop: Arc::new(should_stop),
            ..self.clone()
        }
    }

    /// The full Hindu Panchang for one local sunrise → next sunrise day. `date` is any instant in
    /// the local calendar day wanted; the time is ignored.
    ///
    /// `None` when the Hindu day cannot be formed: the local calendar day holds no sunrise (polar
    /// night or polar day, including the day each ends, or a fixed offset far from the location's
    /// solar time), or no sunset and next sunrise follow within two days (the last day before polar
    /// night or polar day).
    pub fn daily_panchang(
        &self,
        date: JsDate,
        location: &GeoLocation,
        options: &PanchangOptions,
    ) -> Result<Option<DailyPanchangResult>, PanchangError> {
        panchang::get_daily_panchang(&self.ephemeris, &self.zones, date.ms(), location, options)
    }

    /// The Panchang elements active at a single instant, not over a sunrise-to-sunrise day.
    ///
    /// `None` when the last sunrise at or before the instant, which gives the vara, cannot be
    /// settled: none falls in the 26 h before it, or the last one is not followed by another within
    /// two days (polar night or polar day).
    pub fn instant_panchang(
        &self,
        date: JsDate,
        location: &GeoLocation,
        options: &InstantPanchangOptions,
    ) -> Result<Option<InstantPanchangResult>, PanchangError> {
        panchang::get_instant_panchang(&self.ephemeris, date.ms(), location, options)
    }

    /// Geocentric sidereal positions for all 9 grahas. `INVALID_DATE` past the range of
    /// JavaScript's `Date`.
    ///
    /// `nakshatra_name` and `rashi_name` give the names in the result from an index, 0 = Ashwini
    /// and 0 = Mesha. Without them a name is the index as text; the charts have names in the
    /// language of their options.
    pub fn planetary_positions(
        &self,
        at: JsDate,
        ayanamsa: AyanamsaType,
        nakshatra_name: Option<&dyn Fn(i32) -> Text>,
        rashi_name: Option<&dyn Fn(i32) -> Text>,
        node_type: NodeType,
    ) -> Result<PlanetaryPositions, PanchangError> {
        planets::compute_planetary_positions(
            &self.ephemeris,
            at.ms(),
            ayanamsa,
            nakshatra_name.unwrap_or(&index_as_text),
            rashi_name.unwrap_or(&index_as_text),
            node_type,
        )
    }

    /// Natal D1 (Rashi) chart: sidereal lagna, bhava cusps, 9 grahas. Whole-sign houses by default.
    pub fn rashi_chart(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        options: &BirthChartOptions,
    ) -> Result<BirthChart, PanchangError> {
        charts::compute_rashi_chart(&self.ephemeris, birth.ms(), location, options)
    }

    /// D9 (Navamsa) chart: nine 3°20' arcs per rashi, whole-sign houses from the navamsa lagna.
    pub fn navamsa(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        options: &BirthChartOptions,
    ) -> Result<DivisionalChart, PanchangError> {
        charts::compute_navamsa(&self.ephemeris, birth.ms(), location, options)
    }

    /// A divisional (varga) chart per the BPHS Ch. 6 rules, whole-sign anchored to its own
    /// divisional lagna.
    pub fn divisional_chart(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        divisional: Divisional,
        options: &BirthChartOptions,
    ) -> Result<DivisionalChart, PanchangError> {
        divisionals::compute_divisional_chart(
            &self.ephemeris,
            birth.ms(),
            location,
            divisional,
            options,
        )
    }

    /// The 12 house cusps (bhavas): whole-sign (default), equal, Placidus.
    ///
    /// `CIRCUMPOLAR` when a Placidus intermediate cusp is circumpolar and `PLACIDUS_DIVERGED` when
    /// its iteration does not settle; both happen only beyond the polar circles (|φ| > 90° - ε,
    /// about 66.56°), where whole-sign and equal still work.
    pub fn bhava(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        options: &BirthChartOptions,
    ) -> Result<BhavaChart, PanchangError> {
        bhava::compute_bhava(&self.ephemeris, birth.ms(), location, options)
    }

    /// Prashna (horary) chart for the moment a question is asked, with KP defaults (`PlacidusKp`
    /// houses, `Krishnamurti` ayanamsa) that `options` can override.
    pub fn prashna_chart(
        &self,
        question: JsDate,
        location: &GeoLocation,
        options: &BirthChartOptions,
    ) -> Result<BirthChart, PanchangError> {
        prashna::compute_prashna_chart(&self.ephemeris, question.ms(), location, options)
    }

    /// KP cuspal sub-lords for the 12 Placidus-KP cusps; the house system is forced to `PlacidusKp`
    /// over any caller value, and the ayanamsa defaults to `Krishnamurti`.
    pub fn kp_cuspal_sub_lords(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        options: &BirthChartOptions,
    ) -> Result<KpCuspalSubLords, PanchangError> {
        kp_sub_lord::compute_kp_cuspal_sub_lords(&self.ephemeris, birth.ms(), location, options)
    }

    /// Lagna (ascendant): the sidereal ecliptic longitude rising on the eastern horizon. Meeus,
    /// *Astronomical Algorithms* 2nd ed. eq. 13.6, less ayanamsa.
    pub fn lagna(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        ayanamsa: AyanamsaType,
        lang: Language,
    ) -> Result<LagnaInfo, PanchangError> {
        lagna::compute_lagna(&self.ephemeris, birth.ms(), location, ayanamsa, lang)
    }

    /// Hora Lagna: 30 deg/hour (one rashi per hour) from sunrise, BPHS Ch. 4.
    pub fn hora_lagna(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        ayanamsa: AyanamsaType,
        lang: Language,
    ) -> Result<LagnaInfo, PanchangError> {
        lagna::compute_hora_lagna(&self.ephemeris, birth.ms(), location, ayanamsa, lang)
    }

    /// Ghati Lagna: one rashi per ghatika (24 min) from sunrise, 75 deg/hour.
    pub fn ghati_lagna(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        ayanamsa: AyanamsaType,
        lang: Language,
    ) -> Result<LagnaInfo, PanchangError> {
        lagna::compute_ghati_lagna(&self.ephemeris, birth.ms(), location, ayanamsa, lang)
    }

    /// Bhava Lagna: one rashi per 5 ghatikas (2 h) from sunrise, 15 deg/hour.
    pub fn bhava_lagna(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        ayanamsa: AyanamsaType,
        lang: Language,
    ) -> Result<LagnaInfo, PanchangError> {
        lagna::compute_bhava_lagna(&self.ephemeris, birth.ms(), location, ayanamsa, lang)
    }

    /// Sripati Lagna: cusp 1 of the Sripati Paddhati, which trisects each of the four ASC/IC/DSC/MC
    /// quadrants into the 12 bhava madhyas (BPHS Ch. 5). This is the lagna itself;
    /// [`sripati_lagna_with_cusps`](Session::sripati_lagna_with_cusps) gives the 12 as well.
    pub fn sripati_lagna(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        ayanamsa: AyanamsaType,
        lang: Language,
    ) -> Result<LagnaInfo, PanchangError> {
        lagna::compute_sripati_lagna(&self.ephemeris, birth.ms(), location, ayanamsa, lang)
    }

    /// [`sripati_lagna`](Session::sripati_lagna) and the 12 bhava madhyas.
    pub fn sripati_lagna_with_cusps(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        ayanamsa: AyanamsaType,
        lang: Language,
    ) -> Result<SripatiLagnaInfo, PanchangError> {
        lagna::compute_sripati_lagna_with_cusps(
            &self.ephemeris,
            birth.ms(),
            location,
            ayanamsa,
            lang,
        )
    }

    /// The seven Upagrahas: Gulika is the ascendant at the *start* of Saturn's one-eighth day or
    /// night segment, Mandi at its *midpoint*, the other five fixed offsets from the sidereal Sun.
    ///
    /// Houses are whole-sign from the natal lagna whatever `options.house_system` says.
    /// `NO_SUNRISE` or `NO_SUNSET` where the Sun does not rise or set.
    pub fn upagrahas(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        options: &BirthChartOptions,
    ) -> Result<Upagrahas, PanchangError> {
        upagrahas::compute_upagrahas(&self.ephemeris, birth.ms(), location, options)
    }

    /// Shadbala: six-fold strength of the seven visible grahas, in Virupas (60 V = 1 Rupa), per
    /// BPHS Ch. 27. `NO_SUNRISE` or `NO_SUNSET` where the Sun does not rise or set.
    pub fn shadbala(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        options: &BirthChartOptions,
    ) -> Result<ShadbalaResult, PanchangError> {
        shadbala::compute_shadbala(&self.ephemeris, birth.ms(), location, options)
    }

    /// Bhava Bala, the per-house strength in Virupas, BPHS Ch. 27: Bhavadhipati + Bhava Dik + Bhava
    /// Drik + Bhavasthana. Errors as in [`shadbala`](Session::shadbala).
    pub fn bhava_bala(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        options: &BirthChartOptions,
    ) -> Result<BhavaBalaResult, PanchangError> {
        shadbala::compute_bhava_bala(&self.ephemeris, birth.ms(), location, options)
    }

    /// [`vimshottari_dasha`](crate::vimshottari_dasha) with the sidereal Moon longitude computed
    /// from the birth instant.
    pub fn vimshottari_dasha_from_birth(
        &self,
        birth: JsDate,
        ayanamsa: AyanamsaType,
        as_of: JsDate,
    ) -> Result<VimshottariDashaResult, PanchangError> {
        dasha::compute_vimshottari_dasha_from_birth(
            &self.ephemeris,
            birth.ms(),
            ayanamsa,
            as_of.ms(),
        )
    }

    /// Chara (Jaimini) Dasha from birth: twelve rashi periods from the lagna's rashi, always
    /// running forward, each lasting its [`CHARA_RASHI_YEARS`](crate::CHARA_RASHI_YEARS) entry.
    /// `current_index` is as of `as_of`.
    ///
    /// A fixed scheme: the chart only picks the starting rashi. It is not the Chara dasha of K.N.
    /// Rao or P.V.R. Narasimha Rao, whose years come from each sign's lord and whose direction
    /// depends on the chart.
    pub fn chara_dasha(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        ayanamsa: AyanamsaType,
        as_of: JsDate,
    ) -> Result<CharaDashaResult, PanchangError> {
        dasha::compute_chara_dasha(&self.ephemeris, birth.ms(), location, ayanamsa, as_of.ms())
    }

    /// Narayan-style Jaimini Dasha: a Chara skeleton run in the direction set by the lagna's pada
    /// parity, each rashi taking its fixed [`CHARA_RASHI_YEARS`](crate::CHARA_RASHI_YEARS) entry.
    /// `current_index` is as of `as_of`.
    pub fn narayan_dasha(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        ayanamsa: AyanamsaType,
        as_of: JsDate,
    ) -> Result<NarayanDashaResult, PanchangError> {
        dasha::compute_narayan_dasha(&self.ephemeris, birth.ms(), location, ayanamsa, as_of.ms())
    }

    /// [`narayan_dasha`](Session::narayan_dasha) by Sanjay Rath's sign-to-lord-distance rules
    /// instead of the fixed years. A lord in its own rashi gives 12.
    pub fn narayan_dasha_variable(
        &self,
        birth: JsDate,
        location: &GeoLocation,
        ayanamsa: AyanamsaType,
        as_of: JsDate,
    ) -> Result<NarayanDashaResult, PanchangError> {
        dasha::compute_narayan_dasha_variable(
            &self.ephemeris,
            birth.ms(),
            location,
            ayanamsa,
            as_of.ms(),
        )
    }

    /// Sade Sati status at `as_of`: active while Saturn transits {M−1, M, M+1} for the natal Moon
    /// rashi M (`natal_moon_rashi`, 0..11), to ±7-day precision.
    pub fn sade_sati(
        &self,
        natal_moon_rashi: i32,
        as_of: JsDate,
        ayanamsa: AyanamsaType,
    ) -> Result<SadeSatiInfo, PanchangError> {
        sade_sati::compute_sade_sati(&self.ephemeris, natal_moon_rashi, as_of.ms(), ayanamsa)
    }

    /// Varshaphala (Tajik annual horoscope) for one solar-return year: varsha lagna, Muntha, year
    /// lord and the 27 Sahams of Neelakantha's *Tajika Neelakanthi*.
    ///
    /// `year_age` is the 1-indexed solar-return year, and `location` the one for the varsha cusps,
    /// natal by classical convention. `INVALID_DATE` for a solar return after 2100, and
    /// `NO_SUNRISE` or `NO_SUNSET` where the Sun does not rise or set.
    pub fn varshaphala(
        &self,
        birth: JsDate,
        year_age: i32,
        location: &GeoLocation,
        options: &BirthChartOptions,
    ) -> Result<VarshaphalaChart, PanchangError> {
        varshaphala::compute_varshaphala(&self.ephemeris, birth.ms(), year_age, location, options)
    }

    /// Tithi-Pravesha chart for the native's `year_age`-th annual cycle, 1-indexed: 1 is the first
    /// tithi-pravesha. `INVALID_DATE` for one after 2100.
    pub fn tithi_pravesha(
        &self,
        birth: JsDate,
        year_age: i32,
        location: &GeoLocation,
        options: &BirthChartOptions,
    ) -> Result<TithiPraveshaChart, PanchangError> {
        tithi_pravesha::compute_tithi_pravesha(
            &self.ephemeris,
            birth.ms(),
            year_age,
            location,
            options,
        )
    }

    /// First sunrise at or after `search_from`; `NO_SUNRISE` when none comes within `limit_days`,
    /// under midnight sun or in polar night. 2 days are enough anywhere the Sun rises daily. A
    /// search that would reach 2^52 ms from 1970 gives `INVALID_DATE`.
    pub fn sunrise(
        &self,
        search_from: JsDate,
        location: &GeoLocation,
        limit_days: f64,
    ) -> Result<JsDate, PanchangError> {
        sunrise::compute_sunrise(&self.ephemeris, search_from.ms(), location, limit_days)
            .map(JsDate::from_ms)
    }

    /// First sunset at or after `search_from`; `NO_SUNSET` when none comes within `limit_days`,
    /// under midnight sun or in polar night. 2 days are enough anywhere the Sun sets daily. A
    /// search that would reach 2^52 ms from 1970 gives `INVALID_DATE`.
    pub fn sunset(
        &self,
        search_from: JsDate,
        location: &GeoLocation,
        limit_days: f64,
    ) -> Result<JsDate, PanchangError> {
        sunrise::compute_sunset(&self.ephemeris, search_from.ms(), location, limit_days)
            .map(JsDate::from_ms)
    }

    /// First moonrise at or after `search_from`, or `None` if none comes within `limit_days`. Some
    /// days have none, so look at least 2 days ahead. A search that would reach 2^52 ms from 1970
    /// gives `INVALID_DATE`.
    pub fn moonrise(
        &self,
        search_from: JsDate,
        location: &GeoLocation,
        limit_days: f64,
    ) -> Result<Option<JsDate>, PanchangError> {
        moonrise::get_moonrise(&self.ephemeris, search_from.ms(), location, limit_days)
            .map(|found| found.map(JsDate::from_ms))
    }

    /// First moonset at or after `search_from`, or `None` if none comes within `limit_days`. Some
    /// days have none, so look at least 2 days ahead. A search that would reach 2^52 ms from 1970
    /// gives `INVALID_DATE`.
    pub fn moonset(
        &self,
        search_from: JsDate,
        location: &GeoLocation,
        limit_days: f64,
    ) -> Result<Option<JsDate>, PanchangError> {
        moonrise::get_moonset(&self.ephemeris, search_from.ms(), location, limit_days)
            .map(|found| found.map(JsDate::from_ms))
    }

    /// Sidereal longitude of the Sun at a UTC instant, degrees in [0, 360). `INVALID_DATE` past the
    /// range of JavaScript's `Date`.
    pub fn sidereal_sun_longitude(
        &self,
        at: JsDate,
        ayanamsa: AyanamsaType,
    ) -> Result<f64, PanchangError> {
        sun::get_sidereal_sun_longitude(&self.ephemeris, at.ms(), ayanamsa)
    }

    /// Sidereal longitude of the Moon at a UTC instant, degrees in [0, 360). `INVALID_DATE` past
    /// the range of JavaScript's `Date`.
    pub fn sidereal_moon_longitude(
        &self,
        at: JsDate,
        ayanamsa: AyanamsaType,
    ) -> Result<f64, PanchangError> {
        moon::get_sidereal_moon_longitude(&self.ephemeris, at.ms(), ayanamsa)
    }

    /// Every lunar-phase event whose instant falls within `[start, end]` inclusive, ascending.
    pub fn moon_phases_in_range(
        &self,
        start: JsDate,
        end: JsDate,
    ) -> Result<Vec<MoonPhaseEvent>, PanchangError> {
        moon_phase::compute_moon_phases_in_range(&self.ephemeris, start.ms(), end.ms())
    }

    /// Every principal phase whose instant falls in local calendar year `year`, each boundary at
    /// its own offset.
    pub fn moon_phases_for_year(
        &self,
        year: i32,
        timezone: &Timezone,
    ) -> Result<Vec<MoonPhaseEvent>, PanchangError> {
        moon_phase::compute_moon_phases_for_year(&self.ephemeris, year, timezone, &self.zones)
    }

    /// Next solar eclipse whose local partial phase begins within `within_days` days after `from`
    /// with the Sun above the horizon at first or last contact from `location`, or `None`; one
    /// entirely below the horizon is skipped, not flagged.
    pub fn upcoming_solar_eclipse(
        &self,
        from: JsDate,
        location: &GeoLocation,
        within_days: f64,
        lang: Language,
    ) -> Result<Option<EclipseInfo>, PanchangError> {
        eclipse::get_upcoming_solar_eclipse(&self.ephemeris, from.ms(), location, within_days, lang)
    }

    /// Next lunar eclipse whose penumbral phase begins within `within_days` days after `from`, or
    /// `None`. `location` only sets `visible_from_location`; it never filters the result.
    pub fn upcoming_lunar_eclipse(
        &self,
        from: JsDate,
        location: &GeoLocation,
        within_days: f64,
        lang: Language,
    ) -> Result<Option<EclipseInfo>, PanchangError> {
        eclipse::get_upcoming_lunar_eclipse(&self.ephemeris, from.ms(), location, within_days, lang)
    }

    /// The next `count` eclipses after `from`, solar and lunar merged by peak. Only `from` is
    /// checked against 1900..2100: the walk is not clipped at 2100 and runs until it has `count`
    /// eclipses.
    pub fn upcoming_eclipses(
        &self,
        from: JsDate,
        location: &GeoLocation,
        count: i32,
    ) -> Result<Vec<EclipseInfo>, PanchangError> {
        yearly::get_upcoming_eclipses(
            &self.ephemeris,
            from.ms(),
            location,
            count,
            &*self.should_stop,
        )
    }

    /// The eclipse of the Hindu day `[sunrise, next_sunrise)`, or `None`: a lunar eclipse whose
    /// peak falls in the day, or a solar eclipse first seen in it (at its peak, else at first
    /// contact, else at last contact, whichever first has the Sun up), so one in progress at
    /// sunrise belongs to that sunrise's day. A syzygy shortly before sunrise is searched from 12 h
    /// earlier, since its eclipse can still peak, or first be seen, after sunrise.
    ///
    /// Without `longitudes` they are calculated directly.
    pub fn eclipse_during_day(
        &self,
        sunrise: JsDate,
        next_sunrise: JsDate,
        location: &GeoLocation,
        lang: Language,
        longitudes: Option<SyzygyLongitudes<'_>>,
    ) -> Result<Option<EclipseInfo>, PanchangError> {
        eclipse::get_eclipse_during_day(
            &self.ephemeris,
            sunrise.ms(),
            next_sunrise.ms(),
            location,
            lang,
            longitudes,
        )
    }

    /// Whether an eclipse is observable from `location` during *any* phase, not only at peak as
    /// [`EclipseInfo::visible_from_location`] reports.
    pub fn is_eclipse_visible_any_phase(
        &self,
        eclipse: &EclipseInfo,
        location: &GeoLocation,
    ) -> bool {
        eclipse::is_eclipse_visible_any_phase(&self.ephemeris, eclipse, location)
    }

    /// Every eclipse peaking in a range, sorted by `peak`; solar ones are location-filtered.
    pub fn eclipses_in_range(
        &self,
        start: JsDate,
        end: JsDate,
        location: &GeoLocation,
    ) -> Result<Vec<EclipseInfo>, PanchangError> {
        yearly::compute_eclipses_in_range(
            &self.ephemeris,
            start.ms(),
            end.ms(),
            location,
            &*self.should_stop,
        )
    }

    /// Every eclipse peaking in local calendar year `year`, as
    /// [`eclipses_in_range`](Session::eclipses_in_range) lists them.
    pub fn eclipses_for_year(
        &self,
        year: i32,
        location: &GeoLocation,
        timezone: &Timezone,
    ) -> Result<Vec<EclipseInfo>, PanchangError> {
        yearly::compute_eclipses_for_year(
            &self.ephemeris,
            &self.zones,
            year,
            location,
            timezone,
            &*self.should_stop,
        )
    }

    /// Gregorian date → Hindu lunisolar coordinates at sunrise of the calendar day containing
    /// `date` in `options.timezone`. West of UTC a UTC-midnight label names the day before; pass an
    /// instant inside the wanted local day, such as a date
    /// [`convert_hindu_to_gregorian`](Session::convert_hindu_to_gregorian) returns.
    pub fn convert_gregorian_to_hindu(
        &self,
        date: JsDate,
        location: &GeoLocation,
        options: &ConvertOptions,
    ) -> Result<HinduCalendarCoords, PanchangError> {
        convert::convert_gregorian_to_hindu(
            &self.ephemeris,
            &self.zones,
            date.ms(),
            location,
            options,
        )
    }

    /// Hindu lunisolar coordinates → Gregorian dates, each the UTC midnight that falls within a
    /// local day whose sunrise carries them (that date's own UTC midnight at or east of UTC, the
    /// next one west of it, so read them in `options.timezone`); more than one when the tithi
    /// repeats. A `vikram_samvat` whose scan window leaves 1900..2100 (or the range of JavaScript's
    /// `Date`) gives `INVALID_DATE`.
    pub fn convert_hindu_to_gregorian(
        &self,
        coords: &HinduDateCoords,
        location: &GeoLocation,
        options: &ConvertOptions,
    ) -> Result<Vec<JsDate>, PanchangError> {
        convert::convert_hindu_to_gregorian(&self.ephemeris, &self.zones, coords, location, options)
    }

    /// Kali Yuga year, incrementing at Chaitra Shukla Pratipada, not on the Gregorian anniversary.
    pub fn kali_yuga_year(&self, date: JsDate) -> Result<i32, PanchangError> {
        convert::get_kali_yuga_year(&self.ephemeris, date.ms())
    }

    /// The day the Hindu year begins: Chaitra Shukla Pratipada (the day containing it when no
    /// sunrise does, as for Ugadi), or, in Tamil Nadu, Kerala, Punjab, Bengal, Assam, Odisha and
    /// Nepal, the Mesha Sankranti day by that region's rule (Nepal's Baisakh 1: the transit's civil
    /// date; Odisha's Pana Sankranti: the same, or the next date when the transit falls later than
    /// 0.315 of the night after sunset). Either way the value is the UTC midnight that falls within
    /// that local day, the date's own UTC midnight at or east of UTC and the next one west of it,
    /// so read it in `options.timezone`.
    pub fn hindu_new_year(
        &self,
        gregorian_year: i32,
        region: FestivalRegion,
        location: &GeoLocation,
        options: &ConvertOptions,
    ) -> Result<Option<JsDate>, PanchangError> {
        convert::get_hindu_new_year(
            &self.ephemeris,
            &self.zones,
            gregorian_year,
            region,
            location,
            options,
        )
    }

    /// The Vikram and Shaka years and their samvatsaras at an instant. Both eras turn over at
    /// Chaitra Shukla Pratipada, not on 1 January.
    pub fn samvat(&self, date: JsDate) -> Result<SamvatInfo, PanchangError> {
        samvat::compute_samvat(&self.ephemeris, date.ms())
    }

    /// Smarta Ekadashi fast dates in a Gregorian year (the local calendar year in
    /// `options.timezone`); no arunodaya (Dashami-viddha) deferral. Each is the UTC midnight that
    /// falls within the local day of the fast, so read it in that zone: the UTC midnight of the
    /// fast's own date at every offset at or east of UTC, and the next UTC midnight west of it.
    pub fn ekadashi_dates_for_year(
        &self,
        year: i32,
        location: &GeoLocation,
        options: &YearlyListingOptions,
    ) -> Result<Vec<JsDate>, PanchangError> {
        yearly::compute_ekadashi_dates_for_year(
            &self.ephemeris,
            &self.zones,
            year,
            location,
            options,
            &*self.should_stop,
        )
    }

    /// All 12 Sankranti (solar transit) dates for a Gregorian year, one per rashi.
    pub fn sankrantis_for_year(
        &self,
        year: i32,
        location: &GeoLocation,
        options: &YearlyListingOptions,
    ) -> Result<Vec<SankrantiEvent>, PanchangError> {
        yearly::compute_sankrantis_for_year(
            &self.ephemeris,
            &self.zones,
            year,
            location,
            options,
            &*self.should_stop,
        )
    }

    /// Every festival emission in an inclusive range, one civil day of `options.timezone` at a
    /// time.
    pub fn festivals_in_range(
        &self,
        start: JsDate,
        end: JsDate,
        location: &GeoLocation,
        options: &YearlyListingOptions,
    ) -> Result<Vec<FestivalDay>, PanchangError> {
        yearly::compute_festivals_in_range(
            &self.ephemeris,
            &self.zones,
            start.ms(),
            end.ms(),
            location,
            options,
            &*self.should_stop,
        )
    }

    /// Every festival emission in local calendar year `year`, each day queried at its local
    /// midnight.
    pub fn festivals_for_year(
        &self,
        year: i32,
        location: &GeoLocation,
        options: &YearlyListingOptions,
    ) -> Result<Vec<FestivalDay>, PanchangError> {
        yearly::compute_festivals_for_year(
            &self.ephemeris,
            &self.zones,
            year,
            location,
            options,
            &*self.should_stop,
        )
    }

    /// Score one day against a muhurta rule; baseline 50, exclusions zero it outright. `date` is
    /// any instant within the local calendar day to evaluate. `NO_SUNRISE` when the day cannot be
    /// formed.
    pub fn score_muhurta(
        &self,
        date: JsDate,
        location: &GeoLocation,
        rule: &MuhurtaRule,
        options: &MuhurtaScoreOptions,
    ) -> Result<MuhurtaScore, PanchangError> {
        engine::score_muhurta(
            &self.ephemeris,
            &self.zones,
            date.ms(),
            location,
            rule,
            options,
        )
    }

    /// Every civil day of `options.timezone` from `start` to `end` inclusive, each at start's local
    /// time of day, best score first. Days that do not pass are left out unless
    /// `options.include_failures` is set.
    pub fn auspicious_dates_in_range(
        &self,
        rule: &MuhurtaRule,
        start: JsDate,
        end: JsDate,
        location: &GeoLocation,
        options: &MuhurtaScoreOptions,
    ) -> Result<Vec<MuhurtaDay>, PanchangError> {
        engine::compute_auspicious_dates_in_range(
            &self.ephemeris,
            &self.zones,
            rule,
            start.ms(),
            end.ms(),
            location,
            options,
            &*self.should_stop,
        )
    }

    /// Every scored day in the local calendar year `year`, each queried at its local midnight.
    pub fn auspicious_dates_for_year(
        &self,
        year: i32,
        rule: &MuhurtaRule,
        location: &GeoLocation,
        options: &MuhurtaScoreOptions,
    ) -> Result<Vec<MuhurtaDay>, PanchangError> {
        engine::compute_auspicious_dates_for_year(
            &self.ephemeris,
            &self.zones,
            year,
            rule,
            location,
            options,
            &*self.should_stop,
        )
    }

    /// Dictionary-encoded festival table for an inclusive year range; eclipses are dropped.
    pub fn build_festivals_table(
        &self,
        options: &BuildFestivalsTableOptions,
    ) -> Result<FestivalsFile, PanchangError> {
        build_festivals_table::build_festivals_table(
            &self.ephemeris,
            &self.zones,
            options,
            &*self.should_stop,
        )
    }

    /// Eclipse table for a location over an inclusive year range, bucketed by local peak date.
    pub fn build_eclipses_table(
        &self,
        options: &BuildEclipsesTableOptions,
    ) -> Result<EclipsesFile, PanchangError> {
        build_eclipses_table::build_eclipses_table(
            &self.ephemeris,
            &self.zones,
            options,
            &*self.should_stop,
        )
    }

    /// Moon-phases table for a time zone over an inclusive year range, bucketed by the local date
    /// each instant falls on.
    pub fn build_moon_phases_table(
        &self,
        options: &BuildMoonPhasesTableOptions,
    ) -> Result<MoonPhasesFile, PanchangError> {
        build_moon_phases_table::build_moon_phases_table(&self.ephemeris, &self.zones, options)
    }

    /// Muhurta table for one rule, location and year range.
    pub fn build_muhurta_table(
        &self,
        options: &BuildMuhurtaTableOptions,
    ) -> Result<MuhurtaFile, PanchangError> {
        build_muhurta_table::build_muhurta_table(
            &self.ephemeris,
            &self.zones,
            options,
            &*self.should_stop,
        )
    }
}
