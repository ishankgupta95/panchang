use super::table_file::day_on;
use crate::types::{
    EclipseTableDay, EclipseTableEntry, EclipseTableEntryRaw, EclipsesFile, Language, TableDate,
    TableYearRange,
};

/// The first and the last Gregorian year a table covers.
pub fn read_eclipses_year_range(source: &EclipsesFile) -> TableYearRange {
    TableYearRange {
        start: source.meta.start_year,
        end: source.meta.end_year,
    }
}

fn flatten(raw: &EclipseTableEntryRaw, lang: Language) -> EclipseTableEntry {
    EclipseTableEntry {
        name: raw.name.pick(lang),
        kind: raw.kind,
        subtype: raw.subtype,
        start: raw.start.clone(),
        peak: raw.peak.clone(),
        end: raw.end.clone(),
        obscuration: raw.obscuration,
        magnitude: raw.magnitude,
        visible_from_location: raw.visible_from_location,
        visible_at_peak: raw.visible_at_peak,
        sutak: raw.sutak.clone(),
        description: raw.description.as_ref().map(|d| d.pick(lang)),
    }
}

/// Eclipse days for a year; `None` out of range, an empty list in range with none.
pub fn read_eclipses_for_year(
    source: &EclipsesFile,
    year: i32,
    lang: Language,
) -> Option<Vec<EclipseTableDay>> {
    let days = source.years.get(&year)?.iter();
    Some(
        days.map(|day| EclipseTableDay {
            date: day.date.clone(),
            eclipses: day.eclipses.iter().map(|e| flatten(e, lang)).collect(),
        })
        .collect(),
    )
}

/// Eclipses on one date, matched on the peak's local date.
pub fn read_eclipses_for_date<'a>(
    source: &EclipsesFile,
    date: impl Into<TableDate<'a>>,
    lang: Language,
) -> Vec<EclipseTableEntry> {
    let offset = source.meta.timezone_offset_minutes;
    match day_on(&source.years, date.into(), offset, |d| &d.date) {
        Some(day) => day.eclipses.iter().map(|e| flatten(e, lang)).collect(),
        None => Vec::new(),
    }
}
