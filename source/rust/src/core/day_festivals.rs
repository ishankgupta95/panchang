use std::cell::OnceCell;

use super::festivals::{
    compute_festivals, ByRule, DayGeometry, FestivalComputeContext, FestivalDateRule, Few,
    JanmashtamiNishita, KalaDay, KalaSamples, MonthOfDay,
};
use super::tithi::get_tithi_index_from_lons;
use crate::astronomy::eclipse::{
    get_upcoming_lunar_eclipse, is_body_above_horizon, LUNAR_SUTAK_MS,
};
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::horizon::HorizonBody;
use crate::astronomy::lunation::search_moon_phase;
use crate::astronomy::moonrise::get_moonrise;
use crate::astronomy::sunrise::{compute_sunrise, compute_sunset, DEFAULT_LIMIT_DAYS};
use crate::i18n::resolver::{resolve_festival_name, resolve_masa_name};
use crate::types::unlocalized::UtcWindow;
use crate::types::{
    ChandraMasaInfo, FestivalInfo, FestivalRegion, GeoLocation, JsDate, Language, PanchangError,
    PanchangErrorCode,
};
use crate::utils::angle::normalize360;
use crate::utils::constants::{nakshatra_of, rashi_of, TOTAL_TITHIS};
use crate::utils::timezone::{get_local_midnight_utc, utc_to_local_display};

const HOUR_MS: i64 = 3_600_000;
const DAY_MS: i64 = 86_400_000;

pub struct DayFestivalInputs<'a> {
    pub sunrise: i64,
    pub sunset: i64,
    pub next_sunrise: i64,
    pub location: &'a GeoLocation,
    pub offset_minutes: i32,
    pub tithi_index_at_sunrise: i32,
    pub sidereal_moon_at_sunrise: f64,
    pub sidereal_sun_at_sunrise: f64,
    pub vara_index: i32,
    pub chandramasa: &'a ChandraMasaInfo,
    /// Lazy: costs a bounding-new-moon search, and only a kshaya Shukla Pratipada reads it.
    pub next_day_masa: &'a dyn Fn() -> Result<MonthOfDay, PanchangError>,
    /// Lazy: the amanta month today's lunation swallows, or `None`.
    pub lost_masa_index: &'a dyn Fn() -> Result<Option<i32>, PanchangError>,
    /// Lazy: whether the lunation after today's is adhika.
    pub is_next_masa_adhika: &'a dyn Fn() -> Result<bool, PanchangError>,
    pub lang: Language,
    pub region: FestivalRegion,
    /// First moonrise at/after local midnight, or `None` when there is none.
    pub moonrise: Option<i64>,
    pub bhadra: Option<UtcWindow>,
    pub get_moon: &'a dyn Fn(i64) -> f64,
    pub get_sun: &'a dyn Fn(i64) -> f64,
}

/// `new Date(from + (span * num) / den)`, which cuts the fraction off.
fn part(from: i64, span: i64, num: i64, den: i64) -> i64 {
    (from as f64 + (span * num) as f64 / den as f64) as i64
}

/// `new Date((a + b) / 2)`.
fn midpoint(a: i64, b: i64) -> i64 {
    ((a + b) as f64 / 2.0) as i64
}

/// The instants a day's kalas are sampled at. Each kala is anchored near its END, so a tithi that only
/// just entered it does not count as "pervading" it.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct KalaAnchors {
    pub madhyahna: i64,
    pub aparahna: i64,
    pub pradosha: i64,
    pub nishita: i64,
    pub arunodaya: i64,
    pub madhyahna_start: i64,
    pub aparahna_start: i64,
    pub pradosha_start: i64,
    pub nishita_start: i64,
}

impl KalaAnchors {
    pub fn of(sunrise: i64, sunset: i64, next_sunrise: i64) -> KalaAnchors {
        let day_length = sunset - sunrise;
        KalaAnchors {
            madhyahna: part(sunrise, day_length, 1, 2),
            aparahna: part(sunrise, day_length, 8, 10),
            pradosha: sunset + 60 * 60_000,
            nishita: midpoint(sunset, next_sunrise),
            arunodaya: sunrise - 96 * 60_000,
            madhyahna_start: part(sunrise, day_length, 1, 4),
            aparahna_start: part(sunrise, day_length, 3, 5),
            pradosha_start: sunset,
            nishita_start: (sunset as f64 + (next_sunrise - sunset) as f64 * 0.3) as i64,
        }
    }
}

