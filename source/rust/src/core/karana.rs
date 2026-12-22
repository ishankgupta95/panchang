use crate::jsnum;
use crate::types::{KaranaInfo, KaranaType, Text};
use crate::utils::angle::normalize360;
use crate::utils::constants::KARANA_SPAN;

/// Index 0 = Kimstughna (fixed), 1-56 = the 7-Karana movable cycle (Bava→Vishti, repeating 8 times),
/// 57-59 = Shakuni, Chatushpada, Naga (fixed).
pub fn compute_karana_from_longitudes(
    sidereal_moon: f64,
    sidereal_sun: f64,
    name: Text,
) -> KaranaInfo {
    let angle = normalize360(sidereal_moon - sidereal_sun);
    let index = (angle / KARANA_SPAN).floor();
    let elapsed = angle - index * KARANA_SPAN;
    let completion_percentage = (elapsed / KARANA_SPAN) * 100.0;
    let index = index as i32;
    KaranaInfo {
        index,
        name,
        r#type: get_karana_type(index),
        completion_percentage: jsnum::round(completion_percentage * 100.0) / 100.0,
        end_time: None,
    }
}

pub fn get_karana_type(index: i32) -> KaranaType {
    if index == 0 || index >= 57 {
        KaranaType::Fixed
    } else {
        KaranaType::Movable
    }
}

pub fn get_karana_index_at_time(
    ms: i64,
    get_cached_moon: &dyn Fn(i64) -> f64,
    get_cached_sun: &dyn Fn(i64) -> f64,
) -> i32 {
    let angle = normalize360(get_cached_moon(ms) - get_cached_sun(ms));
    (angle / KARANA_SPAN).floor() as i32
}

pub fn get_karana_index(sidereal_moon: f64, sidereal_sun: f64) -> i32 {
    (normalize360(sidereal_moon - sidereal_sun) / KARANA_SPAN).floor() as i32
}
