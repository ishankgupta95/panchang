use super::ephemeris::Ephemeris;
use super::rise_set::{Direction, RiseSetBody};
use super::rise_set_cache::resolve_event;
use crate::types::{GeoLocation, PanchangError};
use crate::utils::validation::validate_location;

/// Next moonrise on or after the given UTC instant, or `None`, since some days have none. The TypeScript
/// looks 2 days ahead when `limit_days` is not given. A search that would reach 2^52 ms from 1970 gives
/// `INVALID_DATE`.
pub fn get_moonrise(
    ephemeris: &Ephemeris,
    search_from_ms: i64,
    location: &GeoLocation,
    limit_days: f64,
) -> Result<Option<i64>, PanchangError> {
    validate_location(location)?;
    let (body, direction) = (RiseSetBody::Moon, Direction::Rise);
    resolve_event(
        ephemeris,
        body,
        direction,
        search_from_ms,
        location,
        limit_days,
    )
}

/// Next moonset on or after the given UTC instant, or `None` if none comes within `limit_days`. The
/// TypeScript looks 2 days ahead when that is not given. A search that would reach 2^52 ms from 1970
/// gives `INVALID_DATE`.
pub fn get_moonset(
    ephemeris: &Ephemeris,
    search_from_ms: i64,
    location: &GeoLocation,
    limit_days: f64,
) -> Result<Option<i64>, PanchangError> {
    validate_location(location)?;
    let (body, direction) = (RiseSetBody::Moon, Direction::Set);
    resolve_event(
        ephemeris,
        body,
        direction,
        search_from_ms,
        location,
        limit_days,
    )
}
