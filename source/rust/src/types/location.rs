use crate::json_writer::json_object;

/// Latitude and longitude in decimal degrees; elevation in metres above sea level (default 0).
#[derive(Clone, Copy, Debug, PartialEq)]
#[allow(clippy::exhaustive_structs)] // the caller builds it
pub struct GeoLocation {
    /// Geographic latitude in decimal degrees, north positive, -90 to 90.
    pub latitude: f64,
    /// Decimal degrees east of Greenwich, -180 to 180, west negative.
    pub longitude: f64,
    /// No key in JSON when it is `None`.
    pub elevation: Option<f64>,
}

impl GeoLocation {
    /// At sea level.
    pub const fn new(latitude: f64, longitude: f64) -> GeoLocation {
        GeoLocation {
            latitude,
            longitude,
            elevation: None,
        }
    }
}

json_object!(GeoLocation {
    "latitude": latitude,
    "longitude": longitude,
    "elevation"? elevation,
});
