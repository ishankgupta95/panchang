use std::sync::Arc;

use super::ephemeris::Ephemeris;
use super::rise_set::{day_events, Direction, RiseSetBody, RiseSetKey};
use crate::jsnum;
use crate::types::{GeoLocation, PanchangError, PanchangErrorCode};
use crate::utils::validation::{validate_date, Years};

const DAY_MS: i64 = 86_400_000;

/// Past 2^52 ms from 1970 a double cannot split a millisecond, so the root refinement could never reach
/// its tolerance.
const MAX_SOLVABLE_MS: i64 = 1 << 52;

/// Kept per UTC day, always searched from that day's 00:00 UTC. The caller's search start is
/// deliberately *not* in the key: a solver refines to its own tolerance, so keying on it would give one
/// event several timestamps depending on who asked.
pub fn canonical_day_events(
    ephemeris: &Ephemeris,
    body: RiseSetBody,
    direction: Direction,
    location: &GeoLocation,
    day_index: i64,
) -> Arc<[f64]> {
    let key = (RiseSetKey::new(body, location, day_index), direction);
    ephemeris.events.get(key, || {
        day_events(ephemeris, body, direction, location, day_index)
    })
}

/// The first event from `search_from_ms` on, if it comes within `limit_days`, which can have a fraction.
/// `INVALID_DATE` past the range of JavaScript's `Date`, or before scanning a day that reaches 2^52 ms
/// from 1970.
pub fn resolve_event(
    ephemeris: &Ephemeris,
    body: RiseSetBody,
    direction: Direction,
    search_from_ms: i64,
    location: &GeoLocation,
    limit_days: f64,
) -> Result<Option<i64>, PanchangError> {
    validate_date(search_from_ms, Years::Any)?;
    let from_ms = search_from_ms as f64;
    let limit_ms = from_ms + limit_days * DAY_MS as f64;
    let mut day = search_from_ms.div_euclid(DAY_MS);

    let mut i = 0.0;
    while i <= limit_days + 1.0 {
        if day * DAY_MS < -MAX_SOLVABLE_MS || (day + 1) * DAY_MS > MAX_SOLVABLE_MS {
            return Err(PanchangError::new(
                format!(
                    "Date must be within 2^52 ms of 1970 for the rise and set solver, got {}",
                    jsnum::iso_string(search_from_ms)
                ),
                PanchangErrorCode::InvalidDate,
            ));
        }
        for &event in &*canonical_day_events(ephemeris, body, direction, location, day) {
            if event >= from_ms {
                return Ok((event <= limit_ms).then_some(event as i64));
            }
        }
        day += 1;
        i += 1.0;
    }
    Ok(None)
}
