use crate::astronomy::ayanamsa::compute_ayanamsa;
use crate::astronomy::ephemeris::Ephemeris;
use crate::astronomy::planet::{get_tropical_planet_longitude, PlanetBody};
use crate::types::{AyanamsaType, JsDate, PanchangError, PanchangErrorCode, SadeSatiInfo};
use crate::utils::angle::normalize360;
use crate::utils::validation::{validate_date, Years};

const DAY_MS: i64 = 86_400_000;
/// Days outside the arc that count as a true exit. Saturn's retrograde excursions
/// back across a rashi boundary last 7 to about 240 days, so only the shorter ones
/// are bridged into one arc; a longer one ends the arc, and the return starts a new one.
const STABILITY_DAYS: i64 = 90;
const COARSE_STEP: i64 = 7;
/// One full ~29.5 y Saturn period: 30 * 365 days. The TypeScript counts up to that over 7, which is no
/// whole number, so the last step is one more than integer division gives.
const MAX_FORWARD_STEPS: i64 = (30 * 365 + COARSE_STEP - 1) / COARSE_STEP;
/// Active arcs are ≤ 7.5 y. 12 * 365 days, counted in the same way.
const MAX_BACKWARD_STEPS: i64 = (12 * 365 + COARSE_STEP - 1) / COARSE_STEP;
/// Bounds how fast Saturn's sidereal longitude moves, deg/day: the measured maximum over every
/// instant a scan can reach (1887 to 2132, all five ayanamsas, whose rates agree within 5″ a century) is
/// 0.1303. So a sample d degrees from the nearest rashi boundary where the arc test changes keeps
/// its answer for ceil(d / (0.2 * 7)) - 1 more coarse steps, which the scans take without
/// evaluating. It only decides how many samples go unevaluated, never what any of them yields.
const SATURN_MAX_DEG_PER_DAY: f64 = 0.2;
const SATURN_MAX_DEG_PER_COARSE_STEP: f64 = SATURN_MAX_DEG_PER_DAY * COARSE_STEP as f64;

/// Which way a scan goes, as the sign of its steps.
#[derive(Clone, Copy, PartialEq)]
enum Direction {
    Backward = -1,
    Forward = 1,
}

/// Saturn through the three rashis around the natal Moon's.
struct Transit<'a> {
    ephemeris: &'a Ephemeris,
    ayanamsa: AyanamsaType,
    /// The one before the Moon's, the Moon's, the one after.
    arc_rashis: [i32; 3],
}

impl Transit<'_> {
    fn saturn_sidereal_longitude(&self, ms: i64) -> Result<f64, PanchangError> {
        let tropical = get_tropical_planet_longitude(self.ephemeris, PlanetBody::Saturn, ms);
        Ok(normalize360(
            tropical - compute_ayanamsa(ms, self.ayanamsa)?,
        ))
    }

    fn saturn_rashi(&self, ms: i64) -> Result<i32, PanchangError> {
        Ok(rashi_of(self.saturn_sidereal_longitude(ms)?))
    }

    fn is_in_arc(&self, rashi: i32) -> bool {
        self.arc_rashis.contains(&rashi)
    }

    /// How many coarse samples after one at sidereal `longitude` are certain to give the same
    /// `is_in_arc` answer: Saturn cannot move far enough in that time to reach either end of the arc.
    fn steady_steps(&self, longitude: f64) -> i64 {
        let edges = [self.arc_rashis[0], (self.arc_rashis[2] + 1) % 12];
        let mut d: f64 = 360.0;
        for edge in edges {
            let mut x = (longitude - f64::from(edge * 30)).abs();
            if x > 180.0 {
                x = 360.0 - x;
            }
            d = d.min(x);
        }
        let n = (d / SATURN_MAX_DEG_PER_COARSE_STEP).ceil() as i64 - 1;
        n.max(0)
    }
}

fn rashi_of(longitude: f64) -> i32 {
    (longitude / 30.0).floor() as i32
}

