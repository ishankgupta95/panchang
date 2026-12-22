use crate::i18n::types::VaraName;
use crate::types::{JsDate, VaraInfo};
use crate::utils::constants::ENGLISH_DAY_NAMES;

/// The Hindu day starts at SUNRISE: an instant before it belongs to the previous day's Vara.
pub fn compute_vara(ms: i64, sunrise_ms: i64, vara_names: &[VaraName; 7]) -> VaraInfo {
    let day = if ms < sunrise_ms { ms - 86_400_000 } else { ms };
    let index = JsDate::from_ms(day).utc_day();
    let name = &vara_names[index as usize];
    VaraInfo {
        index,
        name: name.name.into(),
        short_name: name.short.into(),
        english_name: ENGLISH_DAY_NAMES[index as usize].into(),
    }
}
