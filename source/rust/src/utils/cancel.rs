//! How a long calculation is told to stop. TypeScript has nothing for this: a caller there cannot
//! interrupt a call that is running.

use crate::types::{PanchangError, PanchangErrorCode};

/// Whether the caller has had enough. Asked before each civil day or each eclipse of a long listing, so
/// it must be quick.
pub type ShouldStop<'a> = &'a (dyn Fn() -> bool + 'a);

/// For a caller that always wants the whole answer.
#[allow(dead_code)] // only the tests use it
pub const NEVER: ShouldStop<'static> = &|| false;

/// `CANCELLED` once the caller says to stop.
pub fn check_stop(should_stop: ShouldStop<'_>) -> Result<(), PanchangError> {
    if should_stop() {
        return Err(PanchangError::new(
            "The calculation was stopped by its caller",
            PanchangErrorCode::Cancelled,
        ));
    }
    Ok(())
}
