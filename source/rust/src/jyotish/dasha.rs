use super::lagna::compute_lagna;
use super::planets::sidereal_graha_longitudes;
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::moon::get_sidereal_moon_longitude;
use crate::jsnum::to_text;
use crate::types::{
    AntarDasha, AyanamsaType, CharaDashaResult, CharaMahaDasha, DashaLord, GeoLocation, GrahaName,
    JsDate, Language, MahaDasha, NarayanDashaResult, NarayanDirection, NarayanMahaDasha, NodeType,
    PanchangError, PanchangErrorCode, PratyantarDasha, VimshottariDashaResult, YoginiAntarDasha,
    YoginiDashaResult, YoginiMahaDasha, YoginiName,
};
use crate::utils::angle::normalize360;
use crate::utils::constants::{nakshatra_of, NAKSHATRA_SPAN};
use crate::utils::validation::{validate_date, validate_location, Years};

/// In the order of [`DASHA_ORDER`].
pub const DASHA_YEARS: [f64; 9] = [7.0, 20.0, 6.0, 10.0, 7.0, 18.0, 16.0, 19.0, 17.0];

/// The order of [`DashaLord`] too, so a lord's place here is `lord as usize`.
pub const DASHA_ORDER: [DashaLord; 9] = [
    DashaLord::Ketu,
    DashaLord::Venus,
    DashaLord::Sun,
    DashaLord::Moon,
    DashaLord::Mars,
    DashaLord::Rahu,
    DashaLord::Jupiter,
    DashaLord::Saturn,
    DashaLord::Mercury,
];

/// [`DASHA_ORDER`] three times over.
pub const NAKSHATRA_LORD: [DashaLord; 27] = {
    let mut lords = [DashaLord::Ketu; 27];
    let mut i = 0;
    while i < lords.len() {
        lords[i] = DASHA_ORDER[i % 9];
        i += 1;
    }
    lords
};

const MS_PER_YEAR: f64 = 365.25 * 24.0 * 3600.0 * 1000.0;

/// Wraps a finite longitude into [0, 360), so 360 reads as 0 and -0.5 as 359.5; the identity on [0, 360).
fn resolve_moon_longitude(moon_sidereal_lon: f64) -> Result<f64, PanchangError> {
    if !moon_sidereal_lon.is_finite() {
        return Err(PanchangError::new(
            format!(
                "moonSiderealLon must be a finite number, got {}",
                to_text(moon_sidereal_lon)
            ),
            PanchangErrorCode::InvalidInput,
        ));
    }
    Ok(normalize360(moon_sidereal_lon))
}

/// The place in the list of the period that is running, 0 when none is.
///
/// The instant is not held to 1900 to 2100: that bound guards ephemeris accuracy, not table lookup. It is
/// checked here, after the periods are worked out, because the TypeScript refuses it last.
fn index_as_of(
    as_of: i64,
    periods: impl Iterator<Item = (JsDate, JsDate)>,
) -> Result<usize, PanchangError> {
    validate_date(as_of, Years::Any)
        .map_err(|error| PanchangError::new("Invalid asOfDate: Invalid Date", error.code()))?;
    let now = JsDate::from_ms(as_of);
    let running = |(start, end): (JsDate, JsDate)| now >= start && now < end;
    Ok({ periods }.position(running).unwrap_or(0))
}

/// `new Date(t)` for an instant known to be a valid one: a fraction is cut off towards zero.
fn date(t: f64) -> JsDate {
    JsDate::from_ms(t as i64)
}

/// A mahadasha of a cycle that starts at the Moon's nakshatra, before its lord has a name.
struct CyclePeriod {
    start_date: JsDate,
    end_date: JsDate,
    years: f64,
    sub_periods: Vec<SubPeriod>,
}

