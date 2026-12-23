use std::fmt;
use std::time::{Duration, SystemTime, UNIX_EPOCH};

use crate::jsnum;
use crate::json_writer::{JsonWriter, WriteJson};

/// An instant as JavaScript's `Date` holds it: whole milliseconds since 1970 in UTC. As text and in
/// JSON it is `toISOString()`, such as `2025-01-14T01:39:44.172Z`.
///
/// The accessors are the `getUTC` ones of a `Date`, index bases included.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash, PartialOrd, Ord)]
pub struct JsDate(i64);

impl JsDate {
    /// From milliseconds since 1970 in UTC, `new Date(ms)`.
    pub const fn from_ms(ms: i64) -> JsDate {
        JsDate(ms)
    }

    /// The present instant, `new Date()`. Nothing else in the library reads the clock.
    ///
    /// # Panics
    ///
    /// Where the standard library has no clock, as on `wasm32-unknown-unknown`. Get the time from the host there
    /// and use [`JsDate::from_ms`].
    pub fn now() -> JsDate {
        SystemTime::now().into()
    }

    /// `Date.UTC(year, month, day)`: `month` is 0-based, a year from 0 to 99 means 1900 to 1999, and a
    /// month or a day out of range runs over into its neighbours.
    pub fn utc(year: i32, month: i32, day: i32) -> JsDate {
        let year = if (0..=99).contains(&year) {
            year + 1900
        } else {
            year
        };
        JsDate(jsnum::utc_ms(year, month, day))
    }

    /// The same date with a time of day in UTC. Numbers out of range run over here too, so a local time is
    /// its minutes less the offset: 10:00 in India is `utc_time(1990, 4, 15, 10, -330, 0)`.
    pub fn utc_time(
        year: i32,
        month: i32,
        day: i32,
        hours: i32,
        minutes: i32,
        seconds: i32,
    ) -> JsDate {
        let seconds = (i64::from(hours) * 60 + i64::from(minutes)) * 60 + i64::from(seconds);
        JsDate(JsDate::utc(year, month, day).0 + seconds * 1000)
    }

    /// Milliseconds since 1970, `getTime()`.
    pub const fn ms(self) -> i64 {
        self.0
    }

    /// The year in UTC.
    pub fn utc_full_year(self) -> i32 {
        jsnum::utc_fields(self.0).full_year as i32
    }

    /// 0 = January.
    pub fn utc_month(self) -> i32 {
        jsnum::utc_fields(self.0).month as i32
    }

    /// Day of the month, from 1.
    pub fn utc_date(self) -> i32 {
        jsnum::utc_fields(self.0).date as i32
    }

    /// The hour in UTC, 0 to 23.
    pub fn utc_hours(self) -> i32 {
        jsnum::utc_fields(self.0).hours as i32
    }

    /// The minute, 0 to 59.
    pub fn utc_minutes(self) -> i32 {
        jsnum::utc_fields(self.0).minutes as i32
    }

    /// Weekday, 0 = Sunday.
    pub fn utc_day(self) -> i32 {
        jsnum::utc_fields(self.0).day as i32
    }

    /// `None` where the platform's clock cannot hold the instant.
    pub fn to_system_time(self) -> Option<SystemTime> {
        let distance = Duration::from_millis(self.0.unsigned_abs());
        if self.0 < 0 {
            UNIX_EPOCH.checked_sub(distance)
        } else {
            UNIX_EPOCH.checked_add(distance)
        }
    }
}

/// A part of a millisecond is dropped, towards the past.
impl From<SystemTime> for JsDate {
    fn from(time: SystemTime) -> JsDate {
        let ms = match time.duration_since(UNIX_EPOCH) {
            Ok(after) => i64::try_from(after.as_millis()).unwrap_or(i64::MAX),
            Err(e) => i64::try_from(e.duration().as_nanos().div_ceil(1_000_000))
                .map_or(i64::MIN, |before| -before),
        };
        JsDate(ms)
    }
}

impl fmt::Display for JsDate {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.write_str(&jsnum::iso_string(self.0))
    }
}

impl WriteJson for JsDate {
    fn write_json(&self, out: &mut JsonWriter) {
        out.string(&jsnum::iso_string(self.0));
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::testing::read_golden;

    #[test]
    fn a_time_of_day_runs_over_as_in_javascript() {
        let date = JsDate::utc_time(1990, 4, 15, 4, 30, 5);
        assert_eq!(date.to_string(), "1990-05-15T04:30:05.000Z");
        assert_eq!(JsDate::utc_time(1990, 4, 15, 10, -330, 5), date);
        assert_eq!(JsDate::utc_time(1990, 4, 14, 28, 29, 65), date);
        assert_eq!(
            JsDate::utc_time(90, 4, 15, 0, 0, 0),
            JsDate::utc(1990, 4, 15)
        );
    }

    #[test]
    fn every_instant_is_as_in_javascript() {
        let golden = read_golden("types/jsdate-golden.json");
        let instants = golden.get("instants").items();
        assert_eq!(instants.len(), 427);
        for want in instants {
            let ms = want.get("ms").num() as i64;
            let date = JsDate::from_ms(ms);
            assert_eq!(date.ms(), ms);
            assert_eq!(date.to_string(), want.get("iso").str());
            let mut out = JsonWriter::compact();
            date.write_json(&mut out);
            assert_eq!(out.finish(), want.get("json").str());
            let year = want.get("utcFullYear").num();
            assert_eq!(f64::from(date.utc_full_year()), year, "year of {ms}");
            assert_eq!(f64::from(date.utc_day()), want.get("utcDay").num(), "{ms}");
            // The golden's text holds the other fields.
            let text = date.to_string();
            let tail = &text[text.len() - 20..];
            let field = |from: usize| tail[from..from + 2].parse::<i32>().unwrap();
            assert_eq!(date.utc_month() + 1, field(1), "{ms}");
            assert_eq!(date.utc_date(), field(4), "{ms}");
            assert_eq!(date.utc_hours(), field(7), "{ms}");
            assert_eq!(date.utc_minutes(), field(10), "{ms}");
            assert_eq!(date.to_system_time().map(JsDate::from), Some(date));
            // And back from the fields to the day.
            let day = jsnum::utc_ms(date.utc_full_year(), date.utc_month(), date.utc_date());
            assert_eq!(day, ms - ms.rem_euclid(86_400_000), "{ms}");
        }
    }

    #[test]
    fn now_is_the_clock() {
        let before = JsDate::from(SystemTime::now());
        let now = JsDate::now();
        assert!(before <= now && now <= JsDate::from(SystemTime::now()));
    }

    #[test]
    fn date_utc_is_as_in_javascript() {
        let golden = read_golden("types/jsdate-golden.json");
        let cases = golden.get("dateUtc").items();
        assert_eq!(cases.len(), 14);
        for case in cases {
            let part = |name: &str| case.get(name).num() as i32;
            let got = JsDate::utc(part("year"), part("month"), part("day"));
            assert_eq!(got.ms() as f64, case.get("ms").num(), "{case:?}");
        }
    }

    #[test]
    fn a_part_of_a_millisecond_is_dropped_towards_the_past() {
        let half = Duration::from_micros(1500);
        assert_eq!(JsDate::from(UNIX_EPOCH + half).ms(), 1);
        assert_eq!(JsDate::from(UNIX_EPOCH - half).ms(), -2);
    }
}
