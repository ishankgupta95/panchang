//! A solar eclipse can only happen at conjunction and a lunar one only at opposition, definitionally, so
//! the search walks syzygies rather than time.

use super::eclipse_geometry::{
    disc_obscuration, find_local_solar_eclipse, find_lunar_eclipse, phase, solar_view_at,
    LocalSolarEclipse,
};
use super::ephemeris::Ephemeris;
use super::horizon::{body_altitude_degrees, HorizonBody};
use super::lunation::search_moon_phase;
use super::moon::{get_moon_position, get_tropical_moon_longitude};
use super::sun::get_tropical_sun_longitude;
use crate::i18n::resolver::get_translations;
use crate::jsnum::{self, time_clip, to_text};
use crate::types::{
    EclipseInfo, EclipseKind, EclipseSubtype, GeoLocation, JsDate, Language, PanchangError, Text,
};
use crate::utils::angle::normalize360;
use crate::utils::validation::{validate_date, Years};

const HOUR_MS: i64 = 3_600_000;
const SOLAR_SUTAK_MS: i64 = 12 * HOUR_MS;
const LUNAR_SUTAK_MS: i64 = 9 * HOUR_MS;

const DAY_MS: f64 = 86_400_000.0;

/// The largest geocentric lunar latitude still producing a solar eclipse anywhere on Earth is ~1.58°,
/// ~1.50° for a lunar one; 1.8° covers both.
const ECLIPSE_LATITUDE_LIMIT_DEG: f64 = 1.8;

/// Syzygies of a kind are never closer than ~29.2 days, so ten cannot skip one nor resolve back onto the
/// one just examined.
const SYZYGY_ADVANCE_MS: i64 = 10 * 86_400_000;

/// Topocentric, with refraction, matching the rise/set solver so the two cannot disagree about a body on
/// the horizon.
pub fn is_body_above_horizon(
    ephemeris: &Ephemeris,
    ms: i64,
    location: &GeoLocation,
    body: HorizonBody,
) -> bool {
    body_altitude_degrees(ephemeris, ms, location, body) > 0.0
}

/// Whether an eclipse is observable from `location` during *any* phase, not only at peak as
/// [`EclipseInfo::visible_from_location`] reports.
pub fn is_eclipse_visible_any_phase(
    ephemeris: &Ephemeris,
    eclipse: &EclipseInfo,
    location: &GeoLocation,
) -> bool {
    let body = match eclipse.kind {
        EclipseKind::Solar => HorizonBody::Sun,
        EclipseKind::Lunar => HorizonBody::Moon,
    };
    let (start, end) = (eclipse.start.ms(), eclipse.end.ms());
    const SAMPLES: i32 = 12;
    (0..=SAMPLES).any(|i| {
        let t = start as f64 + ((end - start) as f64 * f64::from(i)) / f64::from(SAMPLES);
        is_body_above_horizon(ephemeris, t as i64, location, body)
    })
}

/// The Moon's ecliptic latitude at a syzygy, the test every new and full moon walked is put to.
fn syzygy_latitude(ephemeris: &Ephemeris, ms: i64) -> f64 {
    ephemeris
        .latitudes
        .get(ms, || get_moon_position(ephemeris, ms).latitude)
}

/// By the bits of the place, so -0 and 0 are two.
fn local_solar_eclipse_at(
    ephemeris: &Ephemeris,
    conjunction_ms: i64,
    location: &GeoLocation,
) -> Option<LocalSolarEclipse> {
    let elevation = location.elevation.unwrap_or(0.0);
    let place = [location.latitude, location.longitude, elevation].map(f64::to_bits);
    ephemeris.local_solar.get((conjunction_ms, place), || {
        find_local_solar_eclipse(ephemeris, conjunction_ms, location)
    })
}