/// One mahadasha for each of `years`, the first being the balance left at birth. The antardashas of each
/// go round the same cycle from its own place in it.
///
/// Each mahadasha starts at the published end of the one before, a whole millisecond, so the sum is cut
/// at every step and not once at the end. The TypeScript has this loop in three functions, for
/// Vimshottari, Ashtottari and Yogini.
fn lay_out_cycle(
    birth_date: i64,
    elapsed_fraction: f64,
    years: &[f64],
    total_years: f64,
) -> Vec<CyclePeriod> {
    let balance_ms = (1.0 - elapsed_fraction) * years[0] * MS_PER_YEAR;
    let mut cursor = birth_date;
    (0..years.len())
        .map(|i| {
            let full_duration_ms = years[i] * MS_PER_YEAR;
            let start_date = JsDate::from_ms(cursor);
            let (duration_ms, virtual_start) = if i == 0 {
                let elapsed_ms = full_duration_ms - balance_ms;
                (balance_ms, date(birth_date as f64 - elapsed_ms))
            } else {
                (full_duration_ms, start_date)
            };
            let end_date = date(cursor as f64 + duration_ms);
            let lengths_ms: Vec<f64> = (0..years.len())
                .map(|k| (years[(i + k) % years.len()] / total_years) * full_duration_ms)
                .collect();
            cursor = end_date.ms();
            CyclePeriod {
                start_date,
                end_date,
                years: years[i],
                sub_periods: tile_sub_periods(
                    &lengths_ms,
                    virtual_start.ms() as f64,
                    start_date.ms(),
                    end_date.ms(),
                ),
            }
        })
        .collect()
}

/// The mahadashas of a cycle of planets, `order` and `years` beginning with the lord at birth.
fn maha_dashas(cycle: Vec<CyclePeriod>, order: &[DashaLord]) -> Vec<MahaDasha> {
    let maha = |(i, period): (usize, CyclePeriod)| MahaDasha {
        lord: order[i],
        start_date: period.start_date,
        end_date: period.end_date,
        years: period.years,
        antar_dashas: { period.sub_periods }
            .into_iter()
            .map(|sub| AntarDasha {
                lord: order[(i + sub.index) % order.len()],
                start_date: sub.start_date,
                end_date: sub.end_date,
            })
            .collect(),
    };
    cycle.into_iter().enumerate().map(maha).collect()
}

fn planetary_result(
    maha_dashas: Vec<MahaDasha>,
    as_of: i64,
) -> Result<VimshottariDashaResult, PanchangError> {
    let spans = maha_dashas.iter().map(|md| (md.start_date, md.end_date));
    let current_index = index_as_of(as_of, spans)?;
    Ok(VimshottariDashaResult {
        current_maha_dasha_lord: maha_dashas[current_index].lord,
        current_index: current_index as i32,
        maha_dashas,
    })
}

/// Vimshottari Dasha from birth: 9 mahadashas over 120 years, the first being the balance of the
/// birth-nakshatra lord. `current_index` is as of the instant `as_of`.
///
/// `moon_sidereal_lon` is the sidereal Moon longitude at birth in degrees, [0, 360). A finite value
/// outside that range is wrapped into it; NaN or an infinity gives `INVALID_INPUT`.
pub fn compute_vimshottari_dasha(
    birth_date: i64,
    moon_sidereal_lon: f64,
    as_of: i64,
) -> Result<VimshottariDashaResult, PanchangError> {
    let moon_sidereal_lon = resolve_moon_longitude(moon_sidereal_lon)?;
    validate_date(birth_date, Years::Supported)?;
    let nak_idx = nakshatra_of(moon_sidereal_lon);
    let deg_in_nak = moon_sidereal_lon - f64::from(nak_idx) * NAKSHATRA_SPAN;
    let elapsed_fraction = deg_in_nak / NAKSHATRA_SPAN;

    let start_lord_idx = NAKSHATRA_LORD[nak_idx as usize] as usize;
    let mut order = DASHA_ORDER;
    order.rotate_left(start_lord_idx);
    let mut years = DASHA_YEARS;
    years.rotate_left(start_lord_idx);

    let cycle = lay_out_cycle(birth_date, elapsed_fraction, &years, 120.0);
    planetary_result(maha_dashas(cycle, &order), as_of)
}

