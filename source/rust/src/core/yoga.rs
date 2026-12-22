use crate::jsnum;
use crate::types::{Text, YogaInfo};
use crate::utils::angle::normalize360;
use crate::utils::constants::YOGA_SPAN;

pub fn compute_yoga_from_longitudes(sidereal_moon: f64, sidereal_sun: f64, name: Text) -> YogaInfo {
    let angle = normalize360(sidereal_sun + sidereal_moon);
    let index = (angle / YOGA_SPAN).floor();
    let elapsed = angle - index * YOGA_SPAN;
    let completion_percentage = (elapsed / YOGA_SPAN) * 100.0;
    YogaInfo {
        index: index as i32,
        name,
        completion_percentage: jsnum::round(completion_percentage * 100.0) / 100.0,
        end_time: None,
    }
}

pub fn get_yoga_index_at_time(
    ms: i64,
    get_cached_moon: &dyn Fn(i64) -> f64,
    get_cached_sun: &dyn Fn(i64) -> f64,
) -> i32 {
    let angle = normalize360(get_cached_sun(ms) + get_cached_moon(ms));
    (angle / YOGA_SPAN).floor() as i32
}

pub fn get_yoga_index(sidereal_moon: f64, sidereal_sun: f64) -> i32 {
    (normalize360(sidereal_sun + sidereal_moon) / YOGA_SPAN).floor() as i32
}
