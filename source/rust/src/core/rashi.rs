use crate::types::{NakshatraIndexInfo, RashiInfo, Text};
use crate::utils::constants::nakshatra_of;

pub fn compute_chandra_rashi(sidereal_moon: f64, name_fn: impl Fn(i32) -> Text) -> RashiInfo {
    let index = (sidereal_moon / 30.0).floor() as i32;
    RashiInfo {
        index,
        name: name_fn(index),
    }
}

pub fn compute_surya_nakshatra(
    sidereal_sun: f64,
    name_fn: impl Fn(i32) -> Text,
) -> NakshatraIndexInfo {
    let index = nakshatra_of(sidereal_sun);
    NakshatraIndexInfo {
        index,
        name: name_fn(index),
    }
}
