//! What `Intl.DateTimeFormat` is to the TypeScript: the UTC offset of a named time zone.

use std::collections::HashMap;
use std::sync::{Arc, Mutex, PoisonError};

use crate::jsnum::{utc_fields, utc_ms};

/// The offsets of one zone, in seconds.
#[derive(Clone, Debug, PartialEq)]
pub struct Zone {
    /// Before the first change.
    pub first: i32,
    /// When the offset changes, in seconds since 1970, and to what.
    pub changes: Vec<(i64, i32)>,
    /// The rule in force after the last change.
    pub rule: Option<YearlyRule>,
}

impl Zone {
    fn fixed(offset: i32) -> Zone {
        Zone {
            first: offset,
            changes: Vec::new(),
            rule: None,
        }
    }

    /// Minutes east of UTC. The seconds some offsets had long ago are cut off, as `Intl`'s text is read.
    pub fn offset_minutes(&self, ms: i64) -> i32 {
        let time = ms.div_euclid(1000);
        let passed = self.changes.partition_point(|&(at, _)| at <= time);
        let seconds = match (&self.rule, passed.checked_sub(1)) {
            (Some(rule), _) if passed == self.changes.len() => rule.offset(time),
            (_, Some(last)) => self.changes[last].1,
            (_, None) => self.first,
        };
        seconds / 60
    }
}

/// The offsets of every year from some point on, from the `TZ` text of POSIX.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct YearlyRule {
    standard: i32,
    /// The other offset, and the days on which it begins and ends.
    summer: Option<(i32, YearlyChange, YearlyChange)>,
}

#[derive(Clone, Copy, Debug, PartialEq)]
struct YearlyChange {
    day: DayRule,
    /// Seconds after midnight on the clock before the change: from -167 hours to 167.
    time: i64,
}

#[derive(Clone, Copy, Debug, PartialEq)]
enum DayRule {
    /// `Mm.w.d`: the `week`th `weekday` of the month, the last one if `week` is 5.
    Weekday { month: i32, week: i64, weekday: i64 },
    /// `Jn`: the nth day of the year, from 1, with 29 February never counted.
    WithoutLeapDay(i32),
    /// `n`: the nth day of the year, from 0.
    DayOfYear(i32),
}

const DAY: i64 = 86_400;

impl YearlyChange {
    /// In seconds since 1970, on a clock at UTC.
    fn in_year(&self, year: i32) -> i64 {
        let start_of = |month: i32, day: i32| utc_ms(year, month, day).div_euclid(1000);
        let day = match self.day {
            DayRule::Weekday {
                month,
                week,
                weekday,
            } => {
                let first = start_of(month - 1, 1);
                let to_first = (weekday - utc_fields(first * 1000).day).rem_euclid(7);
                let day = first + (to_first + 7 * (week - 1)) * DAY;
                // The fifth is the last, which can be the fourth.
                if day >= start_of(month, 1) {
                    day - 7 * DAY
                } else {
                    day
                }
            }
            DayRule::WithoutLeapDay(n) => {
                let is_leap = start_of(1, 29) != start_of(2, 1);
                start_of(0, if is_leap && n >= 60 { n + 1 } else { n })
            }
            DayRule::DayOfYear(n) => start_of(0, n + 1),
        };
        day + self.time
    }
}

impl YearlyRule {
    fn offset(&self, time: i64) -> i32 {
        let Some((summer, begins, ends)) = self.summer else {
            return self.standard;
        };
        let year = utc_fields((time + i64::from(self.standard)) * 1000).full_year as i32;
        let begins = begins.in_year(year) - i64::from(self.standard);
        let ends = ends.in_year(year) - i64::from(summer);
        let is_summer = if begins < ends {
            begins <= time && time < ends
        } else {
            begins <= time || time < ends
        };
        if is_summer {
            summer
        } else {
            self.standard
        }
    }

    /// Such as `EST5EDT,M3.2.0,M11.1.0`, where an offset counts westwards.
    pub fn parse(text: &str) -> Option<YearlyRule> {
        let mut parts = text.split(',');
        let mut names = Scanner(parts.next()?);
        names.name()?;
        let standard = i32::try_from(-names.time()?).ok()?;
        if names.0.is_empty() {
            let summer = None;
            return Some(YearlyRule { standard, summer });
        }
        names.name()?;
        let summer = if names.0.is_empty() {
            standard + 3600
        } else {
            i32::try_from(-names.time()?).ok()?
        };
        let change = |text: &str| {
            let (day, time) = text.split_once('/').unwrap_or((text, "2"));
            let mut time = Scanner(time);
            let change = YearlyChange {
                day: DayRule::parse(day)?,
                time: time.time()?,
            };
            time.0.is_empty().then_some(change)
        };
        let (begins, ends) = (change(parts.next()?)?, change(parts.next()?)?);
        let is_whole = names.0.is_empty() && parts.next().is_none();
        is_whole.then_some(YearlyRule {
            standard,
            summer: Some((summer, begins, ends)),
        })
    }
}

