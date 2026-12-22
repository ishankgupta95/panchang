use super::ephemeris::Ephemeris;
use super::lunation::{next_moon_quarter, search_moon_quarter};
use crate::jsnum::iso_string;
use crate::types::{
    JsDate, MoonPhaseEvent, MoonPhaseName, PanchangError, PanchangErrorCode, Timezone,
};
use crate::utils::timezone::{clamp_to_supported, local_year_window};
use crate::utils::validation::{validate_date, validate_local_year_window, Years};
use crate::utils::zones::Zones;

const DAY_MS: i64 = 86_400_000;

/// Every lunar-phase event whose instant falls within `[start_ms, end_ms]` inclusive, ascending.
pub fn compute_moon_phases_in_range(
    ephemeris: &Ephemeris,
    start_ms: i64,
    end_ms: i64,
) -> Result<Vec<MoonPhaseEvent>, PanchangError> {
    validate_date(start_ms, Years::Supported)?;
    validate_date(end_ms, Years::Supported)?;
    if start_ms > end_ms {
        return Err(PanchangError::new(
            format!(
                "start ({}) must be ≤ end ({})",
                iso_string(start_ms),
                iso_string(end_ms)
            ),
            PanchangErrorCode::InvalidInput,
        ));
    }

    let mut out = Vec::new();

    let mut quarter = search_moon_quarter(ephemeris, start_ms - 31 * DAY_MS)?;
    let max_steps = ((end_ms - start_ms) as f64 / DAY_MS as f64 / 6.0).ceil() as i64 + 60;
    for _ in 0..max_steps {
        if quarter.time > end_ms {
            break;
        }
        if quarter.time >= start_ms {
            out.push(MoonPhaseEvent {
                phase: MoonPhaseName::ALL[quarter.quarter as usize],
                time: JsDate::from_ms(quarter.time),
            });
        }
        quarter = next_moon_quarter(ephemeris, quarter)?;
    }
    Ok(out)
}

/// Every principal phase whose instant falls in local calendar year `year`, each boundary at its own
/// offset.
pub fn compute_moon_phases_for_year(
    ephemeris: &Ephemeris,
    year: i32,
    timezone: &Timezone,
    zones: &Zones,
) -> Result<Vec<MoonPhaseEvent>, PanchangError> {
    let (start, end) = local_year_window(year, timezone, zones)?;
    validate_local_year_window(year, start, end)?;
    compute_moon_phases_in_range(
        ephemeris,
        clamp_to_supported(start),
        clamp_to_supported(end),
    )
}
