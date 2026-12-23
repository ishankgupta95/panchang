//! What the library takes and returns.
//!
//! The fields and their order are those of the TypeScript's results. A `None` is null in JSON, except
//! in the few fields that say they have no key then.

use std::borrow::Cow;

/// Text that is mostly a name from a fixed table and sometimes put together.
pub type Text = Cow<'static, str>;

/// A union of strings: an enum whose members know the text the TypeScript has for them.
macro_rules! string_enum {
    ($(#[$meta:meta])* pub enum $name:ident { $($(#[$note:meta])* $member:ident = $text:literal),* $(,)? }) => {
        $(#[$meta])*
        #[derive(Clone, Copy, Debug, PartialEq, Eq, Hash, PartialOrd, Ord)]
        #[non_exhaustive]
        pub enum $name { $(
            $(#[$note])*
            #[doc = concat!("\n\n`\"", $text, "\"` in results.")]
            $member
        ),* }

        impl $name {
            /// Every member, in the order of the TypeScript's union.
            #[allow(dead_code)] // of the private enums, only the tests need them all
            pub const ALL: &'static [$name] = &[$($name::$member),*];

            /// The text used in results.
            pub const fn as_str(self) -> &'static str {
                match self { $($name::$member => $text),* }
            }
        }

        impl AsRef<str> for $name {
            fn as_ref(&self) -> &str {
                self.as_str()
            }
        }

        impl std::fmt::Display for $name {
            fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
                f.write_str(self.as_str())
            }
        }

        impl $crate::json_writer::JsonKey for $name {
            fn write_key(&self, out: &mut $crate::json_writer::JsonWriter) {
                out.key(self.as_str());
            }
        }

        impl $crate::json_writer::WriteJson for $name {
            fn write_json(&self, out: &mut $crate::json_writer::JsonWriter) {
                out.string(self.as_str());
            }
        }

        #[cfg(feature = "serde")]
        impl serde::Serialize for $name {
            fn serialize<S: serde::Serializer>(&self, to: S) -> Result<S::Ok, S::Error> {
                to.serialize_str(self.as_str())
            }
        }
    };
}

pub(crate) use string_enum;

pub(crate) mod calendar;
pub(crate) mod elements;
pub(crate) mod errors;
pub(crate) mod js_date;
pub(crate) mod jyotish;
pub(crate) mod location;
pub(crate) mod muhurta;
pub(crate) mod options;
pub(crate) mod panchang;
pub(crate) mod reference;
pub(crate) mod timezone;
#[cfg(not(feature = "internals"))]
pub(crate) mod unlocalized;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod unlocalized;

pub use calendar::*;
pub use elements::*;
pub use errors::*;
pub use js_date::*;
pub use jyotish::*;
pub use location::*;
pub use muhurta::*;
pub use options::*;
pub use panchang::*;
pub use reference::*;
pub use timezone::*;
pub use unlocalized::{UnlocalizedDoGhatiSlot, UnlocalizedGowriSlot, UnlocalizedInfo, UtcWindow};

// The table types stand beside their readers, as in the TypeScript.
pub use crate::calendar::eclipses_table_types::*;
pub use crate::calendar::festivals_table_types::*;
pub use crate::calendar::moon_phases_table_types::*;
pub use crate::muhurta::muhurta_table_types::*;

#[cfg(feature = "serde")]
mod serialize;

#[cfg(test)]
mod keyorder_test;