/// `at` over the start and the end of a day's madhyahna and aparahna.
fn samples_of_day(sunrise: i64, sunset: i64, at: &dyn Fn(i64) -> i32) -> KalaSamples {
    use FestivalDateRule::{Aparahna, Madhyahna};
    let span = sunset - sunrise;
    KalaSamples {
        start: ByRule::of(&[
            (Madhyahna, at(part(sunrise, span, 1, 4))),
            (Aparahna, at(part(sunrise, span, 3, 5))),
        ]),
        end: ByRule::of(&[
            (Madhyahna, at(part(sunrise, span, 1, 2))),
            (Aparahna, at(part(sunrise, span, 8, 10))),
        ]),
    }
}

/// The Sun's entry into Mithuna in most Odia almanacs, 2016-06-15 07:52 IST (Bhagyajyoti almanac). They use
/// the classical Sun, hours behind the modern one (8 h in 2016) and a little later each year, so the modern
/// transit gives the wrong day in some years. Almanacs differ among themselves by about an hour.
const ODIA_MITHUNA_TRANSIT_MS: i64 = 1_465_957_320_000;
/// 1577917828 days in 4320000 years.
const SIDDHANTIC_YEAR_MS: i64 = 31_558_356_560;

/// Where the Odia calendar cuts the night for a Sankranti: 22:00 local mean time, kept within the night. A
/// later transit is the next day's, Makara included. Fitted to its published dates; no source states it.
pub fn odia_sankranti_cut_ms(sunset: i64, next_sunrise: i64, location: &GeoLocation) -> i64 {
    let mean_time = (location.longitude * 240_000.0) as i64;
    let date = (sunset + mean_time).div_euclid(DAY_MS) * DAY_MS;
    sunset.max(next_sunrise.min(date + 22 * HOUR_MS - mean_time))
}

const PURI: GeoLocation = GeoLocation {
    latitude: 19.8135,
    longitude: 85.8312,
    elevation: None,
};
const IST_MS: i64 = 330 * 60_000;

/// The yearly return of that transit nearest to `ms`.
fn odia_mithuna_transit_near(ms: i64) -> i64 {
    let years = ((ms - ODIA_MITHUNA_TRANSIT_MS) as f64 / SIDDHANTIC_YEAR_MS as f64 + 0.5).floor();
    ODIA_MITHUNA_TRANSIT_MS + years as i64 * SIDDHANTIC_YEAR_MS
}

/// The date of Raja Sankranti nearest to `near`, as that date's UTC midnight: the day, from sunrise to sunrise,
/// that holds the transit. The sunrise is Puri's wherever the caller is, because Odisha keeps one date.
fn raja_sankranti_date(ephemeris: &Ephemeris, near: i64) -> Result<i64, PanchangError> {
    let transit = odia_mithuna_transit_near(near);
    let date = (transit + IST_MS).div_euclid(DAY_MS) * DAY_MS;
    let sunrise = compute_sunrise(ephemeris, date - IST_MS, &PURI, DEFAULT_LIMIT_DAYS)?;
    Ok(if transit < sunrise {
        date - DAY_MS
    } else {
        date
    })
}

/// The value, or `None` where the Sun does not rise or set.
fn unless_polar<T>(result: Result<T, PanchangError>) -> Result<Option<T>, PanchangError> {
    match result {
        Ok(value) => Ok(Some(value)),
        Err(e) if is_polar_rise_set(&e) => Ok(None),
        Err(e) => Err(e),
    }
}

