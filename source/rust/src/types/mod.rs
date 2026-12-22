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
        pub enum $name { $($(#[$note])* $member),* }

        impl $name {
            /// Every member, in the order of the TypeScript's union.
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
    };
}

pub(crate) use string_enum;

pub(crate) mod elements;
pub(crate) mod errors;
pub(crate) mod js_date;
pub(crate) mod jyotish;
pub(crate) mod location;
pub(crate) mod options;
pub(crate) mod panchang;
pub(crate) mod reference;
pub(crate) mod timezone;
#[cfg(not(feature = "internals"))]
pub(crate) mod unlocalized;
#[cfg(feature = "internals")]
#[doc(hidden)]
pub mod unlocalized;

pub use elements::*;
pub use errors::*;
pub use js_date::*;
pub use jyotish::*;
pub use location::*;
pub use options::*;
pub use panchang::*;
pub use reference::*;
pub use timezone::*;

#[cfg(test)]
mod keyorder_test;
