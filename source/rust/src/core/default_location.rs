use crate::types::{
    GeoLocation, PanchangError, PanchangReference, ReferenceMode, ResolvedLocation,
};
use crate::utils::validation::validate_location;

/// Ujjain, the classical madhya rekha of the Surya Siddhanta.
pub const TRADITIONAL_REFERENCE: GeoLocation = GeoLocation {
    latitude: 23.1765,
    longitude: 75.7885,
    elevation: Some(0.0),
};

/// The Central Station, the 1955 Calendar Reform Committee reference for the Rashtriya Panchang.
pub const MODERN_REFERENCE: GeoLocation = GeoLocation {
    latitude: 23.1833,
    longitude: 82.5,
    elevation: Some(0.0),
};

/// IANA zone for both reference points.
pub const IST_TIMEZONE: &str = "Asia/Kolkata";

/// The civil offset for either reference point. Exact for the Central Station, civil for Ujjain.
pub const IST_OFFSET_MINUTES: i32 = 330;

/// The reference point for a mode: `Traditional` is Ujjain, `Modern` is the Central Station.
pub fn reference_location(mode: ReferenceMode) -> GeoLocation {
    match mode {
        ReferenceMode::Traditional => TRADITIONAL_REFERENCE,
        ReferenceMode::Modern => MODERN_REFERENCE,
    }
}

/// Resolves a possibly-absent location and reports which frame the answer is in. A supplied location
/// comes back unchanged as `Practical`; an absent one falls back to `mode`. A location out of range is an
/// error, and latitude 0 with longitude 0 is the real place it is. The TypeScript's default for `mode` is
/// `Traditional`.
pub fn resolve_location(
    location: Option<&GeoLocation>,
    mode: ReferenceMode,
) -> Result<ResolvedLocation, PanchangError> {
    let Some(&location) = location else {
        return Ok(ResolvedLocation {
            location: reference_location(mode),
            reference: match mode {
                ReferenceMode::Traditional => PanchangReference::Traditional,
                ReferenceMode::Modern => PanchangReference::Modern,
            },
        });
    };
    validate_location(&location)?;
    Ok(ResolvedLocation {
        location,
        reference: PanchangReference::Practical,
    })
}
