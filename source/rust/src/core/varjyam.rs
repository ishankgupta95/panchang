use super::nakshatra::get_nakshatra_index_at_time;
use crate::types::unlocalized::UtcWindow;
use crate::types::{JsDate, PanchangError};
use crate::utils::constants::{varjyam_second_offset_ghatikas, VARJYAM_OFFSET_GHATIKAS};
use crate::utils::search::{solve_element_boundary, ElementAngle};
use crate::utils::validation::{assert_nakshatra_index, validate_date, Years};

const MAX_VARJYAM_NAKSHATRAS: usize = 3;

/// A nakshatra spans ~21-27 h, so 30 h either side is reliably outside it.
const NAKSHATRA_LOOKBACK_HOURS: i64 = 30;
const NAKSHATRA_LOOKFORWARD_HOURS: i64 = 30;

const BRACKET_MS: i64 = 120_000;
const MAX_BRACKET_ITERS: usize = 30;

/// Varjyam (Nakshatra Thyajyam): the earliest forbidden window overlapping the Hindu day, 4 ghatikas of
/// the nakshatra active at sunrise. `current_nakshatra_index` (0..26) must be that nakshatra, as
/// `get_moon` gives it at `sunrise_ms`; any other index gives `None`. For every spell of the day,
/// including later nakshatras', use [`compute_varjyam_windows`].
pub fn compute_varjyam(
    current_nakshatra_index: i32,
    sunrise_ms: i64,
    next_sunrise_ms: i64,
    get_moon: &dyn Fn(i64) -> f64,
) -> Result<Option<UtcWindow>, PanchangError> {
    assert_nakshatra_index(current_nakshatra_index, "currentNakshatraIndex")?;
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(next_sunrise_ms, Years::Any)?;
    let spells = varjyam_spells_for_nakshatra(current_nakshatra_index, sunrise_ms, get_moon);
    Ok(spells
        .into_iter()
        .find(|w| w.end.ms() > sunrise_ms && w.start.ms() < next_sunrise_ms))
}

/// All Varjyam windows whose START falls in the Hindu day, in start order; ends are unclamped. `get_moon`
/// returns degrees in [0, 360); a nakshatra read outside 0..26 from an unwrapped value contributes no
/// window.
pub fn compute_varjyam_windows(
    sunrise_ms: i64,
    next_sunrise_ms: i64,
    get_moon: &dyn Fn(i64) -> f64,
) -> Result<Vec<UtcWindow>, PanchangError> {
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(next_sunrise_ms, Years::Any)?;
    Ok(collect_nakshatra_offset_windows(
        sunrise_ms,
        next_sunrise_ms,
        get_moon,
        &spells_from_boundaries,
    ))
}

/// `spells_of` gets a nakshatra's index, start and end.
pub fn collect_nakshatra_offset_windows(
    sunrise_ms: i64,
    next_sunrise_ms: i64,
    get_moon: &dyn Fn(i64) -> f64,
    spells_of: &dyn Fn(i32, i64, i64) -> Vec<UtcWindow>,
) -> Vec<UtcWindow> {
    let get_index = |ms: i64| get_nakshatra_index_at_time(ms, get_moon);
    let angle = ElementAngle {
        angle_at: get_moon,
        span_deg: 360.0 / 27.0,
    };

    let mut out: Vec<UtcWindow> = Vec::new();
    let mut reference_ms = sunrise_ms;
    let mut known_start_ms: Option<i64> = None;
    for _ in 0..MAX_VARJYAM_NAKSHATRAS {
        let index = get_index(reference_ms);
        let start = known_start_ms
            .or_else(|| find_nakshatra_start(reference_ms, index, &get_index, &angle));
        let end = find_nakshatra_end(reference_ms, index, &get_index, &angle);
        let (Some(start), Some(end)) = (start, end) else {
            break;
        };

        let in_day = |w: &UtcWindow| (sunrise_ms..next_sunrise_ms).contains(&w.start.ms());
        out.extend(spells_of(index, start, end).into_iter().filter(in_day));

        let next_reference_ms = end + 60_000;
        if next_reference_ms >= next_sunrise_ms {
            break;
        }
        reference_ms = next_reference_ms;
        known_start_ms = Some(end);
    }
    out.sort_by_key(|w| w.start);
    out
}

