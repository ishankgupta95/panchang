use super::GeoLocation;
use crate::json_writer::json_object;

string_enum! {
    /// Which of the three reference frames a result was computed in.
    pub enum PanchangReference {
        Traditional = "traditional",
        Modern = "modern",
        Practical = "practical",
    }
}

string_enum! {
    /// The reference points a caller can ask for when it has no location of its own.
    pub enum ReferenceMode {
        Traditional = "traditional",
        Modern = "modern",
    }
}

/// A location, and which of the three frames it came from.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct ResolvedLocation {
    pub location: GeoLocation,
    pub reference: PanchangReference,
}

json_object!(ResolvedLocation {
    "location": location,
    "reference": reference,
});