/// [`compute_vimshottari_dasha`] with the sidereal Moon longitude computed from the birth instant.
pub fn compute_vimshottari_dasha_from_birth(
    ephemeris: &Ephemeris,
    birth_date: i64,
    ayanamsa_type: AyanamsaType,
    as_of: i64,
) -> Result<VimshottariDashaResult, PanchangError> {
    let moon_sid = get_sidereal_moon_longitude(ephemeris, birth_date, ayanamsa_type)?;
    compute_vimshottari_dasha(birth_date, moon_sid, as_of)
}

/// The 9 pratyantar (third-level) dashas filling an antardasha, cycling from the antardasha lord.
///
/// The span given is split as if it were a whole antardasha, so the birth antardasha
/// (`maha_dashas[0].antar_dashas[0]`, clipped at birth) needs [`compute_vimshottari_pratyantar_in`].
/// `INVALID_DATE` for an instant past the range of JavaScript's `Date`.
pub fn compute_vimshottari_pratyantar(
    antardasha: &AntarDasha,
) -> Result<Vec<PratyantarDasha>, PanchangError> {
    let (start_ms, end_ms) = antardasha_span(antardasha)?;
    let span_ms = (end_ms - start_ms) as f64;
    Ok(build_pratyantars(
        antardasha.lord,
        span_ms,
        start_ms as f64,
        start_ms,
        end_ms,
    ))
}

/// The pratyantars of an antardasha of `maha_dasha` (only its lord is read): the full antardasha, ending
/// at `antardasha.end_date`, is split and those over before `antardasha.start_date` dropped, so the birth
/// antardasha's list starts with the pratyantar running at birth. An antardasha within a millisecond of
/// its full length gets exactly [`compute_vimshottari_pratyantar`]'s list. `INVALID_DATE` for an instant
/// past the range of JavaScript's `Date`.
pub fn compute_vimshottari_pratyantar_in(
    maha_dasha: &MahaDasha,
    antardasha: &AntarDasha,
) -> Result<Vec<PratyantarDasha>, PanchangError> {
    let (start_ms, end_ms) = antardasha_span(antardasha)?;
    let span_ms = (end_ms - start_ms) as f64;
    let full_ms = (DASHA_YEARS[antardasha.lord as usize] / 120.0)
        * (DASHA_YEARS[maha_dasha.lord as usize] * MS_PER_YEAR);
    let split_ms = if full_ms - span_ms > 1.0 {
        full_ms
    } else {
        span_ms
    };
    Ok(build_pratyantars(
        antardasha.lord,
        split_ms,
        end_ms as f64 - split_ms,
        start_ms,
        end_ms,
    ))
}

fn antardasha_span(antardasha: &AntarDasha) -> Result<(i64, i64), PanchangError> {
    let (start_ms, end_ms) = (antardasha.start_date.ms(), antardasha.end_date.ms());
    validate_date(start_ms, Years::Any)?;
    validate_date(end_ms, Years::Any)?;
    Ok((start_ms, end_ms))
}

fn build_pratyantars(
    lord: DashaLord,
    full_ms: f64,
    virtual_start_ms: f64,
    clip_start_ms: i64,
    end_ms: i64,
) -> Vec<PratyantarDasha> {
    let sub_lord = |i: usize| (lord as usize + i) % 9;
    let lengths_ms: [f64; 9] =
        std::array::from_fn(|i| (DASHA_YEARS[sub_lord(i)] / 120.0) * full_ms);
    tile_sub_periods(&lengths_ms, virtual_start_ms, clip_start_ms, end_ms)
        .into_iter()
        .map(|p| PratyantarDasha {
            lord: DASHA_ORDER[sub_lord(p.index)],
            start_date: p.start_date,
            end_date: p.end_date,
        })
        .collect()
}

