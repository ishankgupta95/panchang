use std::fmt;

string_enum! {
    /// Error codes the library gives. The text of an error is not part of the semver contract.
    pub enum PanchangErrorCode {
        /// Not a number from -90 to 90.
        InvalidLatitude = "INVALID_LATITUDE",
        /// Not a number from -180 to 180.
        InvalidLongitude = "INVALID_LONGITUDE",
        /// Not a height an observer can have.
        InvalidElevation = "INVALID_ELEVATION",
        /// Outside the years 1900 to 2100, or no instant at all.
        InvalidDate = "INVALID_DATE",
        /// Not a time zone, or an offset further out than there are.
        InvalidTimezone = "INVALID_TIMEZONE",
        /// Not an ayanamsa.
        InvalidAyanamsa = "INVALID_AYANAMSA",
        /// Also where the TypeScript throws a `RangeError`, which has no code there.
        InvalidInput = "INVALID_INPUT",
        /// The offset of a time zone could not be found.
        TimezoneResolutionFailed = "TIMEZONE_RESOLUTION_FAILED",
        /// The Sun does not rise there on that day, and the question needs it.
        NoSunrise = "NO_SUNRISE",
        /// The Sun does not set there on that day, and the question needs it.
        NoSunset = "NO_SUNSET",
        /// A search did not come to an end.
        SearchDiverged = "SEARCH_DIVERGED",
        /// Placidus houses do not exist this near a pole.
        Circumpolar = "CIRCUMPOLAR",
        /// The search for a Placidus cusp did not come to an end.
        PlacidusDiverged = "PLACIDUS_DIVERGED",
        /// A Saham needs another that is not there.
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
    /// With a message for a person and a code for a program.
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
