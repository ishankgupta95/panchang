use crate::types::unlocalized::{UnlocalizedChoghadiyaSlot, UnlocalizedInfo};
use crate::types::{ChoghadiyaQuality, JsDate, Text};
use crate::utils::slots::{build_equal_slots, VARA_CHALDEAN_START};

const CHOGHADIYA_QUALITY: [ChoghadiyaQuality; 7] = [
    ChoghadiyaQuality::Inauspicious, // 0 Udveg (Sun)
    ChoghadiyaQuality::Neutral,      // 1 Char (Venus)
    ChoghadiyaQuality::Auspicious,   // 2 Labh (Mercury)
    ChoghadiyaQuality::Auspicious,   // 3 Amrit (Moon), most auspicious
    ChoghadiyaQuality::Inauspicious, // 4 Kaal (Saturn)
    ChoghadiyaQuality::Auspicious,   // 5 Shubh (Jupiter)
    ChoghadiyaQuality::Inauspicious, // 6 Rog (Mars)
];

const DAY_START_INDEX: [i32; 7] = VARA_CHALDEAN_START;

/// Night runs its own succession, not the day cycle restarted at another name.
const NIGHT_SEQUENCE: [i32; 7] = [0, 5, 3, 1, 6, 4, 2];

/// Position in [`NIGHT_SEQUENCE`] of each weekday's first night slot.
const NIGHT_START_POS: [i32; 7] = [1, 3, 5, 0, 2, 4, 6];

fn build_slots(
    reference_ms: i64,
    duration_ms: i64,
    index_for: impl Fn(i32) -> i32,
    name_fn: &dyn Fn(i32) -> Text,
    quality_name_fn: &dyn Fn(ChoghadiyaQuality) -> Text,
    count: i32,
) -> Vec<UnlocalizedChoghadiyaSlot> {
    build_equal_slots(reference_ms, duration_ms as f64, count, |i, start, end| {
        let index = index_for(i);
        let quality = CHOGHADIYA_QUALITY[index as usize];
        UnlocalizedChoghadiyaSlot {
            start: JsDate::from_ms(start),
            end: JsDate::from_ms(end),
            index,
            name: name_fn(index),
            quality,
            quality_name: quality_name_fn(quality),
        }
    })
}

/// `vara_index` 0 = Sunday … 6 = Saturday.
pub fn compute_choghadiya(
    sunrise_ms: i64,
    sunset_ms: i64,
    next_sunrise_ms: i64,
    vara_index: i32,
    name_fn: &dyn Fn(i32) -> Text,
    quality_name_fn: &dyn Fn(ChoghadiyaQuality) -> Text,
) -> UnlocalizedInfo<UnlocalizedChoghadiyaSlot> {
    let day_ms = sunset_ms - sunrise_ms;
    let night_ms = next_sunrise_ms - sunset_ms;

    let day_start = DAY_START_INDEX[vara_index as usize];
    let night_pos = NIGHT_START_POS[vara_index as usize];
    let day_index = |i| (day_start + i) % 7;
    let night_index = |i| NIGHT_SEQUENCE[((night_pos + i) % 7) as usize];

    UnlocalizedInfo {
        day: build_slots(sunrise_ms, day_ms, day_index, name_fn, quality_name_fn, 8),
        night: build_slots(
            sunset_ms,
            night_ms,
            night_index,
            name_fn,
            quality_name_fn,
            8,
        ),
    }
}
