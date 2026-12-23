use super::validation::{validate_date, Years};
use super::zones::Zones;
use crate::jsnum::{is_date, utc_fields, utc_ms};
use crate::types::{JsDate, PanchangError, PanchangErrorCode, Timezone};

const MINUTE_MS: i64 = 60_000;
const DAY_MS: i64 = 86_400_000;

fn minutes(offset: i32) -> i64 {
    i64::from(offset) * MINUTE_MS
}

pub fn resolve_utc_offset(
    timezone: &Timezone,
    reference_ms: i64,
    zones: &Zones,
) -> Result<i32, PanchangError> {
    match timezone {
        Timezone::Offset(offset) => {
            validate_offset(*offset)?;
            Ok(*offset)
        }
        // `Intl` refuses an invalid date, and the TypeScript blames the zone.
        Timezone::Name(name) => match zones.get(name).filter(|_| is_date(reference_ms)) {
            Some(zone) => Ok(zone.offset_minutes(reference_ms)),
            None => Err(PanchangError::new(
                format!(
                    "Cannot resolve timezone \"{name}\". Pass an IANA name, or a UTC offset in minutes \
                     (e.g. 330 for IST +05:30, -300 for EST -05:00)."
                ),
                PanchangErrorCode::TimezoneResolutionFailed,
            )),
        },
    }
}

/// Reads the date from UTC fields: nothing here looks at the host's time zone.
pub fn get_local_midnight_utc(ms: i64, offset_minutes: i32) -> i64 {
    let local = JsDate::from_ms(ms + minutes(offset_minutes));
    // `Date.UTC` in the TypeScript, so a year from 0 to 99 is moved to 1900.
    let midnight = JsDate::utc(local.utc_full_year(), local.utc_month(), local.utc_date());
    midnight.ms() - minutes(offset_minutes)
}

pub fn utc_to_local_display(ms: i64, offset_minutes: i32) -> i64 {
    ms + minutes(offset_minutes)
}

/// The first and last instants `validate_date` accepts: the years 1900 to 2100.
pub const SUPPORTED_START_MS: i64 = -2_208_988_800_000;
pub const SUPPORTED_END_MS: i64 = 4_133_980_799_999;

pub fn clamp_to_supported(ms: i64) -> i64 {
    ms.clamp(SUPPORTED_START_MS, SUPPORTED_END_MS)
}

/// `Date.UTC(year, month, day)` without its reading of years 0 to 99 as 1900 to 1999.
pub fn utc_date_ms(year: i32, month: i32, day: i32) -> i64 {
    utc_ms(year, month, day)
}

/// The instant `timezone` shows wall-clock time `wall_ms` (local time written as epoch ms), with the
/// offset in force then. A time a DST change skips moves forward across the gap; a repeated one takes
/// its first occurrence. `hint`, an offset likely in force, is tried first.
pub fn wall_clock_to_utc(
    wall_ms: i64,
    timezone: &Timezone,
    hint: Option<i32>,
    zones: &Zones,
) -> Result<(i64, i32), PanchangError> {
    let offset_at = |ms: i64| resolve_utc_offset(timezone, ms, zones);
    if let Timezone::Offset(_) = timezone {
        let offset = offset_at(wall_ms)?;
        return Ok((wall_ms - minutes(offset), offset));
    }
    if let Some(hint) = hint {
        let utc = wall_ms - minutes(hint);
        if offset_at(utc)? == hint {
            return Ok((utc, hint));
        }
    }
    let before = offset_at(wall_ms - DAY_MS)?;
    let after = offset_at(wall_ms + DAY_MS)?;
    let early = wall_ms - minutes(before);
    let early_offset = offset_at(early)?;
    if before == after {
        return Ok((early, early_offset));
    }
    let late = wall_ms - minutes(after);
    let early_valid = early_offset == before;
    let late_valid = offset_at(late)? == after;
    Ok(match (early_valid, late_valid) {
        (true, true) if early < late => (early, before),
        (_, true) => (late, after),
        (_, false) => (early, early_offset),
    })
}