/// A part of a period, by its place in the list of lengths it came from.
struct SubPeriod {
    index: usize,
    start_date: JsDate,
    end_date: JsDate,
}

/// Lays sub-periods of `lengths_ms` end to end from `virtual_start_ms`, drops those over by
/// `clip_start_ms`, starts the next there and ends the last exactly at `end_ms`, so the list tiles its
/// parent. The cursor keeps its fraction; only the published dates are cut to a millisecond.
fn tile_sub_periods(
    lengths_ms: &[f64],
    virtual_start_ms: f64,
    clip_start_ms: i64,
    end_ms: i64,
) -> Vec<SubPeriod> {
    let (clip_start_ms, end_ms) = (clip_start_ms as f64, end_ms as f64);
    let mut out = Vec::with_capacity(lengths_ms.len());
    let last = lengths_ms.len() - 1;
    let mut cursor = virtual_start_ms;
    for (index, length_ms) in lengths_ms.iter().enumerate() {
        let start = cursor;
        cursor += length_ms;
        let end = if index == last { end_ms } else { cursor };
        if end <= clip_start_ms {
            continue;
        }
        out.push(SubPeriod {
            index,
            start_date: date(if start < clip_start_ms {
                clip_start_ms
            } else {
                start
            }),
            end_date: date(end),
        });
    }
    out
}

/// Satya Acharya's eight-lord sequence (no Ketu).
pub const ASHTOTTARI_ORDER: [DashaLord; 8] = [
    DashaLord::Sun,
    DashaLord::Moon,
    DashaLord::Mars,
    DashaLord::Mercury,
    DashaLord::Saturn,
    DashaLord::Jupiter,
    DashaLord::Rahu,
    DashaLord::Venus,
];

/// In the order of [`ASHTOTTARI_ORDER`].
pub const ASHTOTTARI_YEARS: [f64; 8] = [6.0, 15.0, 8.0, 17.0, 10.0, 19.0, 12.0, 21.0];

const ASHTOTTARI_TOTAL_YEARS: f64 = 108.0;

/// The classical Ardradi allocation: nakshatra indices (0 = Ashwini) per [`ASHTOTTARI_ORDER`] lord.
pub const ASHTOTTARI_NAKSHATRA_GROUPS: [&[i32]; 8] = [
    &[5, 6, 7, 8],
    &[9, 10, 11],
    &[12, 13, 14, 15],
    &[16, 17, 18],
    &[19, 20, 21],
    &[22, 23, 24],
    &[25, 26, 0, 1],
    &[2, 3, 4],
];

/// Ashtottari Dasha from birth: a 108-year, 8-planet cycle prescribed for Krishna Paksha births.
/// `current_index` is as of the instant `as_of`.
///
/// `moon_sidereal_lon` is the sidereal Moon longitude at birth in degrees, [0, 360). A finite value
/// outside that range is wrapped into it; NaN or an infinity gives `INVALID_INPUT`.
pub fn compute_ashtottari_dasha(
    birth_date: i64,
    moon_sidereal_lon: f64,
    as_of: i64,
) -> Result<VimshottariDashaResult, PanchangError> {
    let moon_sidereal_lon = resolve_moon_longitude(moon_sidereal_lon)?;
    validate_date(birth_date, Years::Supported)?;
    let nak_idx = nakshatra_of(moon_sidereal_lon);
    let deg_in_nak = moon_sidereal_lon - f64::from(nak_idx) * NAKSHATRA_SPAN;
    let elapsed_in_nak = deg_in_nak / NAKSHATRA_SPAN;

    let place = |(lord, group): (usize, &&[i32])| {
        let pos_in_group = group.iter().position(|&n| n == nak_idx)?;
        Some((lord, pos_in_group, group.len()))
    };
    let (lord_idx, pos_in_group, group_len) = ASHTOTTARI_NAKSHATRA_GROUPS
        .iter()
        .enumerate()
        .find_map(place)
        .expect("the groups hold all 27 nakshatras");
    let elapsed_in_lord = (pos_in_group as f64 + elapsed_in_nak) / group_len as f64;

    let mut order = ASHTOTTARI_ORDER;
    order.rotate_left(lord_idx);
    let mut years = ASHTOTTARI_YEARS;
    years.rotate_left(lord_idx);

    let cycle = lay_out_cycle(birth_date, elapsed_in_lord, &years, ASHTOTTARI_TOTAL_YEARS);
    planetary_result(maha_dashas(cycle, &order), as_of)
}

