//! A Hindu calendar (panchang) and Jyotish engine with its own ephemeris. It is the Rust port of the npm
//! package `panchang-ts`, whose results it reproduces exactly.
//!
//! [`Session`] has everything that looks at the sky or at a time zone, the functions here need none, and
//! [`tables`] reads table files. What they take and return is in [`types`].
//!
//! ```
//! use panchang::types::{GeoLocation, JsDate, PanchangOptions};
//!
//! let session = panchang::Session::new();
//! let pune = GeoLocation::new(18.52, 73.86);
//! let day = session.daily_panchang(JsDate::utc(2025, 6, 4), &pune, &PanchangOptions::new(330))?;
//! let day = day.expect("the Sun rises there every day");
//! assert_eq!(day.angas.tithis[0].name, "Shukla Navami");
//! assert_eq!(day.sun.rise_local, "2025-07-04T06:02:39.922+05:30");
//! # Ok::<(), panchang::types::PanchangError>(())
//! ```
//!
//! What cannot be answered is an error with a [`code`](types::PanchangError::code); `None` is an answer, such
//! as a day without a sunrise near a pole. The library never reads the clock on its own.
#![cfg_attr(
    feature = "internals",
    allow(clippy::exhaustive_enums, clippy::exhaustive_structs)
)]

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

mod functions;
mod session;
pub mod tables;
pub mod types;

#[cfg(not(feature = "internals"))]
mod utils;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod utils;

pub use functions::*;
pub use json_writer::{to_json, to_json_pretty, WriteJson};
pub use session::Session;

#[cfg(any(test, feature = "internals"))]
#[doc(hidden)]
pub mod testing;

/// The code in the README is compiled and run.
#[cfg(doctest)]
#[doc = include_str!("../README.md")]
pub struct Readme;