pub fn compute_day_festivals(
    ephemeris: &Ephemeris,
    input: &DayFestivalInputs<'_>,
) -> Result<Vec<FestivalInfo>, PanchangError> {
    use FestivalDateRule::{Aparahna, Chandrodaya, Madhyahna, Nishita, Pradosha};
    let &DayFestivalInputs {
        sunrise,
        sunset,
        next_sunrise,
        location,
        offset_minutes,
        tithi_index_at_sunrise,
        sidereal_moon_at_sunrise,
        sidereal_sun_at_sunrise,
        vara_index,
        chandramasa,
        next_day_masa,
        lost_masa_index,
        is_next_masa_adhika,
        lang,
        region,
        moonrise,
        ref bhadra,
        get_moon,
        get_sun,
    } = input;
    let sunrise_from = |ms: i64| compute_sunrise(ephemeris, ms, location, DEFAULT_LIMIT_DAYS);
    let sunset_from = |ms: i64| compute_sunset(ephemeris, ms, location, DEFAULT_LIMIT_DAYS);
    let moonrise_from = |ms: i64| get_moonrise(ephemeris, ms, location, DEFAULT_LIMIT_DAYS);
    let tithi_at = |ms: i64| get_tithi_index_from_lons(get_moon(ms), get_sun(ms));
    let nakshatra_at = |ms: i64| nakshatra_of(get_moon(ms));
    let rashi_at = |ms: i64| rashi_of(get_sun(ms)) % 12;

    let anchors = KalaAnchors::of(sunrise, sunset, next_sunrise);

    let mut tithi_by_rule = ByRule::of(&[
        (Madhyahna, tithi_at(anchors.madhyahna)),
        (Aparahna, tithi_at(anchors.aparahna)),
        (Pradosha, tithi_at(anchors.pradosha)),
        (Nishita, tithi_at(anchors.nishita)),
    ]);
    let mut tithi_by_rule_start = ByRule::of(&[
        (Madhyahna, tithi_at(anchors.madhyahna_start)),
        (Aparahna, tithi_at(anchors.aparahna_start)),
        (Pradosha, tithi_at(anchors.pradosha_start)),
        (Nishita, tithi_at(anchors.nishita_start)),
    ]);

    let moonrise_in_day = match moonrise {
        Some(ms) if ms >= sunrise => Some(ms),
        _ => moonrise_from(sunrise)?,
    };
    if let Some(ms) = moonrise_in_day.filter(|&ms| ms < next_sunrise) {
        let tithi = tithi_at(ms);
        tithi_by_rule.set(Chandrodaya, tithi);
        tithi_by_rule_start.set(Chandrodaya, tithi);
    }

    let nakshatras = samples_of_day(sunrise, sunset, &nakshatra_at);

    let yesterday_sunrise = sunrise_from(sunrise - 24 * HOUR_MS - 2 * HOUR_MS)?;
    let prior_day_nakshatra_index = nakshatra_at(yesterday_sunrise);

    // Whatever stops the search for tomorrow's sunset leaves the samples empty.
    let next_day_samples = |at: &dyn Fn(i64) -> i32| match sunset_from(next_sunrise) {
        Ok(next_sunset) => samples_of_day(next_sunrise, next_sunset, at),
        Err(_) => KalaSamples::default(),
    };
    let next_day_tithi_memo = OnceCell::new();
    let next_day_tithi_by_rule =
        || *next_day_tithi_memo.get_or_init(|| next_day_samples(&tithi_at));
    let next_day_nakshatra_memo = OnceCell::new();
    let next_day_nakshatra_by_rule =
        || *next_day_nakshatra_memo.get_or_init(|| next_day_samples(&nakshatra_at));

    let is_shukla = |tithi: i32| tithi < TOTAL_TITHIS / 2;
    let remaining_paksha_memo: OnceCell<Vec<i32>> = OnceCell::new();
    let remaining_paksha_sunrise_nakshatras = || {
        let walk = || {
            let started_shukla = is_shukla(tithi_index_at_sunrise);
            let mut found = vec![nakshatra_of(sidereal_moon_at_sunrise)];
            let mut cursor = sunrise;
            // 16 is a backstop; the paksha test is the exit.
            for _ in 0..16 {
                let Ok(next) = sunrise_from(cursor + 22 * HOUR_MS) else {
                    break;
                };
                if is_shukla(tithi_at(next)) != started_shukla {
                    break;
                }
                found.push(nakshatra_at(next));
                cursor = next;
            }
            found
        };
        remaining_paksha_memo.get_or_init(walk).clone()
    };

    let yesterday_sunset = sunset_from(yesterday_sunrise)?;
    let yesterday = KalaAnchors::of(yesterday_sunrise, yesterday_sunset, sunrise);

    let mut prior_day_tithi_by_rule = ByRule::of(&[
        (Madhyahna, tithi_at(yesterday.madhyahna)),
        (Aparahna, tithi_at(yesterday.aparahna)),
        (Pradosha, tithi_at(yesterday.pradosha)),
        (Nishita, tithi_at(yesterday.nishita)),
    ]);
    let prior_day_tithi_by_rule_start =
        ByRule::of(&[(Aparahna, tithi_at(yesterday.aparahna_start))]);
    let prior_day_nakshatra_by_rule =
        || samples_of_day(yesterday_sunrise, yesterday_sunset, &nakshatra_at);
    if tithi_by_rule.get(Chandrodaya) == Some(18) || tithi_index_at_sunrise == 18 {
        if let Some(ms) = moonrise_from(yesterday_sunrise)?.filter(|&ms| ms < sunrise) {
            prior_day_tithi_by_rule.set(Chandrodaya, tithi_at(ms));
        }
    }

    let rashi_at_sunset = rashi_at(sunset);
    let rashi_at_yesterday_sunset = rashi_at(yesterday_sunset);
    let sunset_sankranti_rashi =
        (rashi_at_yesterday_sunset != rashi_at_sunset).then_some(rashi_at_sunset);
    // A Sankranti keeps its day until the middle of the night. Makara, whose rites need daylight, only until
    // sunset.
    const MAKARA: i32 = 9;
    let is_odisha = region == FestivalRegion::Odisha;
    let night_cut = |sunset, next_sunrise, nishita| match is_odisha {
        true => odia_sankranti_cut_ms(sunset, next_sunrise, location),
        false => nishita,
    };
    let rashi_at_cut = rashi_at(night_cut(sunset, next_sunrise, anchors.nishita));
    let rashi_at_yesterday_cut = rashi_at(night_cut(yesterday_sunset, sunrise, yesterday.nishita));
    let sankranti_rashi =
        if rashi_at_cut != rashi_at_yesterday_cut && (is_odisha || rashi_at_cut != MAKARA) {
            Some(rashi_at_cut)
        } else {
            sunset_sankranti_rashi.filter(|&rashi| !is_odisha && rashi == MAKARA)
        };

    let next_day_sankranti_rashi = unless_polar(sunset_from(next_sunrise))?
        .map(rashi_at)
        .filter(|&rashi| rashi != rashi_at_sunset);

    let rashi_at_sunrise = rashi_of(sidereal_sun_at_sunrise) % 12;
    let rashi_at_yesterday_sunrise = rashi_at(yesterday_sunrise);
    let prev_day_sankranti_rashi = if rashi_at_yesterday_sunrise != rashi_at_yesterday_sunset {
        Some(rashi_at_yesterday_sunset)
    } else if rashi_at(yesterday_sunrise - 24 * HOUR_MS) != rashi_at_yesterday_sunrise {
        let sunset_before = sunrise_from(yesterday_sunrise - 30 * HOUR_MS).and_then(sunset_from);
        unless_polar(sunset_before)?
            .filter(|&ms| rashi_at(ms) != rashi_at_yesterday_sunrise)
            .map(|_| rashi_at_yesterday_sunrise)
    } else {
        None
    };

    let nakshatra_at_sunrise = nakshatra_of(sidereal_moon_at_sunrise);
    let nakshatra_at_sunset = nakshatra_at(sunset);
    let next_day_nakshatra_index = nakshatra_at(next_sunrise);

    const KRITTIKA: i32 = 2;
    const VRISCHIKA: i32 = 7;
    // Krittika's first sunrise-or-sunset day; a transit touching neither (polar) belongs to the day
    // holding it.
    let masik_karthigai_today = (nakshatra_at(yesterday_sunset) != KRITTIKA
        && (nakshatra_at_sunrise == KRITTIKA || nakshatra_at_sunset == KRITTIKA))
        || (nakshatra_at_sunrise == KRITTIKA - 1
            && nakshatra_at_sunset != KRITTIKA
            && next_day_nakshatra_index == KRITTIKA + 1);
    // Sunset of the Masik Karthigai day of the first Krittika transit from `start_days` days away, or
    // `None`, also where any search fails.
    let masik_karthigai_sunset_from = |start_days: i64| -> Option<i64> {
        let mut rise = sunrise_from(sunrise + start_days * DAY_MS - 2 * HOUR_MS).ok()?;
        for _ in 0..10 {
            let set = sunset_from(rise).ok()?;
            let next_rise = sunrise_from(set).ok()?;
            let rise_nakshatra = nakshatra_at(rise);
            if rise_nakshatra == KRITTIKA
                || nakshatra_at(set) == KRITTIKA
                || (rise_nakshatra == KRITTIKA - 1 && nakshatra_at(next_rise) == KRITTIKA + 1)
            {
                return Some(set);
            }
            rise = next_rise;
        }
        None
    };
    // In-month full moon first, then the nearer full moon; ties go to the earlier day.
    let karthigai_deepam_key = |set: i64| -> (i32, i64) {
        match search_moon_phase(ephemeris, 180.0, set - 5 * DAY_MS, 10.0) {
            Some(full) => (i32::from(rashi_at(full) != VRISCHIKA), (full - set).abs()),
            None => (1, i64::MAX),
        }
    };
    let karthigai_deepam_today = || {
        if rashi_at_sunset != VRISCHIKA {
            return false;
        }
        let mine = karthigai_deepam_key(sunset);
        [-31, 24]
            .into_iter()
            .all(|start_days| match masik_karthigai_sunset_from(start_days) {
                Some(other) if rashi_at(other) == VRISCHIKA => {
                    let theirs = karthigai_deepam_key(other);
                    theirs > mine || (theirs == mine && start_days > 0)
                }
                _ => true,
            })
    };

    // Walks sunrises from 20 days ahead while the Sun stays in today's sunrise rashi. Stops, with `None`,
    // where any search fails.
    let later_transit = |nakshatra: i32| -> Option<bool> {
        let before = (nakshatra + 26) % 27;
        let after = (nakshatra + 1) % 27;
        let mut prev = sunrise_from(sunrise + 20 * DAY_MS - 2 * HOUR_MS).ok()?;
        if rashi_at(prev) != rashi_at_sunrise {
            return Some(false);
        }
        let mut prev_nakshatra = nakshatra_at(prev);
        // 16 is a backstop; the month test is the exit.
        for _ in 0..16 {
            let next = sunrise_from(prev + 22 * HOUR_MS).ok()?;
            let next_nakshatra = nakshatra_at(next);
            if prev_nakshatra == before && next_nakshatra == after {
                return Some(true);
            }
            if rashi_at(next) != rashi_at_sunrise {
                return Some(false);
            }
            if next_nakshatra == nakshatra && prev_nakshatra != nakshatra {
                return Some(true);
            }
            prev = next;
            prev_nakshatra = next_nakshatra;
        }
        Some(false)
    };
    let nakshatra_later_in_solar_month = |nakshatra: i32| later_transit(nakshatra).unwrap_or(false);

    // Midnight of the local civil day `day_offset` days from the sunrise's.
    let local_midnight =
        |day_offset: i64| get_local_midnight_utc(sunrise, offset_minutes) + day_offset * DAY_MS;

    // Nepali months are solar, and the civil day holding the Sankranti opens the new one.
    let vara_masa_index = if region == FestivalRegion::Nepal {
        (rashi_at(local_midnight(1)) + 1) % 12
    } else {
        chandramasa.index
    };

    let mut vaisakhi_today = false;
    let mut vishu_today = false;
    let mut pohela_boishakh_today = false;
    let near_mesha = [
        sunset_sankranti_rashi,
        next_day_sankranti_rashi,
        prev_day_sankranti_rashi,
    ];
    if near_mesha.contains(&Some(0)) {
        let rashi_at_midnight = |day_offset: i64| rashi_at(local_midnight(day_offset));
        let midnight_today = rashi_at_midnight(0);
        vaisakhi_today = midnight_today != 0 && rashi_at_midnight(1) == 0;
        pohela_boishakh_today = midnight_today == 0 && rashi_at_midnight(-1) != 0;
        vishu_today = rashi_at_sunrise == 0 && rashi_at_yesterday_sunrise != 0;
    }

    // Raja keeps Odisha's dates everywhere, so it goes by the calendar date and not by the sunrise here.
    let mithuna_transit = odia_mithuna_transit_near(sunrise);
    let raja_parba_day = if (mithuna_transit - sunrise).abs() < 3 * DAY_MS {
        let date = (sunrise + i64::from(offset_minutes) * 60_000).div_euclid(DAY_MS) * DAY_MS;
        let sankranti = raja_sankranti_date(ephemeris, sunrise)?;
        match (date - sankranti) / DAY_MS {
            -1 => Some("raja_pahili"),
            0 => Some("raja_sankranti"),
            1 => Some("raja_basi"),
            _ => None,
        }
    } else {
        None
    };

    // Where the sunrise tithi lies in its paksha, 0 to 14: Dashami, Ekadashi and Dwadashi are 9, 10 and
    // 11 in both. `in_paksha` turns such a number back into a tithi of the same paksha.
    let paksha_start = tithi_index_at_sunrise / 15 * 15;
    let in_paksha = |number: i32| paksha_start + number;
    let is_dashami = tithi_index_at_sunrise == in_paksha(9);
    let is_ekadashi = tithi_index_at_sunrise == in_paksha(10);
    let is_dwadashi = tithi_index_at_sunrise == in_paksha(11);

    let ekadashi_dashami_viddha = is_ekadashi && tithi_at(anchors.arunodaya) == in_paksha(9);

    let tithi_at_yesterday_sunrise = tithi_at(yesterday_sunrise);
    let vaishnava_dwadashi_today = is_dwadashi
        && tithi_at_yesterday_sunrise == in_paksha(10)
        && tithi_at(yesterday.arunodaya) == in_paksha(9);

    let tithi_at_next_sunrise = tithi_at(next_sunrise);

    let mut kshaya_tithi_indices: Vec<i32> = Vec::new();
    if tithi_index_at_sunrise != tithi_at_next_sunrise {
        let mut i = (tithi_index_at_sunrise + 1) % TOTAL_TITHIS;
        while i != tithi_at_next_sunrise && kshaya_tithi_indices.len() < TOTAL_TITHIS as usize {
            kshaya_tithi_indices.push(i);
            i = (i + 1) % TOTAL_TITHIS;
        }
    }
    let next_day_masa_for_kshaya = if kshaya_tithi_indices.contains(&0) {
        Some(next_day_masa()?)
    } else {
        None
    };
    let ekadashi_kshaya_today = is_dashami && tithi_at_next_sunrise == in_paksha(11);
    let ekadashi_gauna_today = is_dwadashi && tithi_at_yesterday_sunrise == in_paksha(9);
    let ekadashi_vriddha_dwadashi_today = is_dwadashi
        && tithi_at_next_sunrise == tithi_index_at_sunrise
        && tithi_at_yesterday_sunrise == in_paksha(10);
    let ekadashi_vriddha_first_day = is_ekadashi && tithi_at_next_sunrise == tithi_index_at_sunrise;
    let day_after_sunrise = || {
        sunset_from(next_sunrise)
            .and_then(|tomorrow_sunset| Ok((tomorrow_sunset, sunrise_from(tomorrow_sunset)?)))
    };
    let tithi_at_day_after_sunrise =
        || Ok(unless_polar(day_after_sunrise())?.map(|(_, ms)| tithi_at(ms)));
    let ekadashi_trisprisha_today = is_dashami
        && tithi_at_next_sunrise == in_paksha(10)
        && tithi_at_day_after_sunrise()? == Some(in_paksha(12));
    let ekadashi_vriddha_dwadashi_tomorrow = is_ekadashi
        && tithi_at_next_sunrise == in_paksha(11)
        && tithi_at_day_after_sunrise()? == Some(in_paksha(11));
    let ekadashi_trisprisha_yesterday = is_ekadashi && tithi_at_next_sunrise == in_paksha(12);
    let ekadashi_vriddha_trisprisha =
        ekadashi_vriddha_first_day && tithi_at_day_after_sunrise()? == Some(in_paksha(12));

    const KRISHNA_ASHTAMI: i32 = 22;
    const KRISHNA_SAPTAMI: i32 = 21;
    const ROHINI: i32 = 3;
    let nishita_window = |set: i64, rise_after: i64| {
        let center = (set + rise_after) as f64 / 2.0;
        let half = (rise_after - set) as f64 / 30.0;
        [(center - half) as i64, (center + half) as i64]
    };
    let has_ashtami = |w: [i64; 2]| w.iter().any(|&ms| tithi_at(ms) == KRISHNA_ASHTAMI);
    let has_rohini = |w: [i64; 2]| w.iter().any(|&ms| nakshatra_at(ms) == ROHINI);
    let mut janmashtami_nishita = None;
    if tithi_index_at_sunrise == KRISHNA_ASHTAMI || tithi_index_at_sunrise == KRISHNA_SAPTAMI {
        let w_today = nishita_window(sunset, next_sunrise);
        let mut jn = JanmashtamiNishita {
            ashtami_at_nishita: has_ashtami(w_today),
            rohini_at_nishita: has_rohini(w_today),
            ..JanmashtamiNishita::default()
        };
        if tithi_index_at_sunrise == KRISHNA_ASHTAMI {
            let w_yesterday = nishita_window(yesterday_sunset, sunrise);
            let ashtami_last_night = has_ashtami(w_yesterday);
            jn.prev_day_claimed = tithi_at_yesterday_sunrise == KRISHNA_ASHTAMI
                && (ashtami_last_night || has_rohini(w_yesterday));
            jn.ashtami_between_nishitas = !jn.ashtami_at_nishita && !ashtami_last_night;
        } else if jn.ashtami_at_nishita && tithi_at_next_sunrise == KRISHNA_ASHTAMI {
            if let Some((tomorrow_sunset, rise_after)) = unless_polar(day_after_sunrise())? {
                let w_tomorrow = nishita_window(tomorrow_sunset, rise_after);
                jn.next_day_claims = has_ashtami(w_tomorrow) || has_rohini(w_tomorrow);
            }
        }
        janmashtami_nishita = Some(jn);
    }

    let sky = GeometrySource {
        ephemeris,
        location,
        get_moon,
        get_sun,
        days: Few::new(),
        reached: Few::new(),
    };
    let today = KalaDay {
        sunrise,
        sunset,
        next_sunrise,
    };
    sky.days.set(0, Some(today));
    let day_geometry = DayGeometry {
        today,
        day: &|k| sky.day(k),
        tithi_at: &tithi_at,
        nakshatra_at: &nakshatra_at,
        elongation_reaches: &|deg, near_ms| sky.elongation_reaches(deg, near_ms),
        local_day: &|ms| utc_to_local_display(ms, offset_minutes).div_euclid(DAY_MS),
    };

    // An eclipse is seen here when the Moon is up as it leaves the umbra: it began before the middle of the
    // night.
    let upakarma_barred = |d: &KalaDay| -> Result<bool, PanchangError> {
        const SIMHA: i32 = 4;
        let middle = midpoint(d.sunset, d.next_sunrise);
        if rashi_at(middle) == SIMHA && rashi_at(d.sunrise) != SIMHA {
            return Ok(true);
        }
        let eclipse =
            get_upcoming_lunar_eclipse(ephemeris, d.sunrise, location, 1.0, Language::En)?;
        let sutak = eclipse.and_then(|e| e.sutak_start.zip(e.sutak_end));
        Ok(sutak.is_some_and(|(start, end)| {
            let umbra = start.ms() + LUNAR_SUTAK_MS;
            umbra >= d.sunrise
                && umbra < middle
                && is_body_above_horizon(ephemeris, end.ms(), location, HorizonBody::Moon)
        }))
    };

    let format_clock = |ms: i64| {
        let d = JsDate::from_ms(ms);
        format!("{:02}:{:02}", d.utc_hours(), d.utc_minutes())
    };
    let to_local = |d: JsDate| JsDate::from_ms(utc_to_local_display(d.ms(), offset_minutes));

    compute_festivals(
        &FestivalComputeContext {
            tithi_index: tithi_index_at_sunrise,
            nakshatra_index: nakshatra_at_sunrise,
            chandra_masa_index: chandramasa.amanta_index,
            vara_masa_index: Some(vara_masa_index),
            amanta_masa_name: Some(chandramasa.amanta_name.clone()),
            purnimanta_masa_name: Some(chandramasa.purnimanta_name.clone()),
            is_adhika: chandramasa.is_adhika,
            vara_index,
            solar_masa_index: rashi_at_sunrise,
            tithi_by_rule,
            tithi_by_rule_start,
            prior_day_tithi_by_rule,
            prior_day_tithi_by_rule_start,
            janmashtami_nishita,
            masik_karthigai_today: Some(masik_karthigai_today),
            karthigai_deepam_today: Some(&karthigai_deepam_today),
            nakshatra_by_rule: nakshatras.end,
            nakshatra_by_rule_start: nakshatras.start,
            prior_day_nakshatra_index: Some(prior_day_nakshatra_index),
            next_day_nakshatra_index: Some(next_day_nakshatra_index),
            prior_day_solar_masa_index: Some(rashi_at_yesterday_sunrise),
            nakshatra_later_in_solar_month: Some(&nakshatra_later_in_solar_month),
            remaining_paksha_sunrise_nakshatras: Some(&remaining_paksha_sunrise_nakshatras),
            next_day_tithi_by_rule: Some(&next_day_tithi_by_rule),
            next_day_nakshatra_by_rule: Some(&next_day_nakshatra_by_rule),
            prior_day_nakshatra_by_rule: Some(&prior_day_nakshatra_by_rule),
            kshaya_tithi_indices,
            next_day_masa: Some(next_day_masa),
            lost_masa_index: Some(lost_masa_index),
            is_next_masa_adhika: Some(is_next_masa_adhika),
            upakarma_barred: Some(&upakarma_barred),
            day_geometry: Some(&day_geometry),
            next_day_masa_index: next_day_masa_for_kshaya.map(|next| next.index),
            next_day_is_adhika: next_day_masa_for_kshaya.map(|next| next.is_adhika),
            sankranti_rashi,
            sunset_sankranti_rashi,
            next_day_sankranti_rashi,
            raja_parba_day,
            vaisakhi_today,
            vishu_today,
            pohela_boishakh_today,
            ekadashi_dashami_viddha,
            vaishnava_dwadashi_today,
            ekadashi_kshaya_today,
            ekadashi_gauna_today,
            ekadashi_vriddha_dwadashi_today,
            ekadashi_vriddha_dwadashi_tomorrow,
            ekadashi_vriddha_first_day,
            ekadashi_vriddha_trisprisha,
            ekadashi_trisprisha_today,
            ekadashi_trisprisha_yesterday,
            bhadra: bhadra.as_ref().map(|w| UtcWindow {
                start: to_local(w.start),
                end: to_local(w.end),
            }),
            format_clock: Some(&format_clock),
            region: Some(region),
        },
        &|key| resolve_festival_name(key, lang),
        &|index| resolve_masa_name(index, lang),
    )
}