/// In the order of [`YOGINI_ORDER`].
pub const YOGINI_YEARS: [f64; 8] = [1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0];

/// The order of [`YoginiName`] too, so a Yogini's place here is `yogini as usize`.
pub const YOGINI_ORDER: [YoginiName; 8] = [
    YoginiName::Mangala,
    YoginiName::Pingala,
    YoginiName::Dhanya,
    YoginiName::Bhramari,
    YoginiName::Bhadrika,
    YoginiName::Ulka,
    YoginiName::Siddha,
    YoginiName::Sankata,
];

/// In the order of [`YOGINI_ORDER`].
pub const YOGINI_PLANET: [DashaLord; 8] = [
    DashaLord::Moon,
    DashaLord::Sun,
    DashaLord::Jupiter,
    DashaLord::Mars,
    DashaLord::Mercury,
    DashaLord::Saturn,
    DashaLord::Venus,
    DashaLord::Rahu,
];

const YOGINI_TOTAL_YEARS: f64 = 36.0;

/// Yogini Dasha from birth: a 36-year cycle of eight Yoginis (Sanjay Rath, *Yogini Dashas*).
/// `current_index` is as of the instant `as_of`.
///
/// `moon_sidereal_lon` is the sidereal Moon longitude at birth in degrees, [0, 360). A finite value
/// outside that range is wrapped into it; NaN or an infinity gives `INVALID_INPUT`.
pub fn compute_yogini_dasha(
    birth_date: i64,
    moon_sidereal_lon: f64,
    as_of: i64,
) -> Result<YoginiDashaResult, PanchangError> {
    let moon_sidereal_lon = resolve_moon_longitude(moon_sidereal_lon)?;
    validate_date(birth_date, Years::Supported)?;
    let nak_idx = nakshatra_of(moon_sidereal_lon);
    let deg_in_nak = moon_sidereal_lon - f64::from(nak_idx) * NAKSHATRA_SPAN;
    let elapsed_fraction = deg_in_nak / NAKSHATRA_SPAN;

    let start_yogini_idx = (nak_idx as usize + 3) % 8;
    let mut years = YOGINI_YEARS;
    years.rotate_left(start_yogini_idx);

    let yogini_at = |i: usize| YOGINI_ORDER[(start_yogini_idx + i) % 8];
    let maha_dashas: Vec<YoginiMahaDasha> =
        lay_out_cycle(birth_date, elapsed_fraction, &years, YOGINI_TOTAL_YEARS)
            .into_iter()
            .enumerate()
            .map(|(i, period)| YoginiMahaDasha {
                yogini: yogini_at(i),
                lord: YOGINI_PLANET[yogini_at(i) as usize],
                start_date: period.start_date,
                end_date: period.end_date,
                years: period.years,
                antar_dashas: { period.sub_periods }
                    .into_iter()
                    .map(|sub| YoginiAntarDasha {
                        yogini: yogini_at(i + sub.index),
                        lord: YOGINI_PLANET[yogini_at(i + sub.index) as usize],
                        start_date: sub.start_date,
                        end_date: sub.end_date,
                    })
                    .collect(),
            })
            .collect();

    let spans = maha_dashas.iter().map(|md| (md.start_date, md.end_date));
    let current_index = index_as_of(as_of, spans)?;
    Ok(YoginiDashaResult {
        current_yogini: maha_dashas[current_index].yogini,
        current_index: current_index as i32,
        maha_dashas,
    })
}

