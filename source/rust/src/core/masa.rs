use crate::types::{MasaInfo, Text};

/// Saura Masa: 0 = Mesha … 11 = Meena.
pub fn compute_masa(sidereal_sun_lon: f64, name_resolver: impl Fn(i32) -> Text) -> MasaInfo {
    let index = (sidereal_sun_lon / 30.0).floor() as i32;
    MasaInfo {
        index,
        name: name_resolver(index),
    }
}
