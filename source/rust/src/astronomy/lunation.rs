//! Tropical longitudes, not sidereal: the ayanamsa cancels in the difference.

use super::ephemeris::Ephemeris;
use super::moon::get_tropical_moon_longitude;
use super::sun::get_tropical_sun_longitude;
use crate::jsnum::{self, iso_string, time_clip};
use crate::types::{PanchangError, PanchangErrorCode};

const DAY_MS: f64 = 86_400_000.0;

pub const SYNODIC_MONTH_DAYS: f64 = 29.530588853;
const ELONGATION_RATE_DEG_PER_DAY: f64 = 360.0 / SYNODIC_MONTH_DAYS;

const PHASE_TOLERANCE_MS: f64 = 1.0;

/// The same syzygy reached from two seeds can round a millisecond or two apart, so an exact "is this
/// instant at an event" test puts a new moon in the previous lunation.
pub const PHASE_AGREEMENT_MS: i64 = 2;

pub fn moon_sun_elongation(ephemeris: &Ephemeris, ms: i64) -> f64 {
    let d = get_tropical_moon_longitude(ephemeris, ms) - get_tropical_sun_longitude(ephemeris, ms);
    ((d % 360.0) + 360.0) % 360.0
}

/// At `new Date(t)`: NaN for an invalid date.
fn elongation_at(ephemeris: &Ephemeris, t: f64) -> f64 {
    time_clip(t).map_or(f64::NAN, |ms| moon_sun_elongation(ephemeris, ms))
}

fn signed_delta(a: f64, b: f64) -> f64 {
    let mut d = (a - b) % 360.0;
    if d > 180.0 {
        d -= 360.0;
    }
    if d <= -180.0 {
        d += 360.0;
    }
    d
}

/// The first instant from `start_ms` on, within `limit_days`, at which the Moon is `target_degrees` ahead
/// of the Sun. A start is never rounded or matched to a nearby one: two seeds of one syzygy can end a
/// millisecond apart (see [`PHASE_AGREEMENT_MS`]), and each is kept on its own.
///
/// Also `None` at the ends of the range of JavaScript's `Date`, where the TypeScript gives an invalid
/// date.
pub fn search_moon_phase(
    ephemeris: &Ephemeris,
    target_degrees: f64,
    start_ms: i64,
    limit_days: f64,
) -> Option<i64> {
    let key = (target_degrees.to_bits(), start_ms, limit_days.to_bits());
    ephemeris.phases.get(key, || {
        converge_phase(ephemeris, target_degrees, start_ms as f64, limit_days)
    })
}

/// The step cap keeps a bad derivative estimate from throwing the secant iterate into the next lunation.
fn converge_phase(
    ephemeris: &Ephemeris,
    target_degrees: f64,
    start_ms: f64,
    limit_days: f64,
) -> Option<i64> {
    let limit_ms = start_ms + limit_days * DAY_MS;

    let mut deficit = signed_delta(target_degrees, elongation_at(ephemeris, start_ms));
    if deficit < 0.0 {
        deficit += 360.0;
    }
    let mut t = start_ms + (deficit / ELONGATION_RATE_DEG_PER_DAY) * DAY_MS;

    let mut previous_t = t - 0.25 * DAY_MS;
    let mut previous_f = signed_delta(elongation_at(ephemeris, previous_t), target_degrees);

    for _ in 0..40 {
        let f = signed_delta(elongation_at(ephemeris, t), target_degrees);
        if f.abs() < 1e-9 {
            break;
        }
        let slope = (f - previous_f) / (t - previous_t);
        let step = if slope == 0.0 || !slope.is_finite() {
            -f / (ELONGATION_RATE_DEG_PER_DAY / DAY_MS)
        } else {
            -f / slope
        };
        // Keeps a NaN, as `Math.max` and `Math.min` do.
        let capped = step.clamp(-2.0 * DAY_MS, 2.0 * DAY_MS);
        previous_t = t;
        previous_f = f;
        t += capped;
        if capped.abs() < PHASE_TOLERANCE_MS {
            break;
        }
    }

    // False for NaN.
    if t >= start_ms - PHASE_TOLERANCE_MS && t <= limit_ms {
        time_clip(jsnum::round(t).max(start_ms))
    } else {
        None
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct MoonQuarter {
    /// 0 = new, 1 = first quarter, 2 = full, 3 = last quarter.
    pub quarter: i32,
    pub time: i64,
}

pub fn search_moon_quarter(
    ephemeris: &Ephemeris,
    start_ms: i64,
) -> Result<MoonQuarter, PanchangError> {
    let elongation = moon_sun_elongation(ephemeris, start_ms);
    let quarter = ((elongation / 90.0).floor() as i32 + 1).rem_euclid(4);
    match search_moon_phase(ephemeris, f64::from(quarter * 90), start_ms, 12.0) {
        Some(time) => Ok(MoonQuarter { quarter, time }),
        None => Err(PanchangError::new(
            format!(
                "no lunar quarter found within 12 days of {}",
                iso_string(start_ms)
            ),
            PanchangErrorCode::SearchDiverged,
        )),
    }
}

/// Quarters are never closer than ~6.5 days, so the six-day seed skips none.
pub fn next_moon_quarter(
    ephemeris: &Ephemeris,
    previous: MoonQuarter,
) -> Result<MoonQuarter, PanchangError> {
    search_moon_quarter(ephemeris, previous.time + 6 * 86_400_000)
}
