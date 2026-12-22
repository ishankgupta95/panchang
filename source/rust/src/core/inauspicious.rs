use crate::types::unlocalized::UtcWindow;
use crate::types::{JsDate, PanchangError};
use crate::utils::constants::{GULIKA_SLOTS, RAHU_KALAM_SLOTS, YAMAGANDA_SLOTS};
use crate::utils::validation::{assert_vara_index, validate_date, Years};

pub fn compute_inauspicious_period(
    sunrise_ms: i64,
    sunset_ms: i64,
    vara_index: i32,
    slot_table: &[i32; 7],
) -> Result<UtcWindow, PanchangError> {
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(sunset_ms, Years::Any)?;
    assert_vara_index(vara_index, "varaIndex")?;
    let day_duration_ms = (sunset_ms - sunrise_ms) as f64;
    let slot_duration_ms = day_duration_ms / 8.0;
    let slot_index = f64::from(slot_table[vara_index as usize]);

    let start = (sunrise_ms as f64 + slot_index * slot_duration_ms) as i64;
    let end = (start as f64 + slot_duration_ms) as i64;

    Ok(UtcWindow {
        start: JsDate::from_ms(start),
        end: JsDate::from_ms(end),
    })
}

/// Rahu Kalam: one of the 8 equal daytime slots, chosen by weekday (`vara_index` 0 = Sunday … 6 =
/// Saturday; any other value is `INVALID_INPUT`, an instant that is no date `INVALID_DATE`).
pub fn compute_rahu_kalam(
    sunrise_ms: i64,
    sunset_ms: i64,
    vara_index: i32,
) -> Result<UtcWindow, PanchangError> {
    compute_inauspicious_period(sunrise_ms, sunset_ms, vara_index, &RAHU_KALAM_SLOTS)
}

/// Gulika Kalam: the inauspicious period ruled by Saturn's son Gulika (`vara_index` 0 = Sunday … 6 =
/// Saturday; any other value is `INVALID_INPUT`).
pub fn compute_gulika_kalam(
    sunrise_ms: i64,
    sunset_ms: i64,
    vara_index: i32,
) -> Result<UtcWindow, PanchangError> {
    compute_inauspicious_period(sunrise_ms, sunset_ms, vara_index, &GULIKA_SLOTS)
}

/// Yamaganda: the inauspicious period associated with Yama (`vara_index` 0 = Sunday … 6 = Saturday; any
/// other value is `INVALID_INPUT`).
pub fn compute_yamaganda(
    sunrise_ms: i64,
    sunset_ms: i64,
    vara_index: i32,
) -> Result<UtcWindow, PanchangError> {
    compute_inauspicious_period(sunrise_ms, sunset_ms, vara_index, &YAMAGANDA_SLOTS)
}
