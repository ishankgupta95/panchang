use crate::jsnum;
use crate::types::{PanchangError, PanchangErrorCode};

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct SearchPrecision {
    pub tolerance_ms: f64,
    pub max_iterations: i32,
}

/// ±30 s: one probe past the printed-minute resolution almanacs publish at.
pub const STANDARD_PRECISION: SearchPrecision = SearchPrecision {
    tolerance_ms: 30_000.0,
    max_iterations: 15,
};

/// The monotone angle behind an index: Moon − Sun for tithi and karana, Moon for nakshatra,
/// Moon + Sun for yoga.
#[derive(Clone, Copy)]
pub struct ElementAngle<'a> {
    /// Degrees, not necessarily normalized.
    pub angle_at: &'a dyn Fn(i64) -> f64,
    pub span_deg: f64,
}

fn wrap_signed_deg(x: f64) -> f64 {
    let m = (x % 360.0 + 360.0) % 360.0;
    if m > 180.0 {
        m - 360.0
    } else {
        m
    }
}

/// Secant solve for the instant the angle reaches `target_deg`; `None` declines to the caller's
/// bisection.
///
/// Times are doubles, as in JavaScript: a bracket can carry a fraction, and an instant is made by
/// cutting it off. A fractional `lo_ms` is evaluated at its whole millisecond, so a step rounding down
/// onto that instant is kept.
fn secant_boundary(
    lo_ms: f64,
    hi_ms: f64,
    target_deg: f64,
    angle: &ElementAngle<'_>,
    still_before: &dyn Fn(i64) -> bool,
) -> Option<i64> {
    let f = |t: f64| wrap_signed_deg((angle.angle_at)(t as i64) - target_deg);
    let mut t0 = lo_ms;
    let mut t1 = hi_ms;
    let mut f0 = f(t0);
    let mut f1 = f(t1);
    if !(f0 < 0.0 && f1 >= 0.0) {
        return None;
    }

    for _ in 0..8 {
        if f1 == f0 {
            break;
        }
        let next = jsnum::round(t1 - (f1 * (t1 - t0)) / (f1 - f0));
        if !next.is_finite() || next < lo_ms.floor() || next > hi_ms {
            return None;
        }
        let converged = (next - t1).abs() <= 1.0;
        t0 = t1;
        f0 = f1;
        t1 = next;
        f1 = f(t1);
        if converged {
            break;
        }
    }

    const STEP_MS: f64 = 25.0;
    let mut t = t1;
    for _ in 0..8 {
        if !still_before(t as i64) {
            return Some(t as i64);
        }
        t += STEP_MS;
    }
    None
}

pub fn solve_element_boundary(
    lo_ms: f64,
    hi_ms: f64,
    angle: &ElementAngle<'_>,
    still_before: &dyn Fn(i64) -> bool,
) -> Option<i64> {
    let index = (((angle.angle_at)(lo_ms as i64) % 360.0 + 360.0) % 360.0 / angle.span_deg).floor();
    let target = ((index + 1.0) * angle.span_deg % 360.0 + 360.0) % 360.0;
    secant_boundary(lo_ms, hi_ms, target, angle, still_before)
}

/// For a boundary that is not at an element index: Panchaka Rahita's 300° is 22.5 nakshatras.
pub fn solve_angle_crossing(
    lo_ms: f64,
    hi_ms: f64,
    target_deg: f64,
    angle_at: &dyn Fn(i64) -> f64,
    still_before: &dyn Fn(i64) -> bool,
) -> Option<i64> {
    let angle = ElementAngle {
        angle_at,
        span_deg: 360.0,
    };
    secant_boundary(lo_ms, hi_ms, target_deg, &angle, still_before)
}

/// Halves the bracket until it is narrower than the tolerance, and gives its upper end.
fn bisect(
    mut lo: f64,
    mut hi: f64,
    precision: SearchPrecision,
    still_before: &dyn Fn(i64) -> bool,
) -> i64 {
    let mut iterations = 0;
    while hi - lo > precision.tolerance_ms && iterations < precision.max_iterations {
        let mid = lo + (hi - lo) / 2.0;
        if still_before(mid as i64) {
            lo = mid;
        } else {
            hi = mid;
        }
        iterations += 1;
    }
    hi as i64
}

