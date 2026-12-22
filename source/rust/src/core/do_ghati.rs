use crate::types::unlocalized::{UnlocalizedDoGhatiSlot, UnlocalizedInfo};
use crate::types::ChoghadiyaQuality::{self, Auspicious, Inauspicious};
use crate::types::{JsDate, PanchangError, Text};
use crate::utils::slots::build_equal_slots;
use crate::utils::validation::{validate_date, Years};

/// Each muhurta has a fixed presiding deity, so the sequence does NOT rotate by weekday.
const DO_GHATI_QUALITY: [ChoghadiyaQuality; 30] = [
    Inauspicious, // 0 Rudra
    Inauspicious, // 1 Uraga
    Auspicious,   // 2 Mitra
    Inauspicious, // 3 Pitara
    Auspicious,   // 4 Vasu
    Auspicious,   // 5 Ambu
    Auspicious,   // 6 Vishwedeva
    Auspicious,   // 7 Vidhi
    Auspicious,   // 8 Brahma
    Auspicious,   // 9 Indra
    Inauspicious, // 10 Indragni
    Inauspicious, // 11 Daitya
    Auspicious,   // 12 Varuna
    Auspicious,   // 13 Aryama
    Inauspicious, // 14 Bhaga
    Inauspicious, // 15 Ishwara
    Inauspicious, // 16 Ajaikapada
    Auspicious,   // 17 Ahirbudhnya
    Auspicious,   // 18 Pusha
    Auspicious,   // 19 Ashwini
    Inauspicious, // 20 Yama
    Inauspicious, // 21 Agni
    Auspicious,   // 22 Brahma
    Auspicious,   // 23 Chandra
    Auspicious,   // 24 Aditi
    Auspicious,   // 25 Brihaspati
    Auspicious,   // 26 Vishnu
    Auspicious,   // 27 Surya
    Auspicious,   // 28 Tvashta
    Auspicious,   // 29 Samirana
];

fn build_slots(
    reference_ms: i64,
    duration_ms: i64,
    index_base: i32,
    name_fn: &dyn Fn(i32) -> Text,
    quality_name_fn: &dyn Fn(ChoghadiyaQuality) -> Text,
) -> Vec<UnlocalizedDoGhatiSlot> {
    build_equal_slots(reference_ms, duration_ms as f64, 15, |i, start, end| {
        let index = index_base + i;
        let quality = DO_GHATI_QUALITY[index as usize];
        UnlocalizedDoGhatiSlot {
            start: JsDate::from_ms(start),
            end: JsDate::from_ms(end),
            index,
            name: name_fn(index),
            quality,
            quality_name: quality_name_fn(quality),
        }
    })
}

/// The 30 Do Ghati Muhurta slots for a Hindu day, day and night each split into 15 equal slots.
/// `name_fn` gives the translated muhurta name for index 0-29.
pub fn compute_do_ghati(
    sunrise_ms: i64,
    sunset_ms: i64,
    next_sunrise_ms: i64,
    name_fn: &dyn Fn(i32) -> Text,
    quality_name_fn: &dyn Fn(ChoghadiyaQuality) -> Text,
) -> Result<UnlocalizedInfo<UnlocalizedDoGhatiSlot>, PanchangError> {
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(sunset_ms, Years::Any)?;
    validate_date(next_sunrise_ms, Years::Any)?;
    let day_ms = sunset_ms - sunrise_ms;
    let night_ms = next_sunrise_ms - sunset_ms;

    Ok(UnlocalizedInfo {
        day: build_slots(sunrise_ms, day_ms, 0, name_fn, quality_name_fn),
        night: build_slots(sunset_ms, night_ms, 15, name_fn, quality_name_fn),
    })
}
