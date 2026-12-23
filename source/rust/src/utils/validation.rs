use std::fmt::Display;

use super::constants::{TOTAL_NAKSHATRAS, TOTAL_TITHIS};
use super::timezone::{SUPPORTED_END_MS, SUPPORTED_START_MS};
use crate::jsnum::{self, to_text};
use crate::types::{GeoLocation, PanchangError, PanchangErrorCode};

pub fn validate_location(location: &GeoLocation) -> Result<(), PanchangError> {
    let GeoLocation {
        latitude,
        longitude,
        elevation,
    } = *location;
    // NaN is in no range.
    if !(-90.0..=90.0).contains(&latitude) {
        return Err(PanchangError::new(
            format!(
                "Latitude must be a finite number between -90 and 90, got {}",
                to_text(latitude)
            ),
            PanchangErrorCode::InvalidLatitude,
        ));
    }
    if !(-180.0..=180.0).contains(&longitude) {
        return Err(PanchangError::new(
            format!(
                "Longitude must be a finite number between -180 and 180, got {}",
                to_text(longitude)
            ),
            PanchangErrorCode::InvalidLongitude,
        ));
    }
    match elevation {
        Some(metres) if !metres.is_finite() || metres < -500.0 => Err(PanchangError::new(
            format!("Elevation must be >= -500 meters, got {}", to_text(metres)),
            PanchangErrorCode::InvalidElevation,
        )),
        _ => Ok(()),
    }
}

/// Which years [`validate_date`] lets through.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Years {
    /// 1900 to 2100 in UTC.
    Supported,
    /// For the helpers that only do date arithmetic, so no year they accepted before is refused.
    Any,
}

/// `INVALID_DATE` for an instant JavaScript's `Date` cannot hold, and for a UTC year outside 1900 to
/// 2100 unless `years` is `Any`.
pub fn validate_date(ms: i64, years: Years) -> Result<(), PanchangError> {
    if jsnum::time_clip(ms as f64).is_none() {
        return Err(PanchangError::new(
            "Invalid Date: Invalid Date",
            PanchangErrorCode::InvalidDate,
        ));
    }
    if years == Years::Any || (SUPPORTED_START_MS..=SUPPORTED_END_MS).contains(&ms) {
        return Ok(());
    }
    Err(PanchangError::new(
        format!(
            "Date must be between 1900 and 2100 for astronomical accuracy, got year {}",
            jsnum::utc_fields(ms).full_year
        ),
        PanchangErrorCode::InvalidDate,
    ))
}

/// A calendar year from 1900 to 2100 is supported whole, even where its local boundaries fall up to 14
/// hours outside that span in UTC; any other window fails on whichever boundary lies outside it.
pub fn validate_local_year_window(
    year: i32,
    start_ms: i64,
    end_ms: i64,
) -> Result<(), PanchangError> {
    const SLACK: i64 = 14 * 3_600_000;
    let near = |ms: i64| (SUPPORTED_START_MS - SLACK..=SUPPORTED_END_MS + SLACK).contains(&ms);
    if (1900..=2100).contains(&year) && near(start_ms) && near(end_ms) {
        return Ok(());
    }
    validate_date(start_ms, Years::Supported)?;
    validate_date(end_ms, Years::Supported)
}

/// `INVALID_INPUT` where the TypeScript throws a `RangeError`.
fn assert_cyclic_index(value: i32, modulus: i32, name: impl Display) -> Result<(), PanchangError> {
    if (0..modulus).contains(&value) {
        return Ok(());
    }
    Err(PanchangError::new(
        format!(
            "{name} must be integer in [0, {}], got {value}",
            modulus - 1
        ),
        PanchangErrorCode::InvalidInput,
    ))
}

/// `name` is what the error calls the value; elsewhere it is "nakshatra index".
pub fn assert_nakshatra_index(value: i32, name: impl Display) -> Result<(), PanchangError> {
    assert_cyclic_index(value, TOTAL_NAKSHATRAS, name)
}

pub fn assert_vara_index(value: i32, name: &str) -> Result<(), PanchangError> {
    assert_cyclic_index(value, 7, name)
}

pub fn assert_tithi_index(value: i32, name: &str) -> Result<(), PanchangError> {
    assert_cyclic_index(value, TOTAL_TITHIS, name)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::json::Json;
    use crate::testing::{bits, read_golden};

    fn check(got: Result<(), PanchangError>, want: &Json, case: &Json) {
        let got = got.err().map(|e| (e.code().as_str(), e.to_string()));
        let want = (*want != Json::Null).then(|| {
            let code = match want.items()[0].str() {
                "RangeError" => "INVALID_INPUT",
                code => code,
            };
            (code, want.items()[1].str().to_string())
        });
        assert_eq!(got, want, "{case:?}");
    }

    #[test]
    fn bad_input_is_refused_as_in_the_typescript() {
        let golden = read_golden("utils/edges-golden.json");
        for case in golden.get("locations").items() {
            let [latitude, longitude, elevation] = case.get("place").items() else {
                panic!("{case:?}");
            };
            let place = GeoLocation {
                latitude: bits(latitude.str()),
                longitude: bits(longitude.str()),
                elevation: (*elevation != Json::Null).then(|| bits(elevation.str())),
            };
            check(validate_location(&place), case.get("refused"), case);
        }
        for case in golden.get("dates").items() {
            let ms = case.get("ms").num() as i64;
            let supported = validate_date(ms, Years::Supported);
            check(supported, case.get("supported"), case);
            check(validate_date(ms, Years::Any), case.get("any"), case);
        }
        for case in golden.get("yearWindows").items() {
            let part = |name: &str| case.get(name).num() as i64;
            let (start, end) = (part("start"), part("end"));
            let got = validate_local_year_window(part("year") as i32, start, end);
            check(got, case.get("refused"), case);
        }
        for case in golden.get("indices").items() {
            let value = case.get("value").num() as i32;
            let nakshatra = assert_nakshatra_index(value, "nakshatra index");
            check(nakshatra, case.get("nakshatra"), case);
            check(
                assert_vara_index(value, "vara index"),
                case.get("vara"),
                case,
            );
            check(
                assert_tithi_index(value, "the tithi"),
                case.get("tithi"),
                case,
            );
        }
    }
}
