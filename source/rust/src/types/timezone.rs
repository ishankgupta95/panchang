/// The time zone an option takes: minutes east of UTC, or an IANA name. In TypeScript this is
/// `number | string`.
#[derive(Clone, Debug, PartialEq, Eq, Hash)]
#[non_exhaustive]
pub enum Timezone {
    /// Such as 330 for India. Checked where it is used: it must lie from -720 to 840.
    Offset(i32),
    /// Such as `America/New_York`, in any letter case, or an offset such as `+05:30`. It is looked up
    /// where it is used, so it follows daylight saving, and one that cannot be found gives
    /// `TIMEZONE_RESOLUTION_FAILED`.
    Name(String),
}

impl From<i32> for Timezone {
    fn from(minutes: i32) -> Timezone {
        Timezone::Offset(minutes)
    }
}

impl From<&str> for Timezone {
    fn from(name: &str) -> Timezone {
        Timezone::Name(name.to_string())
    }
}

impl From<String> for Timezone {
    fn from(name: String) -> Timezone {
        Timezone::Name(name)
    }
}