/// Per-rashi Chara years, fixed by modality whatever the chart: movable 9, fixed 8, dual 7 (96 in all).
/// Not the Jaimini count (J.S. 1.1.28: signs from the rashi to its lord, less one) of K.N. Rao's Chara or
/// Sanjay Rath's Narayana dasha; [`compute_narayan_dasha_variable`] implements that.
pub const CHARA_RASHI_YEARS: [f64; 12] =
    [9.0, 8.0, 7.0, 9.0, 8.0, 7.0, 9.0, 8.0, 7.0, 9.0, 8.0, 7.0];

const CHARA_RASHI_LORD: [DashaLord; 12] = [
    DashaLord::Mars,
    DashaLord::Venus,
    DashaLord::Mercury,
    DashaLord::Moon,
    DashaLord::Sun,
    DashaLord::Mercury,
    DashaLord::Venus,
    DashaLord::Mars,
    DashaLord::Jupiter,
    DashaLord::Saturn,
    DashaLord::Saturn,
    DashaLord::Jupiter,
];

/// Chara (Jaimini) Dasha from birth: twelve rashi periods from the lagna's rashi, always running forward,
/// each lasting its [`CHARA_RASHI_YEARS`] entry. `current_index` is as of the instant `as_of`.
///
/// A fixed scheme: the chart only picks the starting rashi. It is not the Chara dasha of K.N. Rao or
/// P.V.R. Narasimha Rao, whose years come from each sign's lord and whose direction depends on the chart.
pub fn compute_chara_dasha(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    ayanamsa: AyanamsaType,
    as_of: i64,
) -> Result<CharaDashaResult, PanchangError> {
    validate_date(birth_date, Years::Supported)?;
    validate_location(location)?;

    let lagna = compute_lagna(ephemeris, birth_date, location, ayanamsa, Language::En)?;
    let start_rashi = lagna.rashi.index;

    let mut cursor = JsDate::from_ms(birth_date);
    let maha_dashas: Vec<CharaMahaDasha> = (0..12)
        .map(|i| {
            let rashi = (start_rashi + i) % 12;
            let years = CHARA_RASHI_YEARS[rashi as usize];
            let start_date = cursor;
            cursor = date(start_date.ms() as f64 + years * MS_PER_YEAR);
            CharaMahaDasha {
                rashi,
                lord: CHARA_RASHI_LORD[rashi as usize],
                start_date,
                end_date: cursor,
                years,
            }
        })
        .collect();

    let spans = maha_dashas.iter().map(|md| (md.start_date, md.end_date));
    let current_index = index_as_of(as_of, spans)?;
    Ok(CharaDashaResult {
        current_index: current_index as i32,
        current_rashi: maha_dashas[current_index].rashi,
        maha_dashas,
    })
}

/// Vishama-pada rashis (first navamsa in a movable sign), whose cycle runs forward from lagna.
pub const VISHAMA_PADA_RASHIS: [i32; 6] = [0, 1, 2, 6, 7, 8];

/// Sama-pada (even-padi) rashis, whose cycle runs backward from lagna.
pub const SAMA_PADA_RASHIS: [i32; 6] = [3, 4, 5, 9, 10, 11];

/// Narayan-style Jaimini Dasha: a Chara skeleton run in the direction set by the lagna's pada parity, each
/// rashi taking its fixed [`CHARA_RASHI_YEARS`] entry. `current_index` is as of the instant `as_of`.
pub fn compute_narayan_dasha(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    ayanamsa: AyanamsaType,
    as_of: i64,
) -> Result<NarayanDashaResult, PanchangError> {
    narayan_dasha(ephemeris, birth_date, location, ayanamsa, false, as_of)
}

