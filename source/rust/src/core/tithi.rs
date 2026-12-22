use crate::jsnum;
use crate::types::{Text, TithiInfo};
use crate::utils::angle::normalize360;
use crate::utils::constants::TITHI_SPAN;

/// Index 0-14 = Shukla Paksha, 15-29 = Krishna Paksha.
pub fn compute_tithi_from_longitudes(
    sidereal_moon: f64,
    sidereal_sun: f64,
    name: Text,
    paksha: Text,
) -> TithiInfo {
    let angle = normalize360(sidereal_moon - sidereal_sun);
    let index = (angle / TITHI_SPAN).floor();
    let elapsed = angle - index * TITHI_SPAN;
    let completion_percentage = (elapsed / TITHI_SPAN) * 100.0;
    let index = index as i32;
    let number = if index < 15 { index + 1 } else { index - 14 };
    TithiInfo {
        index,
        name,
        paksha,
        number,
        completion_percentage: jsnum::round(completion_percentage * 100.0) / 100.0,
        end_time: None,
    }
}

pub fn get_tithi_index_at_time(
    ms: i64,
    get_cached_moon: &dyn Fn(i64) -> f64,
    get_cached_sun: &dyn Fn(i64) -> f64,
) -> i32 {
    let angle = normalize360(get_cached_moon(ms) - get_cached_sun(ms));
    (angle / TITHI_SPAN).floor() as i32
}

pub fn get_tithi_index_from_lons(sidereal_moon: f64, sidereal_sun: f64) -> i32 {
    (normalize360(sidereal_moon - sidereal_sun) / TITHI_SPAN).floor() as i32
}