/// `syzygy_limit_ms` bounds the syzygies, not the eclipse found: solar and lunar bound the eclipse on
/// different contacts, so the caller checks that itself.
fn search_from_syzygies<T>(
    ephemeris: &Ephemeris,
    from_ms: i64,
    target_elongation_deg: f64,
    syzygy_limit_ms: f64,
    attempt: impl Fn(i64) -> Option<T>,
) -> Option<T> {
    let mut cursor = from_ms;
    let max_iterations = ((syzygy_limit_ms - from_ms as f64) / (29.5 * DAY_MS)).ceil() + 2.0;
    let mut i = 0.0;
    while i < max_iterations {
        let syzygy = search_moon_phase(ephemeris, target_elongation_deg, cursor, 45.0)?;
        if syzygy as f64 > syzygy_limit_ms {
            return None;
        }
        if syzygy_latitude(ephemeris, syzygy).abs() < ECLIPSE_LATITUDE_LIMIT_DEG {
            let hit = attempt(syzygy);
            if hit.is_some() {
                return hit;
            }
        }
        cursor = time_clip((syzygy + SYZYGY_ADVANCE_MS) as f64)?;
        i += 1.0;
    }
    None
}

/// Next lunar eclipse whose penumbral phase begins within `within_days` days after `from_ms`, or `None`.
/// `location` only sets `visible_from_location`; it never filters the result.
pub fn get_upcoming_lunar_eclipse(
    ephemeris: &Ephemeris,
    from_ms: i64,
    location: &GeoLocation,
    within_days: f64,
    lang: Language,
) -> Result<Option<EclipseInfo>, PanchangError> {
    validate_date(from_ms, Years::Any)?;
    let window_end_ms = from_ms as f64 + within_days * DAY_MS;
    let limit = window_end_ms + DAY_MS;
    let found = search_from_syzygies(ephemeris, from_ms, 180.0, limit, |opposition| {
        ephemeris
            .lunar
            .get(opposition, || find_lunar_eclipse(ephemeris, opposition))
            .filter(|e| e.penumbral_end > from_ms)
    });
    let Some(eclipse) = found.filter(|e| e.penumbral_begin as f64 <= window_end_ms) else {
        return Ok(None);
    };

    let umbra = eclipse.partial_begin.zip(eclipse.partial_end);
    let visible = is_body_above_horizon(ephemeris, eclipse.peak, location, HorizonBody::Moon);
    Ok(Some(EclipseInfo {
        kind: EclipseKind::Lunar,
        subtype: eclipse.kind,
        start: JsDate::from_ms(eclipse.penumbral_begin),
        peak: JsDate::from_ms(eclipse.peak),
        end: JsDate::from_ms(eclipse.penumbral_end),
        visible_from_location: visible,
        obscuration: eclipse.umbral_obscuration,
        magnitude: eclipse.umbral_magnitude,
        sutak_start: umbra.map(|(begin, _)| JsDate::from_ms(begin - LUNAR_SUTAK_MS)),
        sutak_end: umbra.map(|(_, end)| JsDate::from_ms(end)),
        description: describe_eclipse(
            EclipseKind::Lunar,
            eclipse.kind,
            eclipse.umbral_obscuration,
            visible,
            lang,
        ),
    }))
}

/// Next solar eclipse whose local partial phase begins within `within_days` days after `from_ms` with the
/// Sun above the horizon at first or last contact from `location`, or `None`; one entirely below the
/// horizon is skipped, not flagged.
pub fn get_upcoming_solar_eclipse(
    ephemeris: &Ephemeris,
    from_ms: i64,
    location: &GeoLocation,
    within_days: f64,
    lang: Language,
) -> Result<Option<EclipseInfo>, PanchangError> {
    validate_date(from_ms, Years::Any)?;
    let window_end_ms = from_ms as f64 + within_days * DAY_MS;
    let limit = window_end_ms + DAY_MS;
    let found = search_from_syzygies(ephemeris, from_ms, 0.0, limit, |conjunction| {
        local_solar_eclipse_at(ephemeris, conjunction, location).filter(|local| {
            local.partial_end > from_ms && (local.begin_altitude > 0.0 || local.end_altitude > 0.0)
        })
    });
    let Some(eclipse) = found.filter(|e| e.partial_begin as f64 <= window_end_ms) else {
        return Ok(None);
    };

    let (subtype, seen_obscuration) = deepest_phase_seen(ephemeris, &eclipse, location);
    let kind = EclipseKind::Solar;
    Ok(Some(EclipseInfo {
        kind,
        subtype,
        start: JsDate::from_ms(eclipse.partial_begin),
        peak: JsDate::from_ms(eclipse.peak),
        end: JsDate::from_ms(eclipse.partial_end),
        visible_from_location: eclipse.peak_altitude > 0.0,
        obscuration: eclipse.obscuration,
        magnitude: eclipse.magnitude,
        sutak_start: Some(JsDate::from_ms(eclipse.partial_begin - SOLAR_SUTAK_MS)),
        sutak_end: Some(JsDate::from_ms(eclipse.partial_end)),
        description: describe_eclipse(kind, subtype, seen_obscuration, true, lang),
    }))
}

