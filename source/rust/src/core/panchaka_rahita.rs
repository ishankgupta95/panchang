use crate::types::unlocalized::UtcWindow;
use crate::types::{JsDate, PanchangError};
use crate::utils::search::solve_angle_crossing;
use crate::utils::validation::{validate_date, Years};

/// Half-open `[start, end)` windows of the Hindu day with the Moon OUTSIDE Panchaka, i.e. sidereal
/// longitude in [0°, 300°).
pub fn compute_panchaka_rahita(
    sunrise_ms: i64,
    next_sunrise_ms: i64,
    get_moon: &dyn Fn(i64) -> f64,
) -> Result<Vec<UtcWindow>, PanchangError> {
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(next_sunrise_ms, Years::Any)?;
    let in_panchaka_at = |ms: i64| get_moon(ms) >= 300.0;
    let window = |start: i64, end: i64| {
        vec![UtcWindow {
            start: JsDate::from_ms(start),
            end: JsDate::from_ms(end),
        }]
    };

    let start_in_p = in_panchaka_at(sunrise_ms);
    let end_in_p = in_panchaka_at(next_sunrise_ms);

    if start_in_p == end_in_p {
        return Ok(if start_in_p {
            Vec::new()
        } else {
            window(sunrise_ms, next_sunrise_ms)
        });
    }

    let target_deg = if start_in_p { 0.0 } else { 300.0 };
    let crossing = bisect_boundary(
        sunrise_ms,
        next_sunrise_ms,
        &in_panchaka_at,
        target_deg,
        get_moon,
    );
    Ok(if start_in_p {
        window(crossing, next_sunrise_ms)
    } else {
        window(sunrise_ms, crossing)
    })
}

/// Bisection only narrows the bracket; [`solve_angle_crossing`] finishes, so the answer is not quantized
/// to `BRACKET_MS`.
fn bisect_boundary(
    lo_ms: i64,
    hi_ms: i64,
    predicate: &dyn Fn(i64) -> bool,
    target_deg: f64,
    get_moon: &dyn Fn(i64) -> f64,
) -> i64 {
    const BRACKET_MS: i64 = 120_000;
    const MAX_ITERS: usize = 30;
    let start_state = predicate(lo_ms);
    let mut lo = lo_ms;
    let mut hi = hi_ms;

    for _ in 0..MAX_ITERS {
        if hi - lo <= BRACKET_MS {
            break;
        }
        let mid = (lo + hi).div_euclid(2);
        if predicate(mid) == start_state {
            lo = mid;
        } else {
            hi = mid;
        }
    }
    let still_before = |ms: i64| predicate(ms) == start_state;
    solve_angle_crossing(lo as f64, hi as f64, target_deg, get_moon, &still_before).unwrap_or(hi)
}
