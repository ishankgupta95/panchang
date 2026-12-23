//! A Hindu calendar (panchang) and Jyotish engine with its own ephemeris.
//!
//! This is the Rust port of the TypeScript package `panchang-ts`, whose results it reproduces
//! exactly. It is not complete: a [`Session`] gives the daily and the instant panchang, and the rest of
//! the API is still to come.

// Nothing public calls the private modules until the API exists.
#![cfg_attr(not(feature = "internals"), allow(dead_code))]

#[cfg(not(feature = "internals"))]
mod astronomy;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod astronomy;

#[cfg(not(feature = "internals"))]
mod calendar;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod calendar;

#[cfg(not(feature = "internals"))]
mod core;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod core;

#[cfg(not(feature = "internals"))]
mod i18n;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod i18n;

#[cfg(not(feature = "internals"))]
mod json;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod json;
#[cfg(not(feature = "internals"))]
mod json_reader;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod json_reader;
#[cfg(not(feature = "internals"))]
mod json_writer;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod json_writer;

#[cfg(not(feature = "internals"))]
mod jsnum;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod jsnum;

#[cfg(not(feature = "internals"))]
mod jyotish;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod jyotish;

#[cfg(not(feature = "internals"))]
mod muhurta;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod muhurta;

mod session;
pub mod types;

#[cfg(not(feature = "internals"))]
mod utils;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod utils;

pub use session::Session;

#[cfg(any(test, feature = "internals"))]
#[doc(hidden)]
pub mod testing;
