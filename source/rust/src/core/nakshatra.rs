use crate::jsnum;
use crate::types::{NakshatraInfo, Text};
use crate::utils::constants::{nakshatra_of, NAKSHATRA_PADA_SPAN, NAKSHATRA_SPAN};

pub fn compute_nakshatra_from_longitude(sidereal_moon: f64, name: Text) -> NakshatraInfo {
    let index = nakshatra_of(sidereal_moon);
    let degrees_in_nakshatra = (sidereal_moon - f64::from(index) * NAKSHATRA_SPAN).max(0.0);
    let pada = ((degrees_in_nakshatra / NAKSHATRA_PADA_SPAN).floor() as i32 + 1).min(4);
    let completion_percentage = (degrees_in_nakshatra / NAKSHATRA_SPAN) * 100.0;
    NakshatraInfo {
        index,
        name,
        pada,
        degrees_in_nakshatra: jsnum::round(degrees_in_nakshatra * 10000.0) / 10000.0,
        completion_percentage: jsnum::round(completion_percentage * 100.0) / 100.0,
        end_time: None,
    }
}

pub fn get_nakshatra_index_at_time(ms: i64, get_cached_moon: &dyn Fn(i64) -> f64) -> i32 {
    nakshatra_of(get_cached_moon(ms))
}