/// Never returns early: `find_daily_elements` advances its cursor past the result.
pub fn find_transition_time(
    start_ms: i64,
    max_end_ms: i64,
    current_index: i32,
    get_index_at_time: &dyn Fn(i64) -> i32,
    precision: SearchPrecision,
    angle: Option<&ElementAngle<'_>>,
) -> Result<i64, PanchangError> {
    let still_before = |ms: i64| get_index_at_time(ms) == current_index;
    let mut hi = max_end_ms;

    if still_before(hi) {
        let later = [6, 12, 18, 24].map(|hours| max_end_ms + hours * 3_600_000);
        hi = later
            .into_iter()
            .find(|&ms| !still_before(ms))
            .ok_or_else(|| {
                PanchangError::new(
                    format!(
                        "Binary search could not find transition for element index {current_index} \
                         within 48h+ of {}",
                        jsnum::iso_string(start_ms)
                    ),
                    PanchangErrorCode::SearchDiverged,
                )
            })?;
    }

    let (lo, hi) = (start_ms as f64, hi as f64);
    if let Some(angle) = angle {
        let target = (f64::from(current_index + 1) * angle.span_deg % 360.0 + 360.0) % 360.0;
        if let Some(solved) = secant_boundary(lo, hi, target, angle, &still_before) {
            return Ok(solved);
        }
    }
    Ok(bisect(lo, hi, precision, &still_before))
}

/// The bracket test is "not the current index", not "is the previous element": the −36 h probe often
/// lands two or more elements back.
pub fn find_start_time(
    from_ms: i64,
    current_index: i32,
    get_index_at_time: &dyn Fn(i64) -> i32,
    max_search_back_hours: f64,
    precision: SearchPrecision,
    angle: Option<&ElementAngle<'_>>,
) -> i64 {
    let search_start = (from_ms as f64 - max_search_back_hours * 3_600_000.0) as i64;
    let still_before = |ms: i64| get_index_at_time(ms) != current_index;

    if !still_before(search_start) {
        return search_start;
    }

    let (lo, hi) = (search_start as f64, from_ms as f64);
    if let Some(angle) = angle {
        let target = (f64::from(current_index) * angle.span_deg % 360.0 + 360.0) % 360.0;
        if let Some(solved) = secant_boundary(lo, hi, target, angle, &still_before) {
            return solved;
        }
    }
    bisect(lo, hi, precision, &still_before)
}

/// One element of a day, before it becomes the result's own type.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct DailyElement<T> {
    pub element: T,
    pub start_ms: i64,
    pub end_ms: i64,
    pub is_active_at_sunrise: bool,
}

/// The day an element is looked for in, and how far to look.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct DailySearch {
    pub sunrise_ms: i64,
    pub next_sunrise_ms: i64,
    pub search_window_hours: f64,
    pub precision: SearchPrecision,
    pub max_per_day: usize,
}