/// UTC midnight two days before `start_year` to the end of the second day after `end_year`, which holds
/// every local date of those years at any offset; cut to the supported span when both years lie within
/// it, as nothing lands in the part cut away.
pub fn padded_year_window(start_year: i32, end_year: i32) -> (i64, i64) {
    let start = utc_date_ms(start_year, 0, 1) - 2 * DAY_MS;
    let end = utc_date_ms(end_year.saturating_add(1), 0, 1) - 1 + 2 * DAY_MS;
    if start_year < 1900 || end_year > 2100 {
        return (start, end);
    }
    (start.max(SUPPORTED_START_MS), end.min(SUPPORTED_END_MS))
}

/// Local midnight opening calendar year `year` in `timezone`, and the instant before the next one.
pub fn local_year_window(
    year: i32,
    timezone: &Timezone,
    zones: &Zones,
) -> Result<(i64, i64), PanchangError> {
    let opening = |year: i32| wall_clock_to_utc(utc_date_ms(year, 0, 1), timezone, None, zones);
    let (start, _) = opening(year)?;
    let (next, _) = opening(year.saturating_add(1))?;
    Ok((start, next - 1))
}

/// One instant per civil day of a zone, see [`civil_day_stepper`].
pub struct CivilDayStepper<'a> {
    start_ms: i64,
    timezone: &'a Timezone,
    zones: &'a Zones,
    offset: i32,
    day: i64,
    time_of_day: i64,
    previous: Option<i64>,
}

/// `start_ms`, then the same local time of day on each following date at that date's own offset. A time
/// of day a DST change skips moves forward (to the date's midnight if it would leave the date) and a
/// date the zone skips is passed over, so each step gives a later instant. A fixed offset steps exactly
/// 24 hours.
pub fn civil_day_stepper<'a>(
    start_ms: i64,
    timezone: &'a Timezone,
    zones: &'a Zones,
) -> Result<CivilDayStepper<'a>, PanchangError> {
    let offset = match timezone {
        // Not looked at when stepping, and not checked, as in the TypeScript.
        Timezone::Offset(_) => 0,
        Timezone::Name(_) => resolve_utc_offset(timezone, start_ms, zones)?,
    };
    let start_wall = start_ms + minutes(offset);
    Ok(CivilDayStepper {
        start_ms,
        timezone,
        zones,
        offset,
        day: start_wall.div_euclid(DAY_MS),
        time_of_day: start_wall.rem_euclid(DAY_MS),
        previous: None,
    })
}

impl CivilDayStepper<'_> {
    pub fn next_day(&mut self) -> Result<i64, PanchangError> {
        let next = match (self.previous, self.timezone) {
            (None, _) => self.start_ms,
            (Some(previous), Timezone::Offset(_)) => previous + DAY_MS,
            (Some(previous), Timezone::Name(_)) => loop {
                self.day += 1;
                let midnight = self.day * DAY_MS;
                let at = match self.on_day(midnight + self.time_of_day)? {
                    None => self.on_day(midnight)?,
                    found => found,
                };
                if let Some((ms, offset)) = at.filter(|&(ms, _)| ms > previous) {
                    self.offset = offset;
                    break ms;
                }
            },
        };
        self.previous = Some(next);
        Ok(next)
    }

    /// The instant of a wall-clock time, if it is still on the date.
    fn on_day(&self, wall_ms: i64) -> Result<Option<(i64, i32)>, PanchangError> {
        let at = wall_clock_to_utc(wall_ms, self.timezone, Some(self.offset), self.zones)?;
        let day = (at.0 + minutes(at.1)).div_euclid(DAY_MS);
        Ok((day == self.day).then_some(at))
    }
}

/// An instant on the civil date whose UTC midnight is `day_ms`, in `timezone`: `day_ms` itself where it
/// already falls on that date (every offset at or east of UTC), else the date's local midnight; `None`
/// for a date the zone skips.
pub fn instant_in_civil_day(
    day_ms: i64,
    timezone: &Timezone,
    zones: &Zones,
) -> Result<Option<i64>, PanchangError> {
    let offset = resolve_utc_offset(timezone, day_ms, zones)?;
    if offset >= 0 {
        return Ok(Some(day_ms));
    }
    let (ms, offset) = wall_clock_to_utc(day_ms, timezone, Some(offset), zones)?;
    let day = (ms + minutes(offset)).div_euclid(DAY_MS);
    Ok((day * DAY_MS == day_ms).then_some(ms))
}