/// Sade Sati status at `as_of`: active while Saturn transits {M−1, M, M+1} for
/// the natal Moon rashi M (`natal_moon_rashi`, 0..11), to ±7-day precision.
pub fn compute_sade_sati(
    ephemeris: &Ephemeris,
    natal_moon_rashi: i32,
    as_of: i64,
    ayanamsa: AyanamsaType,
) -> Result<SadeSatiInfo, PanchangError> {
    if !(0..12).contains(&natal_moon_rashi) {
        return Err(PanchangError::new(
            format!("natalMoonRashi must be integer in [0, 11], got {natal_moon_rashi}"),
            PanchangErrorCode::InvalidInput,
        ));
    }
    validate_date(as_of, Years::Supported)?;

    let m = natal_moon_rashi;
    let transit = Transit {
        ephemeris,
        ayanamsa,
        arc_rashis: [(m + 11) % 12, m, (m + 1) % 12],
    };

    let current_rashi = transit.saturn_rashi(as_of)?;
    let place = transit.arc_rashis.iter().position(|&r| r == current_rashi);

    let Some(place) = place else {
        return Ok(SadeSatiInfo {
            active: false,
            phase: None,
            current_arc_start: None,
            current_arc_end: None,
            next_arc_start: find_next_entry(&transit, as_of)?.map(JsDate::from_ms),
        });
    };

    let boundary = |direction| find_arc_boundary(&transit, as_of, direction);
    Ok(SadeSatiInfo {
        active: true,
        phase: Some(place as i32 + 1),
        current_arc_start: boundary(Direction::Backward)?.map(JsDate::from_ms),
        current_arc_end: boundary(Direction::Forward)?.map(JsDate::from_ms),
        next_arc_start: None,
    })
}

fn find_arc_boundary(
    transit: &Transit,
    start: i64,
    direction: Direction,
) -> Result<Option<i64>, PanchangError> {
    let step_ms = direction as i64 * COARSE_STEP * DAY_MS;
    let max_steps = match direction {
        Direction::Forward => MAX_FORWARD_STEPS,
        Direction::Backward => MAX_BACKWARD_STEPS,
    };

    let mut current = start;
    let mut last_inside = start;
    let mut outside_run_days = 0;
    // The first sample is evaluated.
    let mut steady = 0;
    let mut inside = true;

    for _ in 0..max_steps {
        current += step_ms;
        // An evaluated sample and the steady ones after it share one answer.
        if steady > 0 {
            steady -= 1;
        } else {
            let longitude = transit.saturn_sidereal_longitude(current)?;
            inside = transit.is_in_arc(rashi_of(longitude));
            steady = transit.steady_steps(longitude);
        }
        if inside {
            outside_run_days = 0;
            last_inside = current;
        } else {
            outside_run_days += COARSE_STEP;
            if outside_run_days >= STABILITY_DAYS {
                return refine_boundary(transit, last_inside, direction).map(Some);
            }
        }
    }
    Ok(None)
}

fn refine_boundary(
    transit: &Transit,
    last_inside: i64,
    direction: Direction,
) -> Result<i64, PanchangError> {
    let mut date = last_inside;
    for _ in 0..COARSE_STEP * 2 {
        let next = date + direction as i64 * DAY_MS;
        if !transit.is_in_arc(transit.saturn_rashi(next)?) {
            return Ok(match direction {
                Direction::Forward => next,
                Direction::Backward => date,
            });
        }
        date = next;
    }
    Ok(date)
}

/// Next entry into any arc rashi, so a retrograde return into the 2nd from the Moon counts.
fn find_next_entry(transit: &Transit, start: i64) -> Result<Option<i64>, PanchangError> {
    let mut date = start;
    let start_longitude = transit.saturn_sidereal_longitude(date)?;
    let mut was_inside = transit.is_in_arc(rashi_of(start_longitude));
    // A steady sample answers `is_in_arc` as the last one evaluated does, so it can be no entry: it is
    // stepped over.
    let mut steady = transit.steady_steps(start_longitude);

    for _ in 0..MAX_FORWARD_STEPS {
        let next = date + COARSE_STEP * DAY_MS;
        if steady > 0 {
            steady -= 1;
            date = next;
            continue;
        }
        let longitude = transit.saturn_sidereal_longitude(next)?;
        let inside = transit.is_in_arc(rashi_of(longitude));
        steady = transit.steady_steps(longitude);
        if inside && !was_inside {
            // Whole milliseconds, as in the TypeScript: 7 days halve three times without a remainder.
            let (mut lo, mut hi) = (date, next);
            while hi - lo > DAY_MS {
                let mid = lo + (hi - lo) / 2;
                if transit.is_in_arc(transit.saturn_rashi(mid)?) {
                    hi = mid;
                } else {
                    lo = mid;
                }
            }
            return Ok(Some(hi));
        }
        date = next;
        was_inside = inside;
    }
    Ok(None)
}