impl DayRule {
    fn parse(text: &str) -> Option<DayRule> {
        let within = |text: &str, low: i32, high: i32| {
            let n = text.parse::<i32>().ok()?;
            (low..=high).contains(&n).then_some(n)
        };
        if let Some(days) = text.strip_prefix('J') {
            return within(days, 1, 365).map(DayRule::WithoutLeapDay);
        }
        let Some(rest) = text.strip_prefix('M') else {
            return within(text, 0, 365).map(DayRule::DayOfYear);
        };
        let mut parts = rest.split('.');
        let rule = DayRule::Weekday {
            month: within(parts.next()?, 1, 12)?,
            week: within(parts.next()?, 1, 5)?.into(),
            weekday: within(parts.next()?, 0, 6)?.into(),
        };
        parts.next().is_none().then_some(rule)
    }
}

/// The rest of a text that is being read from the left.
struct Scanner<'a>(&'a str);

impl<'a> Scanner<'a> {
    fn while_matching(&mut self, matches: fn(&char) -> bool) -> &'a str {
        let end = self.0.find(|c| !matches(&c)).unwrap_or(self.0.len());
        let (taken, rest) = self.0.split_at(end);
        self.0 = rest;
        taken
    }

    /// `EST`, or `<+0530>`.
    fn name(&mut self) -> Option<()> {
        if let Some(rest) = self.0.strip_prefix('<') {
            self.0 = rest.split_once('>')?.1;
            return Some(());
        }
        let name = self.while_matching(char::is_ascii_alphabetic);
        (!name.is_empty()).then_some(())
    }

    /// `[+-]hh[:mm[:ss]]`, in seconds.
    fn time(&mut self) -> Option<i64> {
        let sign = if self.0.starts_with('-') { -1 } else { 1 };
        self.0 = self.0.strip_prefix(['+', '-']).unwrap_or(self.0);
        let mut total = 0;
        for unit in [3600, 60, 1] {
            let n = self
                .while_matching(char::is_ascii_digit)
                .parse::<i64>()
                .ok()?;
            total += n.checked_mul(unit)?;
            match self.0.strip_prefix(':') {
                Some(rest) if unit > 1 => self.0 = rest,
                _ => break,
            }
        }
        Some(sign * total)
    }
}

/// An offset spelled as a zone's name: `+05`, `+0530` or `+05:30`, which is what ECMA-402 allows, and
/// with the minus sign of typography too, as V8 does.
fn offset_name(name: &str) -> Option<Zone> {
    let (sign, rest) = match name.strip_prefix('+') {
        Some(rest) => (1, rest),
        None => (-1, name.strip_prefix(['-', '\u{2212}'])?),
    };
    let digits = match rest.as_bytes() {
        [_, _] | [_, _, _, _] => rest.to_string(),
        [_, _, b':', _, _] => rest.replacen(':', "", 1),
        _ => return None,
    };
    if !digits.bytes().all(|b| b.is_ascii_digit()) {
        return None;
    }
    let hours: i32 = digits[..2].parse().ok()?;
    let minutes: i32 = digits[2..].parse().unwrap_or(0);
    (hours < 24 && minutes < 60).then(|| Zone::fixed(sign * (hours * 60 + minutes) * 60))
}

type Load = dyn Fn(&str) -> Option<Zone> + Send + Sync;

/// The zones a session has looked up. Reading one takes a file, so each is kept: up to 64, and only
/// what was found.
pub struct Zones {
    load: Box<Load>,
    kept: Mutex<HashMap<String, Arc<Zone>>>,
}

const MAX_KEPT: usize = 64;

impl Zones {
    /// Zones from the system's data, or none at all without the `tz` feature.
    pub fn system() -> Zones {
        #[cfg(feature = "tz")]
        return Zones::from(super::tzif::read_system_zone);
        #[cfg(not(feature = "tz"))]
        return Zones::from(|_: &str| None);
    }

    /// Zones from somewhere else.
    pub fn from(load: impl Fn(&str) -> Option<Zone> + Send + Sync + 'static) -> Zones {
        Zones {
            load: Box::new(load),
            kept: Mutex::default(),
        }
    }