/// The value a day-valued listing returns for the civil date whose UTC midnight is `day_ms`: the UTC
/// midnight that falls within that local day, so reading it in `timezone` gives the date back. That is
/// `day_ms` itself at every offset at or east of UTC, and the next UTC midnight west of it.
pub fn civil_day_value(
    day_ms: i64,
    timezone: &Timezone,
    zones: &Zones,
) -> Result<i64, PanchangError> {
    let offset = resolve_utc_offset(timezone, day_ms, zones)?;
    Ok(if offset < 0 { day_ms + DAY_MS } else { day_ms })
}

/// An instant as an offset-carrying ISO 8601 string, `"2025-01-14T07:09:44.172+05:30"`. An offset of 100
/// hours or more gets as many hour digits as it needs. Not the text of `iso_string`: a year past 9999
/// has no sign, and a negative one is only padded.
pub fn format_in_zone(ms: i64, offset_minutes: i32) -> Result<String, PanchangError> {
    validate_date(ms, Years::Any)?;
    let t = utc_fields(ms + minutes(offset_minutes));
    let offset = offset_minutes.unsigned_abs();
    // A day has about 200 of these: `format!` made them half the time of a day already calculated.
    let mut out = String::with_capacity(29);
    match u32::try_from(t.full_year) {
        Ok(year) => push_padded(&mut out, year, 1000),
        Err(_) => out += &format!("{:0>4}", t.full_year.to_string()),
    }
    for (mark, value, unit) in [
        ('-', t.month as u32 + 1, 10),
        ('-', t.date as u32, 10),
        ('T', t.hours as u32, 10),
        (':', t.minutes as u32, 10),
        (':', t.seconds as u32, 10),
        ('.', t.milliseconds as u32, 100),
        (if offset_minutes < 0 { '-' } else { '+' }, offset / 60, 10),
        (':', offset % 60, 10),
    ] {
        out.push(mark);
        push_padded(&mut out, value, unit);
    }
    Ok(out)
}

/// The digits of `value`, with zeros before it down from the place of `unit`.
fn push_padded(out: &mut String, value: u32, mut unit: u32) {
    while value / unit >= 10 {
        unit *= 10;
    }
    while unit > 0 {
        out.push(char::from(b'0' + (value / unit % 10) as u8));
        unit /= 10;
    }
}

