use std::cmp::Reverse;

use crate::calendar::table_file::day_on;
use crate::types::{
    MuhurtaFile, MuhurtaTableDay, PackedMuhurtaTableDay, TableDate, TableYearRange,
};

/// The first and the last Gregorian year a table covers.
pub fn read_muhurta_year_range(source: &MuhurtaFile) -> TableYearRange {
    TableYearRange {
        start: source.meta.start_year,
        end: source.meta.end_year,
    }
}

/// The occasion of the rule the table was made with.
pub fn read_muhurta_occasion(source: &MuhurtaFile) -> &str {
    &source.meta.occasion
}

/// An index the dictionary does not have is passed over.
fn flatten(source: &MuhurtaFile, day: &PackedMuhurtaTableDay) -> MuhurtaTableDay {
    let factors = day.f.iter();
    let factors = factors.filter_map(|&i| source.dict.get(usize::try_from(i).ok()?));
    MuhurtaTableDay {
        date: day.date.clone(),
        score: day.s,
        passes: day.p == 1,
        factors: factors.cloned().collect(),
    }
}

/// Scored days for a year, ordered by date; `None` when out of range.
pub fn read_muhurta_for_year(source: &MuhurtaFile, year: i32) -> Option<Vec<MuhurtaTableDay>> {
    let days = source.years.get(&year)?.iter();
    Some(days.map(|day| flatten(source, day)).collect())
}

/// `date` is ISO `YYYY-MM-DD`, or an instant read in the table's reference time zone.
pub fn read_muhurta_for_date<'a>(
    source: &MuhurtaFile,
    date: impl Into<TableDate<'a>>,
) -> Option<MuhurtaTableDay> {
    let offset = source.meta.timezone_offset_minutes;
    let day = day_on(&source.years, date.into(), offset, |d| &d.date)?;
    Some(flatten(source, day))
}

/// The best days of the whole table, the earlier first among equals.
pub fn read_best_muhurta_days(source: &MuhurtaFile, limit: usize) -> Vec<MuhurtaTableDay> {
    let mut all: Vec<_> = source.years.values().flatten().collect();
    all.sort_by(|a, b| (Reverse(a.s), &a.date).cmp(&(Reverse(b.s), &b.date)));
    let best = all.into_iter().take(limit);
    best.map(|day| flatten(source, day)).collect()
}
