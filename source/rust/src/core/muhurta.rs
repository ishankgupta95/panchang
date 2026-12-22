use super::varjyam::collect_nakshatra_offset_windows;
use crate::types::unlocalized::UtcWindow;
use crate::types::{JsDate, PanchangError};
use crate::utils::validation::{validate_date, Years};

/// `new Date` of both ends, which cuts a fraction off.
fn window(start_ms: f64, end_ms: f64) -> UtcWindow {
    UtcWindow {
        start: JsDate::from_ms(start_ms as i64),
        end: JsDate::from_ms(end_ms as i64),
    }
}

/// `length_ms` from the whole millisecond `start_ms` falls in, so its fraction is lost before the end is
/// calculated.
fn window_from(start_ms: f64, length_ms: f64) -> UtcWindow {
    let start_ms = start_ms.trunc();
    window(start_ms, start_ms + length_ms)
}

/// Abhijit Muhurta: the 8th of 15 equal day-muhurtas, centred on local noon; `None` on Wednesday
/// (`vara_index` 3, counting 0 = Sunday), held inauspicious.
pub fn compute_abhijit_muhurta(
    sunrise_ms: i64,
    sunset_ms: i64,
    vara_index: Option<i32>,
) -> Result<Option<UtcWindow>, PanchangError> {
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(sunset_ms, Years::Any)?;
    if vara_index == Some(3) {
        return Ok(None);
    }

    let day_duration_ms = (sunset_ms - sunrise_ms) as f64;
    let muhurta_duration_ms = day_duration_ms / 15.0;
    let start = sunrise_ms as f64 + 7.0 * muhurta_duration_ms;
    Ok(Some(window_from(start, muhurta_duration_ms)))
}

/// Brahma Muhurta: the 14th of the 15 night-muhurtas, from two night-muhurtas to one before sunrise
/// (about 96 to 48 min at an equinox). With only these two instants the night is taken as 24 h minus the
/// daylight (`sunset - sunrise`); `get_daily_panchang` measures it from sunset to the next sunrise
/// instead, the night Pratah Sandhya uses, which moves the window by seconds and puts its midpoint
/// exactly on Pratah Sandhya's start.
pub fn compute_brahma_muhurta(sunrise_ms: i64, sunset_ms: i64) -> Result<UtcWindow, PanchangError> {
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(sunset_ms, Years::Any)?;
    let night_duration_ms = 86_400_000 - (sunset_ms - sunrise_ms);
    Ok(brahma_muhurta_for_night(sunrise_ms, night_duration_ms))
}

/// Brahma Muhurta for a night of `night_duration_ms`: `[sunrise - 2N/15, sunrise - N/15]`.
pub fn brahma_muhurta_for_night(sunrise_ms: i64, night_duration_ms: i64) -> UtcWindow {
    let muhurta_duration_ms = night_duration_ms as f64 / 15.0;
    let end = (sunrise_ms as f64 - muhurta_duration_ms).trunc();
    window(end - muhurta_duration_ms, end)
}

/// Vijaya Muhurta: the 11th of 15 equal day-muhurtas.
pub fn compute_vijaya_muhurta(sunrise_ms: i64, sunset_ms: i64) -> Result<UtcWindow, PanchangError> {
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(sunset_ms, Years::Any)?;
    let day_duration_ms = (sunset_ms - sunrise_ms) as f64;
    let muhurta_duration_ms = day_duration_ms / 15.0;
    let start = sunrise_ms as f64 + 10.0 * muhurta_duration_ms;
    Ok(window_from(start, muhurta_duration_ms))
}

/// Godhuli Muhurta: a fixed 48 min symmetric about sunset, the modern panchang convention.
pub fn compute_godhuli_muhurta(sunset_ms: i64) -> Result<UtcWindow, PanchangError> {
    validate_date(sunset_ms, Years::Any)?;
    let half_ms = 24 * 60_000;
    Ok(UtcWindow {
        start: JsDate::from_ms(sunset_ms - half_ms),
        end: JsDate::from_ms(sunset_ms + half_ms),
    })
}

/// Nishita Muhurta: the 8th of 15 night-muhurtas; Janmashtami anchors here.
pub fn compute_nishita_muhurta(
    sunset_ms: i64,
    next_sunrise_ms: i64,
) -> Result<UtcWindow, PanchangError> {
    validate_date(sunset_ms, Years::Any)?;
    validate_date(next_sunrise_ms, Years::Any)?;
    let night_duration_ms = (next_sunrise_ms - sunset_ms) as f64;
    let muhurta_duration_ms = night_duration_ms / 15.0;
    let start = sunset_ms as f64 + 7.0 * muhurta_duration_ms;
    Ok(window_from(start, muhurta_duration_ms))
}