/// Bisection step for the sunrise or sunset inside an eclipse: far finer than the percent the description
/// prints.
const HORIZON_CROSSING_MS: i64 = 1000;

/// The first instant with the Sun's refracted centre above the horizon, between `below_ms` (down) and
/// `above_ms` (up).
fn horizon_crossing_ms(
    ephemeris: &Ephemeris,
    below_ms: i64,
    above_ms: i64,
    location: &GeoLocation,
) -> i64 {
    let mut down = below_ms;
    let mut up = above_ms;
    while (up - down).abs() > HORIZON_CROSSING_MS {
        let mid = (down + up).div_euclid(2);
        if solar_view_at(ephemeris, mid, location).sun_altitude > 0.0 {
            up = mid;
        } else {
            down = mid;
        }
    }
    up
}

/// The deepest phase of a local solar eclipse seen with the Sun up, and its obscuration: the peak when it
/// is above the horizon, otherwise the sunrise or sunset inside the eclipse nearest to it in depth. The
/// search only returns eclipses with the Sun up at a contact, so one such crossing exists.
fn deepest_phase_seen(
    ephemeris: &Ephemeris,
    eclipse: &LocalSolarEclipse,
    location: &GeoLocation,
) -> (EclipseSubtype, f64) {
    let mut seen = (eclipse.kind, eclipse.obscuration);
    if eclipse.peak_altitude > 0.0 {
        return seen;
    }
    let mut least = f64::INFINITY;
    for (altitude, contact) in [
        (eclipse.begin_altitude, eclipse.partial_begin),
        (eclipse.end_altitude, eclipse.partial_end),
    ] {
        if altitude > 0.0 {
            let ms = horizon_crossing_ms(ephemeris, eclipse.peak, contact, location);
            let view = solar_view_at(ephemeris, ms, location);
            if view.separation < least {
                least = view.separation;
                let (sun, moon) = (view.sun_semidiameter, view.moon_semidiameter);
                seen = (phase(least, sun, moon), disc_obscuration(least, sun, moon));
            }
        }
    }
    seen
}

/// Lets a daily panchang answer the guard from the interpolant it has already built.
#[derive(Clone, Copy)]
pub struct SyzygyLongitudes<'a> {
    pub tropical_moon: &'a dyn Fn(i64) -> f64,
    pub tropical_sun: &'a dyn Fn(i64) -> f64,
}

/// Ayanamsa cancels in the difference, so no ayanamsa system is threaded in. NaN for an invalid date.
fn elongation_at(ms: i64, longitudes: SyzygyLongitudes<'_>) -> f64 {
    match time_clip(ms as f64) {
        Some(ms) => normalize360((longitudes.tropical_moon)(ms) - (longitudes.tropical_sun)(ms)),
        None => f64::NAN,
    }
}

/// Elongation advances monotonically, so a syzygy falls inside `[from_ms, to_ms]` exactly when elongation
/// relative to `target_deg` wraps past zero across it.
fn syzygy_between(
    from_ms: i64,
    to_ms: i64,
    target_deg: f64,
    longitudes: SyzygyLongitudes<'_>,
) -> bool {
    let from = normalize360(elongation_at(from_ms, longitudes) - target_deg);
    let to = normalize360(elongation_at(to_ms, longitudes) - target_deg);
    from == 0.0 || to < from
}

/// Absorbs, with wide margin, the ~1 h parallax offset between local peak obscuration and exact geocentric
/// syzygy.
const SYZYGY_GUARD_MARGIN_MS: i64 = 12 * HOUR_MS;

/// Covers the interpolated longitudes' error, so a syzygy just before sunrise is never searched for from
/// sunrise.
const SYZYGY_SEARCH_SLACK_MS: i64 = 60_000;

