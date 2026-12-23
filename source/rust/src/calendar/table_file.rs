//! What the table files, their builders and their readers share. The TypeScript has a copy of each in
//! every file, so that a program with one reader loads nothing else.

use std::collections::BTreeMap;

use crate::jsnum::utc_fields;
use crate::json_reader::{At, Read};
use crate::json_writer::{JsonWriter, WriteJson};
use crate::types::{JsDate, Language, PanchangError, PanchangErrorCode, TableDate};

/// A table's days by year. JavaScript, too, gives keys that are whole numbers from the smallest up.
pub(crate) type Years<T> = BTreeMap<i32, Vec<T>>;

/// The text of a file: JSON with an indent of two spaces, and a new line at the end.
pub(crate) fn to_file(value: &impl WriteJson) -> String {
    let mut out = JsonWriter::indented();
    value.write_json(&mut out);
    out.finish() + "\n"
}

pub(crate) fn read_languages(meta: &At<'_>) -> Read<Vec<Language>> {
    meta.field("languages")?.list(|at| at.member(Language::ALL))
}

/// A year as a key of a file, `2025`, and in no other spelling.
fn year_key(text: &str) -> Option<i32> {
    let year = text.parse::<i32>().ok()?;
    (year >= 0 && year.to_string() == text).then_some(year)
}

pub(crate) fn read_years<T>(file: &At<'_>, read: impl Fn(&At<'_>) -> Read<T>) -> Read<Years<T>> {
    let years = file
        .field("years")?
        .entries(|key, at| match year_key(key) {
            Some(year) => Ok((year, at.list(&read)?)),
            None => at.fail("under a year, such as 2025"),
        })?;
    Ok(years.into_iter().collect())
}

/// The year and the `YYYY-MM-DD` of an instant on a clock so many minutes ahead of UTC.
pub(crate) fn to_date_key(date: JsDate, offset_minutes: i32) -> (i32, String) {
    // A caller's instant can be any `i64`.
    let shifted = utc_fields(date.ms().saturating_add(i64::from(offset_minutes) * 60_000));
    let (month, day) = (shifted.month + 1, shifted.date);
    let year = shifted.full_year as i32;
    (year, format!("{year}-{month:02}-{day:02}"))
}

/// The day of a table a caller asks for.
pub(crate) fn day_on<'a, T>(
    years: &'a Years<T>,
    date: TableDate<'_>,
    offset_minutes: i32,
    date_of: impl Fn(&T) -> &str,
) -> Option<&'a T> {
    let key = match date {
        TableDate::Text(text) => text.to_string(),
        TableDate::Instant(date) => to_date_key(date, offset_minutes).1,
    };
    // The first four characters, or no year when they are not that many bytes.
    let days = years.get(&year_key(key.get(..4)?)?)?;
    days.iter().find(|day| date_of(day) == key)
}

/// The checks every builder begins with.
pub(crate) fn validate_years(start_year: i32, end_year: i32) -> Result<(), PanchangError> {
    if start_year <= end_year {
        return Ok(());
    }
    Err(PanchangError::new(
        format!("startYear ({start_year}) must be ≤ endYear ({end_year})"),
        PanchangErrorCode::InvalidInput,
    ))
}

pub(crate) fn validate_languages(languages: &[Language]) -> Result<(), PanchangError> {
    if !languages.is_empty() {
        return Ok(());
    }
    Err(PanchangError::new(
        "languages must contain at least one locale",
        PanchangErrorCode::InvalidInput,
    ))
}
