use super::karana::get_karana_index_at_time;
use crate::types::unlocalized::{UnlocalizedBhadraInfo, UnlocalizedBhadraVasaSegment};
use crate::types::BhadraLocation::{self, Earth, Heaven, Paatal};
use crate::types::{JsDate, Text};
use crate::utils::angle::normalize360;
use crate::utils::constants::KARANA_SPAN;
use crate::utils::search::{solve_element_boundary, ElementAngle};

const KARANA_CYCLE_LENGTH: i32 = (360.0 / KARANA_SPAN) as i32;

/// Karana indices: 0 = Kimstughna, 1-56 = the 7-karana movable cycle repeating, 57-59 = the fixed end
/// karanas; Vishti is the 7th movable.
pub fn is_vishti_karana(karana_index: i32) -> bool {
    if karana_index <= 0 || karana_index >= 57 {
        return false;
    }
    (karana_index - 1) % 7 == 6
}

/// Bhadra-vāsa (abode) by the Moon's rashi during the window, per Muhurta Chintamani.
const VASA_BY_RASHI: [BhadraLocation; 12] = [
    Heaven, // 0 Mesha
    Heaven, // 1 Vrishabha
    Heaven, // 2 Mithuna
    Earth,  // 3 Karka
    Earth,  // 4 Simha
    Paatal, // 5 Kanya
    Paatal, // 6 Tula
    Heaven, // 7 Vrischika
    Paatal, // 8 Dhanu
    Paatal, // 9 Makara
    Earth,  // 10 Kumbha
    Earth,  // 11 Meena
];

pub fn bhadra_vasa_for_rashi(rashi_index: i32) -> BhadraLocation {
    VASA_BY_RASHI[rashi_index.rem_euclid(12) as usize]
}

const RASHI_SPAN: f64 = 30.0;

const BRACKET_MS: f64 = 120_000.0;
const MAX_BRACKET_ITERS: usize = 30;

/// Halves `[lo, hi]` until it is narrower than `BRACKET_MS`. The ends are doubles, as in JavaScript: a
/// midpoint keeps its half millisecond, which is cut off only where the sky is asked.
fn narrow(mut lo: f64, mut hi: f64, still_before: &dyn Fn(i64) -> bool) -> (f64, f64) {
    for _ in 0..MAX_BRACKET_ITERS {
        if hi - lo <= BRACKET_MS {
            break;
        }
        let mid = (lo + hi) / 2.0;
        if still_before(mid as i64) {
            lo = mid;
        } else {
            hi = mid;
        }
    }
    (lo, hi)
}

/// `start`/`end` are the true karana boundaries, so they may fall outside the day.
pub fn compute_bhadra_kaal(
    sunrise_ms: i64,
    next_sunrise_ms: i64,
    get_moon: &dyn Fn(i64) -> f64,
    get_sun: &dyn Fn(i64) -> f64,
    location_name_fn: &dyn Fn(BhadraLocation) -> Text,
) -> Option<UnlocalizedBhadraInfo> {
    let karana_at = |ms: i64| get_karana_index_at_time(ms, get_moon, get_sun);
    let day_length_ms = (next_sunrise_ms - sunrise_ms) as f64;

    let sunrise_karana = karana_at(sunrise_ms);

    if !is_vishti_karana(sunrise_karana) {
        let next_sunrise_karana = karana_at(next_sunrise_ms);
        let mut traverses_vishti = false;
        let mut k = sunrise_karana;
        for _ in 0..KARANA_CYCLE_LENGTH + 2 {
            if k == next_sunrise_karana {
                break;
            }
            k = (k + 1) % KARANA_CYCLE_LENGTH;
            if is_vishti_karana(k) {
                traverses_vishti = true;
                break;
            }
        }
        if !traverses_vishti {
            return None;
        }
    }

    let (vishti_sample_ms, vishti_karana_index) = if is_vishti_karana(sunrise_karana) {
        (sunrise_ms, sunrise_karana)
    } else {
        const SAMPLE_COUNT: i32 = 24;
        (1..=SAMPLE_COUNT).find_map(|i| {
            let offset = (day_length_ms * f64::from(i)) / f64::from(SAMPLE_COUNT);
            let ms = (sunrise_ms as f64 + offset) as i64;
            let k = karana_at(ms);
            is_vishti_karana(k).then_some((ms, k))
        })?
    };

    let elongation = |ms: i64| get_moon(ms) - get_sun(ms);
    let angle = ElementAngle {
        angle_at: &elongation,
        span_deg: 360.0 / f64::from(KARANA_CYCLE_LENGTH),
    };

    let search_start = vishti_sample_ms - 18 * 3_600_000;
    let start_ms = if karana_at(search_start) == vishti_karana_index {
        search_start
    } else {
        let still_before = |ms: i64| karana_at(ms) != vishti_karana_index;
        let (lo, hi) = narrow(search_start as f64, vishti_sample_ms as f64, &still_before);
        solve_element_boundary(lo, hi, &angle, &still_before).unwrap_or(hi as i64)
    };

    let search_end = vishti_sample_ms + 18 * 3_600_000;
    let end_ms = if karana_at(search_end) == vishti_karana_index {
        search_end
    } else {
        let still_before = |ms: i64| karana_at(ms) == vishti_karana_index;
        let (lo, hi) = narrow(vishti_sample_ms as f64, search_end as f64, &still_before);
        solve_element_boundary(lo, hi, &angle, &still_before).unwrap_or(hi as i64)
    };

    let rashi_at = |ms: i64| (normalize360(get_moon(ms)) / RASHI_SPAN).floor() as i32 % 12;
    let rashi_angle = ElementAngle {
        angle_at: get_moon,
        span_deg: RASHI_SPAN,
    };
    let segment = |start: f64, end: i64, rashi: i32| {
        let location = bhadra_vasa_for_rashi(rashi);
        UnlocalizedBhadraVasaSegment {
            start: JsDate::from_ms(start as i64),
            end: JsDate::from_ms(end),
            location,
            location_name: location_name_fn(location),
        }
    };

    let mut vasa = Vec::new();
    let mut seg_start_ms = start_ms as f64;
    let mut seg_rashi = rashi_at(start_ms);
    while rashi_at(end_ms) != seg_rashi {
        let still_before = |ms: i64| rashi_at(ms) == seg_rashi;
        let (lo, hi) = narrow(seg_start_ms, end_ms as f64, &still_before);
        let solved = solve_element_boundary(lo, hi, &rashi_angle, &still_before);
        let cross_ms = solved.map_or(hi, |ms| ms as f64);
        vasa.push(segment(seg_start_ms, cross_ms as i64, seg_rashi));
        seg_start_ms = cross_ms;
        seg_rashi = (seg_rashi + 1) % 12;
    }
    vasa.push(segment(seg_start_ms, end_ms, seg_rashi));

    let location = vasa[0].location;
    Some(UnlocalizedBhadraInfo {
        start: JsDate::from_ms(start_ms),
        end: JsDate::from_ms(end_ms),
        location,
        location_name: location_name_fn(location),
        vasa,
        is_active: is_vishti_karana(sunrise_karana),
    })
}