/// The instant a solar eclipse is first seen: its peak when the Sun is up then, else first contact when it
/// is, else last contact, where the search guarantees it is.
fn solar_sighting_ms(ephemeris: &Ephemeris, eclipse: &EclipseInfo, location: &GeoLocation) -> i64 {
    let start = eclipse.start.ms();
    if eclipse.visible_from_location {
        eclipse.peak.ms()
    } else if solar_view_at(ephemeris, start, location).sun_altitude > 0.0 {
        start
    } else {
        eclipse.end.ms()
    }
}

/// The eclipse of the Hindu day `[sunrise_ms, next_sunrise_ms)`, or `None`: a lunar eclipse whose peak
/// falls in the day, or a solar eclipse first seen in it (at its peak, else at first contact, else at last
/// contact, whichever first has the Sun up), so one in progress at sunrise belongs to that sunrise's day. A
/// syzygy shortly before sunrise is searched from 12 h earlier, since its eclipse can still peak, or first
/// be seen, after sunrise.
///
/// Without `longitudes` they are calculated directly.
pub fn get_eclipse_during_day(
    ephemeris: &Ephemeris,
    sunrise_ms: i64,
    next_sunrise_ms: i64,
    location: &GeoLocation,
    lang: Language,
    longitudes: Option<SyzygyLongitudes<'_>>,
) -> Result<Option<EclipseInfo>, PanchangError> {
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(next_sunrise_ms, Years::Any)?;
    let tropical_moon = |ms| get_tropical_moon_longitude(ephemeris, ms);
    let tropical_sun = |ms| get_tropical_sun_longitude(ephemeris, ms);
    let longitudes = longitudes.unwrap_or(SyzygyLongitudes {
        tropical_moon: &tropical_moon,
        tropical_sun: &tropical_sun,
    });
    let window_days = ((next_sunrise_ms - sunrise_ms) as f64 / DAY_MS).ceil() + 1.0;

    let guard_from = sunrise_ms - SYZYGY_GUARD_MARGIN_MS;
    let guard_to = next_sunrise_ms + SYZYGY_GUARD_MARGIN_MS;
    let in_day = |ms: i64| ms >= sunrise_ms && ms < next_sunrise_ms;
    let search_from = |target_deg: f64| {
        let slack = sunrise_ms + SYZYGY_SEARCH_SLACK_MS;
        if syzygy_between(guard_from, slack, target_deg, longitudes) {
            guard_from
        } else {
            sunrise_ms
        }
    };

    if syzygy_between(guard_from, guard_to, 0.0, longitudes) {
        let from = search_from(0.0);
        let solar = get_upcoming_solar_eclipse(ephemeris, from, location, window_days, lang)?;
        if let Some(solar) = solar {
            if in_day(solar_sighting_ms(ephemeris, &solar, location)) {
                return Ok(Some(solar));
            }
        }
    }

    if syzygy_between(guard_from, guard_to, 180.0, longitudes) {
        let from = search_from(180.0);
        let lunar = get_upcoming_lunar_eclipse(ephemeris, from, location, window_days, lang)?;
        return Ok(lunar.filter(|lunar| in_day(lunar.peak.ms())));
    }

    Ok(None)
}

fn describe_eclipse(
    kind: EclipseKind,
    subtype: EclipseSubtype,
    obscuration: f64,
    visible: bool,
    lang: Language,
) -> Text {
    let e = &get_translations(lang).eclipse;
    let subtype = match subtype {
        EclipseSubtype::Partial => e.subtype.partial,
        EclipseSubtype::Total => e.subtype.total,
        EclipseSubtype::Annular => e.subtype.annular,
        EclipseSubtype::Penumbral => e.subtype.penumbral,
    };
    let kind = match kind {
        EclipseKind::Solar => e.kind.solar,
        EclipseKind::Lunar => e.kind.lunar,
    };
    let visibility = if visible {
        e.visibility.visible
    } else {
        e.visibility.not_visible
    };
    e.template
        .replacen("{subtype}", subtype, 1)
        .replacen("{kind}", kind, 1)
        .replacen("{percent}", &to_text(jsnum::round(obscuration * 100.0)), 1)
        .replacen("{visibility}", visibility, 1)
        .into()
}