/// [`compute_narayan_dasha`] by Sanjay Rath's sign-to-lord-distance rules instead of the fixed years (a
/// lord in its own rashi gives 12): what the TypeScript does for `{ duration: 'variable' }`.
pub fn compute_narayan_dasha_variable(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    ayanamsa: AyanamsaType,
    as_of: i64,
) -> Result<NarayanDashaResult, PanchangError> {
    narayan_dasha(ephemeris, birth_date, location, ayanamsa, true, as_of)
}

fn narayan_dasha(
    ephemeris: &Ephemeris,
    birth_date: i64,
    location: &GeoLocation,
    ayanamsa: AyanamsaType,
    variable: bool,
    as_of: i64,
) -> Result<NarayanDashaResult, PanchangError> {
    validate_date(birth_date, Years::Supported)?;
    validate_location(location)?;

    let lagna = compute_lagna(ephemeris, birth_date, location, ayanamsa, Language::En)?;
    let starting_rashi = lagna.rashi.index;
    let direction = if VISHAMA_PADA_RASHIS.contains(&starting_rashi) {
        NarayanDirection::Forward
    } else {
        NarayanDirection::Backward
    };

    let years_of: [f64; 12] = if variable {
        variable_durations(ephemeris, birth_date, ayanamsa)?
    } else {
        CHARA_RASHI_YEARS
    };

    let mut cursor = JsDate::from_ms(birth_date);
    let maha_dashas: Vec<NarayanMahaDasha> = (0..12)
        .map(|i| {
            let rashi = match direction {
                NarayanDirection::Forward => (starting_rashi + i) % 12,
                NarayanDirection::Backward => (starting_rashi - i + 12) % 12,
            };
            let years = years_of[rashi as usize];
            let start_date = cursor;
            cursor = date(start_date.ms() as f64 + years * MS_PER_YEAR);
            NarayanMahaDasha {
                rashi,
                lord: CHARA_RASHI_LORD[rashi as usize],
                start_date,
                end_date: cursor,
                years,
            }
        })
        .collect();

    let spans = maha_dashas.iter().map(|md| (md.start_date, md.end_date));
    let current_index = index_as_of(as_of, spans)?;
    Ok(NarayanDashaResult {
        direction,
        starting_rashi,
        current_index: current_index as i32,
        current_rashi: maha_dashas[current_index].rashi,
        maha_dashas,
    })
}

/// In the order of [`GrahaName`]. Manteswara convention (Sanjay Rath, Phalita Dasa): Rahu exalted in
/// Gemini, not Taurus as in `dignity.rs`.
const NARAYAN_EXALTATION_RASHI: [i32; 9] = [0, 1, 9, 5, 3, 11, 6, 2, 8];
const NARAYAN_DEBILITATION_RASHI: [i32; 9] = [6, 7, 3, 11, 9, 5, 0, 8, 2];

const RASHI_PRIMARY_LORD: [GrahaName; 12] = [
    GrahaName::Mars,
    GrahaName::Venus,
    GrahaName::Mercury,
    GrahaName::Moon,
    GrahaName::Sun,
    GrahaName::Mercury,
    GrahaName::Venus,
    GrahaName::Mars,
    GrahaName::Jupiter,
    GrahaName::Saturn,
    GrahaName::Saturn,
    GrahaName::Jupiter,
];

/// Rasi Drishti (Sanjay Rath, *Narayana Dasa* Table 4): each sign aspects exactly 3 others.
fn rasi_drishti(aspecting_rashi: i32, target_rashi: i32) -> bool {
    if aspecting_rashi == target_rashi {
        return false;
    }
    if (aspecting_rashi + 1) % 12 == target_rashi || (target_rashi + 1) % 12 == aspecting_rashi {
        return false;
    }
    // Modality per rashi: 0 = movable, 1 = fixed, 2 = dual.
    match aspecting_rashi % 3 {
        2 => target_rashi % 3 == 2,
        0 => target_rashi % 3 == 1,
        _ => target_rashi % 3 == 0,
    }
}

