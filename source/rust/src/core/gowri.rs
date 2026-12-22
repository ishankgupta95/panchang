use crate::types::unlocalized::{UnlocalizedGowriSlot, UnlocalizedInfo};
use crate::types::{ChoghadiyaQuality, JsDate, PanchangError, Text};
use crate::utils::slots::build_equal_slots;
use crate::utils::validation::{assert_vara_index, validate_date, Years};

/// Per the Pambu-Panchangam labels; this Tamil table has no neutral slots, unlike North-Indian variants.
const GOWRI_QUALITY: [ChoghadiyaQuality; 8] = [
    ChoghadiyaQuality::Auspicious,   // 0 Udyog (Uthi: Good)
    ChoghadiyaQuality::Auspicious,   // 1 Amrit (Amirdha: Best)
    ChoghadiyaQuality::Inauspicious, // 2 Roga (Rogam: Evil)
    ChoghadiyaQuality::Auspicious,   // 3 Laabh (Laabam: Gain)
    ChoghadiyaQuality::Auspicious,   // 4 Shubh (Sugam: Good)
    ChoghadiyaQuality::Inauspicious, // 5 Kaal (Visham: Bad)
    ChoghadiyaQuality::Auspicious,   // 6 Dhan (Dhanam: Wealth)
    ChoghadiyaQuality::Inauspicious, // 7 Chal (Soram: Bad)
];

/// Verbatim from the Pambu Panchangam table (rows Sun=0 … Sat=6), NOT a rotating cycle: the columns are
/// not even permutations.
const DAY_GRID: [[i32; 8]; 7] = [
    [0, 1, 2, 3, 6, 4, 7, 5], // Sun: Udyog Amrit Roga Laabh Dhan Shubh Chal Kaal
    [1, 5, 2, 3, 6, 4, 7, 0], // Mon: Amrit Kaal Roga Laabh Dhan Shubh Chal Udyog
    [2, 3, 6, 4, 7, 0, 5, 1], // Tue: Roga Laabh Dhan Shubh Chal Udyog Kaal Amrit
    [3, 6, 4, 7, 5, 0, 1, 2], // Wed: Laabh Dhan Shubh Chal Kaal Udyog Amrit Roga
    [6, 4, 7, 0, 1, 5, 2, 3], // Thu: Dhan Shubh Chal Udyog Amrit Kaal Roga Laabh
    [4, 7, 0, 5, 1, 2, 3, 6], // Fri: Shubh Chal Udyog Kaal Amrit Roga Laabh Dhan
    [7, 0, 5, 1, 2, 3, 6, 4], // Sat: Chal Udyog Kaal Amrit Roga Laabh Dhan Shubh
];

const NIGHT_GRID: [[i32; 8]; 7] = [
    [6, 4, 7, 5, 0, 1, 2, 3], // Sun: Dhan Shubh Chal Kaal Udyog Amrit Roga Laabh
    [4, 7, 0, 1, 5, 2, 3, 6], // Mon: Shubh Chal Udyog Amrit Kaal Roga Laabh Dhan
    [7, 0, 5, 1, 2, 3, 6, 4], // Tue: Chal Udyog Kaal Amrit Roga Laabh Dhan Shubh
    [0, 1, 2, 3, 6, 4, 7, 5], // Wed: Udyog Amrit Roga Laabh Dhan Shubh Chal Kaal
    [1, 5, 2, 3, 6, 4, 7, 0], // Thu: Amrit Kaal Roga Laabh Dhan Shubh Chal Udyog
    [2, 3, 6, 4, 7, 0, 5, 1], // Fri: Roga Laabh Dhan Shubh Chal Udyog Kaal Amrit
    // Sat: Laabh Dhan Shubh Chal Udyog Kaal Amrit Chal (Chal twice, no Roga); verbatim from the source
    [3, 6, 4, 7, 0, 5, 1, 7],
];

fn build_slots(
    reference_ms: i64,
    duration_ms: i64,
    grid: &[i32; 8],
    name_fn: &dyn Fn(i32) -> Text,
    quality_name_fn: &dyn Fn(ChoghadiyaQuality) -> Text,
) -> Vec<UnlocalizedGowriSlot> {
    build_equal_slots(reference_ms, duration_ms as f64, 8, |i, start, end| {
        let index = grid[i as usize];
        let quality = GOWRI_QUALITY[index as usize];
        UnlocalizedGowriSlot {
            start: JsDate::from_ms(start),
            end: JsDate::from_ms(end),
            index,
            name: name_fn(index),
            quality,
            quality_name: quality_name_fn(quality),
        }
    })
}

/// The 16 Gowri Panchangam (Gowri Nalla Neram) slots for a day, 8 per half; `vara_index` 0 = Sunday …
/// 6 = Saturday (any other value is `INVALID_INPUT`, an instant that is no date `INVALID_DATE`),
/// `name_fn` names slot index 0-7.
pub fn compute_gowri_panchangam(
    sunrise_ms: i64,
    sunset_ms: i64,
    next_sunrise_ms: i64,
    vara_index: i32,
    name_fn: &dyn Fn(i32) -> Text,
    quality_name_fn: &dyn Fn(ChoghadiyaQuality) -> Text,
) -> Result<UnlocalizedInfo<UnlocalizedGowriSlot>, PanchangError> {
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(sunset_ms, Years::Any)?;
    validate_date(next_sunrise_ms, Years::Any)?;
    assert_vara_index(vara_index, "varaIndex")?;
    let day_ms = sunset_ms - sunrise_ms;
    let night_ms = next_sunrise_ms - sunset_ms;
    let day = &DAY_GRID[vara_index as usize];
    let night = &NIGHT_GRID[vara_index as usize];

    Ok(UnlocalizedInfo {
        day: build_slots(sunrise_ms, day_ms, day, name_fn, quality_name_fn),
        night: build_slots(sunset_ms, night_ms, night, name_fn, quality_name_fn),
    })
}
