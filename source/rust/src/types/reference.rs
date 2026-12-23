use super::GeoLocation;
use crate::json_writer::json_object;

string_enum! {
    /// Which of the three reference frames a result was computed in.
    pub enum PanchangReference {
        /// Ujjain, 23.1765 N 75.7885 E.
        Traditional = "traditional",
        /// The Central Station, 23.1833 N 82.5 E, on the meridian that defines IST.
        Modern = "modern",
        /// A location the caller supplied; only in a result.
        Practical = "practical",
    }
}

string_enum! {
    /// The reference points a caller can ask for when it has no location of its own.
    pub enum ReferenceMode {
        /// Ujjain, 23.1765 N 75.7885 E.
        Traditional = "traditional",
        /// The Central Station, 23.1833 N 82.5 E, on the meridian that defines IST.
        Modern = "modern",
    }
}

/// A location, and which of the three frames it came from.
#[derive(Clone, Copy, Debug, PartialEq)]
#[non_exhaustive]
pub struct ResolvedLocation {
    /// The coordinates to go by.
    pub location: GeoLocation,
    /// Which reference point they are.
    pub reference: PanchangReference,
}

json_object!(ResolvedLocation {
    "location": location,
    "reference": reference,
});