fn validate_offset(offset: i32) -> Result<(), PanchangError> {
    if (-720..=840).contains(&offset) {
        return Ok(());
    }
    Err(PanchangError::new(
        format!("UTC offset must be an integer between -720 and 840, got {offset}"),
        PanchangErrorCode::InvalidTimezone,
    ))
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::json::Json;
    use crate::testing::{read_golden, Sha256};
    use crate::utils::zones::Zone;

    fn ms(json: &Json) -> i64 {
        json.num() as i64
    }

    /// `[first, [ms, offset], ...]` in minutes.
    fn zone_of(rule: &Json) -> Zone {
        let (first, changes) = rule.items().split_first().unwrap();
        let change = |c: &Json| (ms(&c.items()[0]) / 1000, c.items()[1].num() as i32 * 60);
        Zone {
            first: first.num() as i32 * 60,
            changes: changes.iter().map(change).collect(),
            rule: None,
        }
    }

    /// `AROUND` of `parity/timezones.src.ts`.
    const AROUND: [i64; 16] = [
        -90, -60, -30, -1, 0, 1, 29, 30, 31, 59, 60, 61, 90, 119, 120, 1440,
    ];

    /// `lines` of `parity/timezones.src.ts`: every function in one zone and year.
    fn lines(zones: &Zones, zone: &Zone, year: i32) -> [(&'static str, Vec<String>); 5] {
        let name = &Timezone::from("zone");
        let (mut edges, mut wall) = (Vec::new(), Vec::new());
        let mut before = zone.first / 60;
        for &(at, seconds) in &zone.changes {
            let (at, after) = (at * 1000, seconds / 60);
            let shown = |ms, offset| format_in_zone(ms, offset).unwrap();
            edges.push(format!(
                "{at} {} {}",
                shown(at - 1, before),
                shown(at, after)
            ));
            for around in AROUND {
                let wall_ms = at + minutes(before) + around * MINUTE_MS;
                for hint in [None, Some(before), Some(after), Some(0)] {
                    let (utc, offset) = wall_clock_to_utc(wall_ms, name, hint, zones).unwrap();
                    let hint = hint.map_or("none".to_string(), |h| h.to_string());
                    wall.push(format!("{wall_ms} {hint} {utc} {offset}"));
                }
            }
            before = after;
        }
        let (mut days, mut steps) = (Vec::new(), Vec::new());
        let mut day = utc_date_ms(year, 0, 1);
        while day < utc_date_ms(year + 1, 0, 1) {
            let offset = resolve_utc_offset(name, day, zones).unwrap();
            let inside = instant_in_civil_day(day, name, zones).unwrap();
            let inside = inside.map_or("null".to_string(), |ms| ms.to_string());
            let value = civil_day_value(day, name, zones).unwrap();
            let midnight = get_local_midnight_utc(day, offset);
            days.push(format!("{day} {inside} {value} {midnight}"));
            day += DAY_MS;
        }
        let (start, end) = local_year_window(year, name, zones).unwrap();
        for after in [0, 30, 150, 720, 1439] {
            let from = start + after * MINUTE_MS;
            let mut stepper = civil_day_stepper(from, name, zones).unwrap();
            steps.extend((0..366).map(|_| stepper.next_day().unwrap().to_string()));
        }
        let window = vec![format!("{start} {end}")];
        [
            ("edges", edges),
            ("wall", wall),
            ("days", days),
            ("steps", steps),
            ("window", window),
        ]
    }

    /// A group is in the golden line by line or as one digest.
    fn check(case: &Json, year: i32, what: &str) {
        let zone = zone_of(case.get("rule"));
        let given = zone.clone();
        let zones = Zones::from(move |_| Some(given.clone()));
        for (group, got) in lines(&zones, &zone, year) {
            match case.get(group) {
                Json::Array(want) => {
                    let want: Vec<_> = want.iter().map(Json::str).collect();
                    assert_eq!(got, want, "{what}: {group}");
                }
                want => {
                    let mut sha = Sha256::default();
                    got.iter()
                        .for_each(|line| sha.update(format!("{line}\n").as_bytes()));
                    assert_eq!(sha.hex(), want.str(), "{what}: {group}");
                }
            }
        }
    }

    #[test]
    fn every_zone_of_2025_is_as_in_the_typescript() {
        let golden = read_golden("utils/timezone-golden.json");
        let rules = golden.get("rules").items();
        let mut zones = 0;
        for case in rules {
            let names = case.get("zones").items();
            zones += names.len();
            check(case, 2025, names[0].str());
        }
        assert_eq!(zones as f64, golden.get("zones").num());
        let unusual = golden.get("unusual").items();
        assert_eq!(unusual.len(), 9);
        for case in unusual {
            check(case, case.get("year").num() as i32, case.get("zone").str());
        }
    }

    #[test]
    fn a_fixed_offset_is_as_in_the_typescript() {
        let golden = read_golden("utils/timezone-golden.json");
        let zones = Zones::from(|_| None);
        for case in golden.get("offsets").items() {
            let offset = case.items()[0].num() as i32;
            match (
                resolve_utc_offset(&offset.into(), 0, &zones),
                &case.items()[1],
            ) {
                (Err(e), want) => assert_eq!(e.code().as_str(), want.str()),
                (Ok(got), want) => assert_eq!(f64::from(got), want.num()),
            }
        }
        for case in golden.get("fixed").items() {
            let offset = case.get("offset").num() as i32;
            let zone = &Timezone::Offset(offset);
            let list = |name: &str| -> Vec<i64> { case.get(name).items().iter().map(ms).collect() };
            let at = 1_000_000_000_000;
            let (utc, got) = wall_clock_to_utc(at, zone, None, &zones).unwrap();
            assert_eq!(list("wall"), [utc, i64::from(got)]);
            let (start, end) = local_year_window(2025, zone, &zones).unwrap();
            assert_eq!(list("year"), [start, end]);
            let mut stepper = civil_day_stepper(at, zone, &zones).unwrap();
            assert_eq!(list("steps"), [(); 3].map(|()| stepper.next_day().unwrap()));
            let instants = [at, -1, utc_date_ms(50, 5, 1)];
            assert_eq!(
                list("midnight"),
                instants.map(|ms| get_local_midnight_utc(ms, offset))
            );
            assert_eq!(ms(case.get("display")), utc_to_local_display(at, offset));
            let day = 19 * DAY_MS;
            let inside = instant_in_civil_day(day, zone, &zones).unwrap();
            assert_eq!(Some(ms(case.get("inDay"))), inside);
            let value = civil_day_value(day, zone, &zones).unwrap();
            assert_eq!(ms(case.get("value")), value);
        }
    }

    #[test]
    fn dates_and_texts_are_as_in_the_typescript() {
        let golden = read_golden("utils/timezone-golden.json");
        for case in golden.get("formats").items() {
            let [at, offset, want] = case.items() else {
                panic!("{case:?}");
            };
            let got = format_in_zone(ms(at), offset.num() as i32).unwrap();
            assert_eq!(got, want.str());
        }
        let numbers = |json: &Json| -> Vec<i64> { json.items().iter().map(ms).collect() };
        for case in golden.get("utcDates").items().iter().map(numbers) {
            let got = utc_date_ms(case[0] as i32, case[1] as i32, case[2] as i32);
            assert_eq!(got, case[3], "{case:?}");
        }
        for case in golden.get("paddedYears").items().iter().map(numbers) {
            let got = padded_year_window(case[0] as i32, case[1] as i32);
            assert_eq!(got, (case[2], case[3]), "{case:?}");
        }
        for case in golden.get("clamped").items().iter().map(numbers) {
            assert_eq!(clamp_to_supported(case[0]), case[1]);
        }
        let invalid = format_in_zone(8_640_000_000_000_001, 0).unwrap_err();
        assert_eq!(invalid.code(), PanchangErrorCode::InvalidDate);
    }

    /// No year overflows, and one past what a `Date` holds is refused by `validate_date`.
    #[test]
    fn a_year_out_of_reach_gives_an_invalid_date() {
        for year in [i32::MIN, i32::MAX] {
            let (start, end) = padded_year_window(year, year);
            for ms in [start, end] {
                let refused = validate_date(ms, Years::Any).unwrap_err();
                assert_eq!(refused.code(), PanchangErrorCode::InvalidDate);
            }
        }
    }

    /// On the system's own data. What the zones of `ci/timezones.sh` do in full, for what is settled.
    #[cfg(feature = "tz")]
    #[test]
    fn names_and_settled_history_are_as_in_the_typescript() {
        let golden = read_golden("utils/timezone-golden.json");
        let zones = Zones::system();
        for case in golden.get("names").items() {
            let name = case.items()[0].str();
            let at = utc_date_ms(2025, 6, 15);
            match (
                resolve_utc_offset(&name.into(), at, &zones),
                &case.items()[1],
            ) {
                (Err(e), want) => assert_eq!(*want, Json::String(e.code().to_string()), "{name}"),
                (Ok(got), want) => assert_eq!(*want, Json::Number(got.into()), "{name}"),
            }
        }
        for case in golden.get("unusual").items() {
            let name = case.get("zone").str();
            let given = zone_of(case.get("rule"));
            let system = zones.get(name).unwrap_or_else(|| panic!("no {name}"));
            for &(at, _) in &given.changes {
                for ms in [at * 1000 - 1, at * 1000] {
                    let want = given.offset_minutes(ms);
                    assert_eq!(system.offset_minutes(ms), want, "{name} at {ms}");
                }
            }
        }
    }
}
