use crate::types::unlocalized::UnlocalizedDurMuhurtaPeriod;
use crate::types::DayNightSegment::{self, Day, Night};
use crate::types::JsDate;

/// Dur Muhurta ordinals per Vara, from the Muhurta-Chintamani table.
const DUR_MUHURTA_ORDINALS: [&[(i32, DayNightSegment)]; 7] = [
    &[(13, Day)],
    &[(8, Day), (11, Day)],
    &[(3, Day), (6, Night)],
    &[(7, Day)],
    &[(5, Day), (11, Day)],
    &[(3, Day), (8, Day)],
    &[(0, Day), (1, Day)],
];

/// `vara_index` 0 = Sunday … 6 = Saturday.
pub fn compute_dur_muhurta(
    sunrise_ms: i64,
    sunset_ms: i64,
    next_sunrise_ms: i64,
    vara_index: i32,
) -> Vec<UnlocalizedDurMuhurtaPeriod> {
    let day_muhurta_ms = (sunset_ms - sunrise_ms) as f64 / 15.0;
    let night_muhurta_ms = (next_sunrise_ms - sunset_ms) as f64 / 15.0;

    DUR_MUHURTA_ORDINALS[vara_index as usize]
        .iter()
        .map(|&(ordinal, segment)| {
            let (base_ms, muhurta_ms) = match segment {
                Day => (sunrise_ms as f64, day_muhurta_ms),
                Night => (sunset_ms as f64, night_muhurta_ms),
            };
            let at = |n: i32| JsDate::from_ms((base_ms + f64::from(n) * muhurta_ms) as i64);
            UnlocalizedDurMuhurtaPeriod {
                start: at(ordinal),
                end: at(ordinal + 1),
                segment,
            }
        })
        .collect()
}