/// The elongation solver's fixed bracket grid: one crossing per cell, the same cell whoever asks.
const CROSSING_CELL_MS: i64 = 6 * HOUR_MS;
const CROSSING_TOLERANCE_MS: i64 = 1000;
/// Mean Moon-Sun elongation rate, degrees per day: only seeds the grid walk.
const MEAN_ELONGATION_DEG_PER_DAY: f64 = 12.19;

fn is_polar_rise_set(e: &PanchangError) -> bool {
    matches!(
        e.code(),
        PanchangErrorCode::NoSunrise | PanchangErrorCode::NoSunset
    )
}

/// What `buildDayGeometry` closes over.
struct GeometrySource<'a> {
    ephemeris: &'a Ephemeris,
    location: &'a GeoLocation,
    get_moon: &'a dyn Fn(i64) -> f64,
    get_sun: &'a dyn Fn(i64) -> f64,
    days: Few<i32, Option<KalaDay>>,
    reached: Few<i32, i64>,
}

impl GeometrySource<'_> {
    /// Days are chained from today through each day's own sunset and next sunrise, the triple
    /// `get_daily_panchang` builds for that day, so every day measures the same windows. A previous
    /// sunrise closer than 12 h, or one whose day does not end at the next day's sunrise, is a polar gap.
    fn day(&self, k: i32) -> Result<Option<KalaDay>, PanchangError> {
        if let Some(known) = self.days.get(k) {
            return Ok(known);
        }
        let found = if k > 0 {
            match self.day(k - 1)? {
                Some(prev) => unless_polar(self.day_from(prev.next_sunrise))?,
                None => None,
            }
        } else {
            match self.day(k + 1)? {
                Some(next) => unless_polar(self.day_before(&next))?.flatten(),
                None => None,
            }
        };
        Ok(self.days.set(k, found))
    }

    fn sunrise(&self, from: i64) -> Result<i64, PanchangError> {
        compute_sunrise(self.ephemeris, from, self.location, DEFAULT_LIMIT_DAYS)
    }

    fn day_from(&self, sunrise: i64) -> Result<KalaDay, PanchangError> {
        let sunset = compute_sunset(self.ephemeris, sunrise, self.location, DEFAULT_LIMIT_DAYS)?;
        let next_sunrise = self.sunrise(sunset)?;
        Ok(KalaDay {
            sunrise,
            sunset,
            next_sunrise,
        })
    }

    fn day_before(&self, next: &KalaDay) -> Result<Option<KalaDay>, PanchangError> {
        let sunrise = self.sunrise(next.sunrise - 26 * HOUR_MS)?;
        if next.sunrise - sunrise < 12 * HOUR_MS {
            return Ok(None);
        }
        let day = self.day_from(sunrise)?;
        Ok((day.next_sunrise == next.sunrise).then_some(day))
    }

    fn elongation(&self, ms: i64) -> f64 {
        normalize360((self.get_moon)(ms) - (self.get_sun)(ms))
    }

    fn elongation_reaches(&self, deg: i32, near_ms: i64) -> i64 {
        if let Some(known) = self.reached.get(deg) {
            return known;
        }
        let target = f64::from(deg);
        let before = |ms: i64| normalize360(self.elongation(ms) - target) > 180.0;
        let lead = normalize360(target - self.elongation(near_ms));
        let lead = if lead > 180.0 { lead - 360.0 } else { lead };
        let ahead_days = lead / MEAN_ELONGATION_DEG_PER_DAY;
        let guess = near_ms as f64 + ahead_days * 86_400_000.0;
        let mut lo = (guess / CROSSING_CELL_MS as f64).floor() as i64 * CROSSING_CELL_MS;
        for _ in 0..64 {
            if before(lo) {
                break;
            }
            lo -= CROSSING_CELL_MS;
        }
        for _ in 0..64 {
            if !before(lo + CROSSING_CELL_MS) {
                break;
            }
            lo += CROSSING_CELL_MS;
        }
        let mut hi = lo + CROSSING_CELL_MS;
        while hi - lo > CROSSING_TOLERANCE_MS {
            let mid = lo + (hi - lo) / 2;
            if before(mid) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        self.reached.set(deg, hi)
    }
}