/// Amrit Kala windows of a Hindu day, anchored at each nakshatra's OWN start and belonging to the day
/// their START falls in. `get_moon` returns degrees in [0, 360); a nakshatra read outside 0..26 from an
/// unwrapped value contributes none.
pub fn compute_amrit_kala_windows(
    sunrise_ms: i64,
    next_sunrise_ms: i64,
    get_moon: &dyn Fn(i64) -> f64,
) -> Result<Vec<UtcWindow>, PanchangError> {
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(next_sunrise_ms, Years::Any)?;
    let spells = |nakshatra_index: i32, start_ms: i64, end_ms: i64| {
        let Some(&offset) = usize::try_from(nakshatra_index)
            .ok()
            .and_then(|i| AMRIT_KALA_OFFSET_GHATIKAS.get(i))
        else {
            return Vec::new();
        };
        let ghatika_ms = (end_ms - start_ms) as f64 / 60.0;
        let start = start_ms as f64 + f64::from(offset) * ghatika_ms;
        // Unlike the muhurtas, the end is calculated from the start with its fraction.
        vec![window(start, start + 4.0 * ghatika_ms)]
    };
    Ok(collect_nakshatra_offset_windows(
        sunrise_ms,
        next_sunrise_ms,
        get_moon,
        &spells,
    ))
}

/// Madhyahna: solar noon ±24 min (one muhurta); Ganesh Chaturthi anchors here.
pub fn compute_madhyahna(sunrise_ms: i64, sunset_ms: i64) -> Result<UtcWindow, PanchangError> {
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(sunset_ms, Years::Any)?;
    let half_ms = 24.0 * 60_000.0;
    let noon_ms = (sunrise_ms + sunset_ms) as f64 / 2.0;
    Ok(window(noon_ms - half_ms, noon_ms + half_ms))
}

/// Pratah Sandhya: `nightDuration / 10` ending exactly at sunrise; asymmetric by convention.
pub fn compute_pratah_sandhya(
    sunrise_ms: i64,
    sunset_ms: i64,
    next_sunrise_ms: i64,
) -> Result<UtcWindow, PanchangError> {
    validate_date(sunrise_ms, Years::Any)?;
    validate_date(sunset_ms, Years::Any)?;
    validate_date(next_sunrise_ms, Years::Any)?;
    let width_ms = (next_sunrise_ms - sunset_ms) as f64 / 10.0;
    Ok(window(sunrise_ms as f64 - width_ms, sunrise_ms as f64))
}

/// Sayahna Sandhya: `nightDuration / 10` starting exactly at sunset; asymmetric by convention.
pub fn compute_sayahna_sandhya(
    sunset_ms: i64,
    next_sunrise_ms: i64,
) -> Result<UtcWindow, PanchangError> {
    validate_date(sunset_ms, Years::Any)?;
    validate_date(next_sunrise_ms, Years::Any)?;
    let width_ms = (next_sunrise_ms - sunset_ms) as f64 / 10.0;
    Ok(window(sunset_ms as f64, sunset_ms as f64 + width_ms))
}

/// Recovered from the reference almanac's corpus: no published Amrita-Ghati table uses this
/// start-of-nakshatra anchoring.
pub const AMRIT_KALA_OFFSET_GHATIKAS: [i32; 27] = [
    42, // 0 Ashwini
    48, // 1 Bharani
    54, // 2 Krittika
    52, // 3 Rohini
    38, // 4 Mrigashira
    35, // 5 Ardra
    54, // 6 Punarvasu
    44, // 7 Pushya
    56, // 8 Ashlesha
    54, // 9 Magha
    44, // 10 Purva Phalguni
    42, // 11 Uttara Phalguni
    45, // 12 Hasta
    44, // 13 Chitra
    38, // 14 Swati
    38, // 15 Vishakha
    34, // 16 Anuradha
    38, // 17 Jyeshtha
    44, // 18 Mula
    48, // 19 Purva Ashadha
    44, // 20 Uttara Ashadha
    34, // 21 Shravana
    34, // 22 Dhanishtha
    42, // 23 Shatabhisha
    40, // 24 Purva Bhadrapada
    48, // 25 Uttara Bhadrapada
    54, // 26 Revati
];