    /// `None` for a name that is no zone.
    pub fn get(&self, name: &str) -> Option<Arc<Zone>> {
        // A panic cannot leave the map half changed.
        let kept = || self.kept.lock().unwrap_or_else(PoisonError::into_inner);
        if let Some(zone) = kept().get(name) {
            return Some(Arc::clone(zone));
        }
        let zone = Arc::new(offset_name(name).or_else(|| (self.load)(name))?);
        let mut kept = kept();
        if kept.len() < MAX_KEPT {
            kept.insert(name.to_string(), Arc::clone(&zone));
        }
        Some(zone)
    }
}

impl Default for Zones {
    fn default() -> Zones {
        Zones::system()
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::testing::read_golden;
    use std::sync::atomic::{AtomicUsize, Ordering};

    /// The rule of a zone against the changes the TypeScript saw in 2090.
    #[test]
    fn a_yearly_rule_gives_the_typescripts_changes() {
        let golden = read_golden("utils/timezone-golden.json");
        for (name, text) in [
            ("America/New_York", "EST5EDT,M3.2.0,M11.1.0"),
            (
                "Australia/Lord_Howe",
                "<+1030>-10:30<+11>-11,M10.1.0,M4.1.0",
            ),
        ] {
            let unusual = golden.get("unusual").items().iter();
            let case = unusual
                .filter(|c| c.get("year").num() == 2090.0)
                .find(|c| c.get("zone").str() == name)
                .unwrap();
            let zone = Zone {
                first: 0,
                changes: Vec::new(),
                rule: YearlyRule::parse(text),
            };
            let (first, changes) = case.get("rule").items().split_first().unwrap();
            let mut before = first.num();
            assert_eq!(changes.len(), 2);
            for change in changes {
                let (ms, after) = (change.items()[0].num() as i64, change.items()[1].num());
                assert_eq!(f64::from(zone.offset_minutes(ms - 1)), before, "{name}");
                assert_eq!(f64::from(zone.offset_minutes(ms)), after, "{name}");
                before = after;
            }
        }
    }

    #[test]
    fn every_form_of_a_yearly_rule_is_read() {
        let hours = |text: &str, month: i32, day: i32| {
            let rule = YearlyRule::parse(text).unwrap_or_else(|| panic!("{text}"));
            rule.offset(utc_ms(2024, month - 1, day) / 1000) / 3600
        };
        assert_eq!(hours("UTC0", 1, 1), 0);
        assert_eq!(hours("<-03>3", 7, 1), -3);
        // 29 February is day 59 of `n`, and has no `Jn`: J60 is 1 March.
        assert_eq!(hours("A0B,59/0,300/0", 2, 28), 0);
        assert_eq!(hours("A0B,59/0,300/0", 2, 29), 1);
        assert_eq!(hours("A0B,J60/0,J300/0", 2, 29), 0);
        assert_eq!(hours("A0B,J60/0,J300/0", 3, 1), 1);
        // The last Sunday of March 2024 is the 31st, and that of October the 27th.
        assert_eq!(hours("A0B-3,M3.5.0/0,M10.5.0/3", 3, 30), 0);
        assert_eq!(hours("A0B-3,M3.5.0/0,M10.5.0/3", 3, 31), 3);
        assert_eq!(hours("A0B-3,M3.5.0/0,M10.5.0/3", 10, 28), 0);
        // A time can be before the day or after it.
        assert_eq!(hours("A0B,M3.5.0/-24,M10.5.0", 3, 30), 1);
        assert_eq!(hours("A0B,M3.5.0/24,M10.5.0", 3, 31), 0);
        for bad in [
            "",
            "5",
            "EST",
            "EST5EDT",
            "EST5EDT,M3.2.0",
            "EST5EDT,M13.2.0,M11.1.0",
            "EST5EDT,M3.2.0,M11.1.0,M12.1.0",
            "EST5EDT,M3.2.0/x,M11.1.0",
            "EST5EDT4x,M3.2.0,M11.1.0",
            "<EST5",
        ] {
            assert_eq!(YearlyRule::parse(bad), None, "{bad}");
        }
    }

    #[test]
    fn a_zone_is_loaded_once_and_a_failure_is_not_kept() {
        static LOADS: AtomicUsize = AtomicUsize::new(0);
        let zones = Zones::from(|name| {
            LOADS.fetch_add(1, Ordering::Relaxed);
            (name != "none").then(|| Zone::fixed(3600))
        });
        for name in ["a", "a", "none", "none"] {
            assert_eq!(zones.get(name).is_some(), name == "a");
        }
        assert_eq!(LOADS.load(Ordering::Relaxed), 3);
        for i in 0..200 {
            assert!(zones.get(&i.to_string()).is_some());
        }
        assert_eq!(zones.kept.lock().unwrap().len(), MAX_KEPT);
    }
}
