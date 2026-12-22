use super::ephemeris::Ephemeris;
use super::rise_set::{Direction, RiseSetBody};
use super::rise_set_cache::resolve_event;
use crate::jsnum::{iso_string, to_text};
use crate::types::{GeoLocation, PanchangError, PanchangErrorCode};
use crate::utils::validation::validate_location;

/// First sunrise at or after the given UTC search start; `NO_SUNRISE` under midnight sun or polar night.
/// The TypeScript looks 2 days ahead when `limit_days` is not given. A search that would reach 2^52 ms
/// from 1970, where the solver cannot resolve a millisecond, gives `INVALID_DATE`.
pub fn compute_sunrise(
    ephemeris: &Ephemeris,
    search_from_ms: i64,
    location: &GeoLocation,
    limit_days: f64,
) -> Result<i64, PanchangError> {
    validate_location(location)?;
    let (body, direction) = (RiseSetBody::Sun, Direction::Rise);
    resolve_event(
        ephemeris,
        body,
        direction,
        search_from_ms,
        location,
        limit_days,
    )?
    .ok_or_else(|| {
        PanchangError::new(
            format!(
                "{}. This location may be experiencing midnight sun or polar night.",
                not_found("sunrise", search_from_ms, location, limit_days)
            ),
            PanchangErrorCode::NoSunrise,
        )
    })
}

/// First sunset at or after the given UTC search start; `NO_SUNSET` under midnight sun or polar night.
/// The TypeScript looks 2 days ahead when `limit_days` is not given. A search that would reach 2^52 ms
/// from 1970 gives `INVALID_DATE`.
pub fn compute_sunset(
    ephemeris: &Ephemeris,
    search_from_ms: i64,
    location: &GeoLocation,
    limit_days: f64,
) -> Result<i64, PanchangError> {
    validate_location(location)?;
    let (body, direction) = (RiseSetBody::Sun, Direction::Set);
    resolve_event(
        ephemeris,
        body,
        direction,
        search_from_ms,
        location,
        limit_days,
    )?
    .ok_or_else(|| {
        PanchangError::new(
            format!(
                "{}.",
                not_found("sunset", search_from_ms, location, limit_days)
            ),
            PanchangErrorCode::NoSunset,
        )
    })
}

fn not_found(event: &str, from_ms: i64, location: &GeoLocation, limit_days: f64) -> String {
    format!(
        "No {event} found within {} days for ({}°, {}°) near {}",
        to_text(limit_days),
        to_text(location.latitude),
        to_text(location.longitude),
        iso_string(from_ms)
    )
}
