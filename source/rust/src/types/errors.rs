use std::fmt;

string_enum! {
    /// Error codes the library gives. The text of an error is not part of the semver contract.
    pub enum PanchangErrorCode {
        InvalidLatitude = "INVALID_LATITUDE",
        InvalidLongitude = "INVALID_LONGITUDE",
        InvalidElevation = "INVALID_ELEVATION",
        InvalidDate = "INVALID_DATE",
        InvalidTimezone = "INVALID_TIMEZONE",
        InvalidAyanamsa = "INVALID_AYANAMSA",
        /// Also where the TypeScript throws a `RangeError`, which has no code there.
        InvalidInput = "INVALID_INPUT",
        TimezoneResolutionFailed = "TIMEZONE_RESOLUTION_FAILED",
        NoSunrise = "NO_SUNRISE",
        NoSunset = "NO_SUNSET",
        SearchDiverged = "SEARCH_DIVERGED",
        Circumpolar = "CIRCUMPOLAR",
        PlacidusDiverged = "PLACIDUS_DIVERGED",
        SahamDependencyError = "SAHAM_DEPENDENCY_ERROR",
        /// The caller stopped a long calculation. The TypeScript has no such code: a call there cannot
        /// be stopped.
        Cancelled = "CANCELLED",
    }
}

/// Input that fails validation, or a numerical search that cannot converge.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct PanchangError {
    message: String,
    code: PanchangErrorCode,
}

impl PanchangError {
    pub fn new(message: impl Into<String>, code: PanchangErrorCode) -> PanchangError {
        PanchangError {
            message: message.into(),
            code,
        }
    }

    /// What to tell errors apart by.
    pub fn code(&self) -> PanchangErrorCode {
        self.code
    }
}

impl fmt::Display for PanchangError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.write_str(&self.message)
    }
}

impl std::error::Error for PanchangError {}