/// The first element's start is searched backwards and may precede sunrise.
pub fn find_daily_elements<T>(
    day: &DailySearch,
    element_at_sunrise: T,
    index_of: impl Fn(&T) -> i32,
    get_index_at_time: &dyn Fn(i64) -> i32,
    compute_element_at_time: impl Fn(i64) -> T,
    angle: Option<&ElementAngle<'_>>,
) -> Result<Vec<DailyElement<T>>, PanchangError> {
    let mut results: Vec<DailyElement<T>> = Vec::new();
    let mut cursor = day.sunrise_ms;
    let mut at_sunrise = Some(element_at_sunrise);

    let index_at_next_sunrise = get_index_at_time(day.next_sunrise_ms);

    while cursor < day.next_sunrise_ms {
        let is_active_at_sunrise = at_sunrise.is_some();
        let element = at_sunrise
            .take()
            .unwrap_or_else(|| compute_element_at_time(cursor));
        let index = index_of(&element);

        let start_ms = if is_active_at_sunrise {
            let precision = day.precision;
            find_start_time(cursor, index, get_index_at_time, 36.0, precision, angle)
        } else {
            cursor
        };

        // `None` where the element outlasts the day.
        let raw_end = if index_at_next_sunrise == index {
            None
        } else {
            let search_end = (cursor as f64 + day.search_window_hours * 3_600_000.0) as i64;
            let precision = day.precision;
            Some(find_transition_time(
                cursor,
                search_end,
                index,
                get_index_at_time,
                precision,
                angle,
            )?)
        };
        let end_ms = raw_end.map_or(day.next_sunrise_ms, |end| end.min(day.next_sunrise_ms));
        results.push(DailyElement {
            element,
            start_ms,
            end_ms,
            is_active_at_sunrise,
        });

        match raw_end {
            Some(end) if end < day.next_sunrise_ms => cursor = end + 1,
            _ => break,
        }
        if results.len() >= day.max_per_day {
            break;
        }
    }

    Ok(results)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::json::Json;
    use crate::testing::read_golden;

    /// The polynomial the golden was made with: no transcendental, so a difference is the solver's.
    fn synthetic(epoch: i64) -> impl Fn(i64) -> f64 {
        move |ms| {
            let t = (ms - epoch) as f64 / 3_600_000.0;
            12.7 + 0.55 * t + 0.0004 * t * t - 0.0000009 * t * t * t
        }
    }

    fn turn(x: f64) -> f64 {
        (x % 360.0 + 360.0) % 360.0
    }

    fn ms(json: &Json) -> i64 {
        json.num() as i64
    }

    fn maybe(json: &Json) -> Option<i64> {
        (*json != Json::Null).then(|| ms(json))
    }

    #[test]
    fn searches_land_on_the_typescripts_millisecond() {
        let golden = read_golden("utils/utils-golden.json");
        let angle_at = synthetic(ms(golden.get("solverEpoch")));
        let index_at = |t: i64| (turn(angle_at(t)) / 12.0).floor() as i32;
        let angle = ElementAngle {
            angle_at: &angle_at,
            span_deg: 12.0,
        };
        let given = |case: &Json| match case.get("withAngle") {
            Json::Bool(true) => Some(&angle),
            _ => None,
        };

        let transitions = golden.get("transitions").items();
        assert_eq!(transitions.len(), 64);
        for case in transitions {
            let start = ms(case.get("startMs"));
            let end = start + ms(case.get("windowHours")) * 3_600_000;
            let index = case.get("idx").num() as i32;
            let precision = STANDARD_PRECISION;
            let got = find_transition_time(start, end, index, &index_at, precision, given(case));
            match (got, case.get("value")) {
                (Err(e), want) => assert_eq!(e.code().as_str(), want.str(), "{case:?}"),
                (Ok(got), want) => assert_eq!(got, ms(want), "{case:?}"),
            }
        }

        let starts = golden.get("starts").items();
        assert_eq!(starts.len(), 64);
        for case in starts {
            let got = find_start_time(
                ms(case.get("fromMs")),
                case.get("idx").num() as i32,
                &index_at,
                case.get("backHours").num(),
                STANDARD_PRECISION,
                given(case),
            );
            assert_eq!(got, ms(case.get("value")), "{case:?}");
        }

        for case in golden.get("boundaries").items() {
            let (lo, hi) = (case.get("loMs").num(), case.get("hiMs").num());
            let before = |t: i64| index_at(t) == index_at(lo as i64);
            let got = solve_element_boundary(lo, hi, &angle, &before);
            assert_eq!(got, maybe(case.get("element")), "{case:?}");
        }

        let crossings = golden.get("crossings").items();
        assert!(crossings.iter().any(|c| *c.get("value") == Json::Null));
        for case in crossings {
            let (lo, hi) = (case.get("loMs").num(), case.get("hiMs").num());
            let target = case.get("target").num();
            let before = |t: i64| turn(angle_at(t)) < target;
            let got = solve_angle_crossing(lo, hi, target, &angle_at, &before);
            assert_eq!(got, maybe(case.get("value")), "{case:?}");
        }

        let days = golden.get("daily").items();
        assert_eq!(days.len(), 6);
        for case in days {
            let day = DailySearch {
                sunrise_ms: ms(case.get("sunriseMs")),
                next_sunrise_ms: ms(case.get("nextSunriseMs")),
                search_window_hours: 36.0,
                precision: STANDARD_PRECISION,
                max_per_day: 5,
            };
            let first = index_at(day.sunrise_ms);
            let got = find_daily_elements(&day, first, |&i| i, &index_at, index_at, Some(&angle));
            let want = case.get("elements").items().iter();
            let want: Vec<_> = want
                .map(|e| DailyElement {
                    element: e.get("index").num() as i32,
                    start_ms: ms(e.get("startTime")),
                    end_ms: ms(e.get("endTime")),
                    is_active_at_sunrise: *e.get("isActiveAtSunrise") == Json::Bool(true),
                })
                .collect();
            assert_eq!(got, Ok(want));
        }
    }

    #[test]
    fn a_transition_past_the_window_is_found_for_a_day_more() {
        let golden = read_golden("utils/edges-golden.json");
        for case in golden.get("lateTransitions").items() {
            let end = 36 * 3_600_000;
            let changes = end + ms(case.get("hoursAfter")) * 3_600_000;
            let index_at = |t: i64| i32::from(t >= changes);
            let got = find_transition_time(0, end, 0, &index_at, STANDARD_PRECISION, None);
            match (got, case.get("value")) {
                (Err(e), want) => assert_eq!(e.code().as_str(), want.str(), "{case:?}"),
                (Ok(got), want) => assert_eq!(got, ms(want), "{case:?}"),
            }
        }
    }

    #[test]
    fn a_step_onto_a_fractional_lower_bracket_is_kept() {
        let golden = read_golden("utils/edges-golden.json");
        let crossing = 1000.3;
        let angle_at = |t: i64| 10.0 + (t as f64 - crossing) * 1e-6;
        let before = |t: i64| (t as f64) < crossing;
        let got = solve_angle_crossing(1000.5, 64_000.5, 10.0, &angle_at, &before);
        assert_eq!(got, maybe(golden.get("fractionalBracket")));
    }
}