fn inclusive_sign_count(src: i32, dst: i32, anti: bool) -> i32 {
    if anti {
        ((src - dst + 12) % 12) + 1
    } else {
        ((dst - src + 12) % 12) + 1
    }
}

/// The rashi each graha is in, in the order of [`GrahaName`].
type PlanetRashis = [i32; 9];

fn planets_in_rashi(planet_rashi: &PlanetRashis, rashi: i32) -> usize {
    planet_rashi.iter().filter(|&&r| r == rashi).count()
}

/// Mercury, Jupiter and the rashi's own lord, those that aspect the rashi. One that is the lord too counts
/// twice.
fn count_mjl_aspect_factors(rashi: i32, planet_rashi: &PlanetRashis) -> usize {
    let own_lord = RASHI_PRIMARY_LORD[rashi as usize];
    [GrahaName::Mercury, GrahaName::Jupiter, own_lord]
        .into_iter()
        .filter(|&planet| rasi_drishti(planet_rashi[planet as usize], rashi))
        .count()
}

/// Whether `rashi_b` is the stronger; on a tie `rashi_a` is taken.
fn second_is_stronger(rashi_a: i32, rashi_b: i32, planet_rashi: &PlanetRashis) -> bool {
    let strength = |rashi| {
        (
            planets_in_rashi(planet_rashi, rashi),
            count_mjl_aspect_factors(rashi, planet_rashi),
        )
    };
    strength(rashi_b) > strength(rashi_a)
}

/// Sanjay Rath's variable-duration rules (*Narayana Dasa*): the years of each rashi.
fn variable_durations(
    ephemeris: &Ephemeris,
    birth_date: i64,
    ayanamsa: AyanamsaType,
) -> Result<[f64; 12], PanchangError> {
    let planet_rashi: PlanetRashis =
        sidereal_graha_longitudes(ephemeris, birth_date, ayanamsa, NodeType::Mean)?
            .map(|lon| (lon / 30.0).floor() as i32);

    let duration_for = |rashi: i32| -> i32 {
        let (lord_a, lord_b) = match rashi {
            7 => (GrahaName::Mars, GrahaName::Ketu),
            10 => (GrahaName::Saturn, GrahaName::Rahu),
            _ => {
                let lord = RASHI_PRIMARY_LORD[rashi as usize];
                return base_and_adjust(rashi, lord, planet_rashi[lord as usize]);
            }
        };
        let ra = planet_rashi[lord_a as usize];
        let rb = planet_rashi[lord_b as usize];

        if ra == rashi && rb == rashi {
            return 12;
        }
        let takes_b = if ra == rb {
            false
        } else if ra == rashi {
            true
        } else if rb == rashi {
            false
        } else {
            second_is_stronger(ra, rb, &planet_rashi)
        };
        if takes_b {
            base_and_adjust(rashi, lord_b, rb)
        } else {
            base_and_adjust(rashi, lord_a, ra)
        }
    };

    Ok(std::array::from_fn(|rashi| {
        f64::from(duration_for(rashi as i32))
    }))
}

/// Rule 2 counts a lord in the rashi itself round the whole zodiac, 13 - 1 = 12; Rule 3(b) caps exalted
/// Mercury in Virgo at 12. The floor is never crossed: the least is 0, Jupiter debilitated in Capricorn
/// for Sagittarius.
fn base_and_adjust(rashi: i32, lord: GrahaName, lord_rashi: i32) -> i32 {
    let anti = !VISHAMA_PADA_RASHIS.contains(&rashi);
    let mut years = if lord_rashi == rashi {
        12
    } else {
        inclusive_sign_count(rashi, lord_rashi, anti) - 1
    };
    if NARAYAN_EXALTATION_RASHI[lord as usize] == lord_rashi {
        years += 1;
    } else if NARAYAN_DEBILITATION_RASHI[lord as usize] == lord_rashi {
        years -= 1;
    }
    years.clamp(0, 12)
}