fn varjyam_spells_for_nakshatra(
    nakshatra_index: i32,
    reference_ms: i64,
    get_moon: &dyn Fn(i64) -> f64,
) -> Vec<UtcWindow> {
    let get_index = |ms: i64| get_nakshatra_index_at_time(ms, get_moon);
    let angle = ElementAngle {
        angle_at: get_moon,
        span_deg: 360.0 / 27.0,
    };
    if get_index(reference_ms) != nakshatra_index {
        return Vec::new();
    }

    let Some(start) = find_nakshatra_start(reference_ms, nakshatra_index, &get_index, &angle)
    else {
        return Vec::new();
    };
    let Some(end) = find_nakshatra_end(reference_ms, nakshatra_index, &get_index, &angle) else {
        return Vec::new();
    };

    spells_from_boundaries(nakshatra_index, start, end)
}

/// One spell, or two for Mula.
fn spells_from_boundaries(nakshatra_index: i32, start_ms: i64, end_ms: i64) -> Vec<UtcWindow> {
    let ghatika_ms = (end_ms - start_ms) as f64 / 60.0;

    let first = usize::try_from(nakshatra_index)
        .ok()
        .and_then(|i| VARJYAM_OFFSET_GHATIKAS.get(i));
    let mut offsets: Vec<i32> = first.copied().into_iter().collect();
    offsets.extend(varjyam_second_offset_ghatikas(nakshatra_index));
    offsets.sort_unstable();

    offsets
        .into_iter()
        .map(|offset| {
            let start = (start_ms as f64 + f64::from(offset) * ghatika_ms) as i64;
            UtcWindow {
                start: JsDate::from_ms(start),
                end: JsDate::from_ms((start as f64 + 4.0 * ghatika_ms) as i64),
            }
        })
        .collect()
}

/// Solved exactly after bracketing: the bisection tolerance alone would dominate this module's error.
fn find_nakshatra_start(
    sunrise_ms: i64,
    current_index: i32,
    get_index_at: &dyn Fn(i64) -> i32,
    angle: &ElementAngle<'_>,
) -> Option<i64> {
    let mut lo = sunrise_ms - NAKSHATRA_LOOKBACK_HOURS * 3_600_000;
    let mut hi = sunrise_ms;

    if get_index_at(lo) == current_index {
        return None;
    }

    for _ in 0..MAX_BRACKET_ITERS {
        if hi - lo <= BRACKET_MS {
            break;
        }
        let mid = (lo + hi).div_euclid(2);
        if get_index_at(mid) == current_index {
            hi = mid;
        } else {
            lo = mid;
        }
    }
    let still_before = |ms: i64| get_index_at(ms) != current_index;
    Some(solve_element_boundary(lo as f64, hi as f64, angle, &still_before).unwrap_or(hi))
}

fn find_nakshatra_end(
    sunrise_ms: i64,
    current_index: i32,
    get_index_at: &dyn Fn(i64) -> i32,
    angle: &ElementAngle<'_>,
) -> Option<i64> {
    let mut lo = sunrise_ms;
    let mut hi = sunrise_ms + NAKSHATRA_LOOKFORWARD_HOURS * 3_600_000;

    if get_index_at(hi) == current_index {
        return None;
    }

    for _ in 0..MAX_BRACKET_ITERS {
        if hi - lo <= BRACKET_MS {
            break;
        }
        let mid = (lo + hi).div_euclid(2);
        if get_index_at(mid) == current_index {
            lo = mid;
        } else {
            hi = mid;
        }
    }
    let still_before = |ms: i64| get_index_at(ms) == current_index;
    Some(solve_element_boundary(lo as f64, hi as f64, angle, &still_before).unwrap_or(hi))
}
