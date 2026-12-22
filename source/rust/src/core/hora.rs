use crate::types::unlocalized::{UnlocalizedHoraSlot, UnlocalizedInfo};
use crate::types::{JsDate, Text};
use crate::utils::slots::{build_equal_slots, VARA_CHALDEAN_START};

/// Planet indices are Chaldean order: Sun(0), Venus(1), Mercury(2), Moon(3), Saturn(4), Jupiter(5),
/// Mars(6).
const DAY_FIRST_HORA: [i32; 7] = VARA_CHALDEAN_START;

fn build_horas(
    reference_ms: i64,
    duration_ms: i64,
    first_planet_index: i32,
    name_fn: &dyn Fn(i32) -> Text,
    count: i32,
) -> Vec<UnlocalizedHoraSlot> {
    build_equal_slots(reference_ms, duration_ms as f64, count, |i, start, end| {
        let planet_index = (first_planet_index + i) % 7;
        UnlocalizedHoraSlot {
            start: JsDate::from_ms(start),
            end: JsDate::from_ms(end),
            planet_index,
            planet: name_fn(planet_index),
        }
    })
}

/// `vara_index` 0 = Sunday … 6 = Saturday.
pub fn compute_hora(
    sunrise_ms: i64,
    sunset_ms: i64,
    next_sunrise_ms: i64,
    vara_index: i32,
    name_fn: &dyn Fn(i32) -> Text,
) -> UnlocalizedInfo<UnlocalizedHoraSlot> {
    let day_ms = sunset_ms - sunrise_ms;
    let night_ms = next_sunrise_ms - sunset_ms;
    let first_day = DAY_FIRST_HORA[vara_index as usize];
    let first_night = (first_day + 12) % 7;

    UnlocalizedInfo {
        day: build_horas(sunrise_ms, day_ms, first_day, name_fn, 12),
        night: build_horas(sunset_ms, night_ms, first_night, name_fn, 12),
    }
}
