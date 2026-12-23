use super::table_file::day_on;
use crate::types::{
    AnyFestivalsFile, FestivalDictEntry, FestivalTableDay, FestivalTableEntry,
    FestivalTableEntryRaw, FestivalsFile, Language, PackedFestivalTableDay, RawFestivalTableDay,
    TableDate, TableYearRange,
};

/// The first and the last Gregorian year a table covers.
pub fn read_festivals_year_range(source: &AnyFestivalsFile) -> TableYearRange {
    let meta = source.meta();
    TableYearRange {
        start: meta.start_year,
        end: meta.end_year,
    }
}

fn flatten_dict(entry: &FestivalDictEntry, lang: Language) -> FestivalTableEntry {
    FestivalTableEntry {
        key: entry.key.clone(),
        name: entry.name.pick(lang),
        r#type: entry.r#type,
        description: entry.description.as_ref().map(|d| d.pick(lang)),
    }
}

fn flatten_v1(raw: &FestivalTableEntryRaw, lang: Language) -> FestivalTableEntry {
    FestivalTableEntry {
        key: "".into(),
        name: raw.name.pick(lang),
        r#type: raw.r#type,
        description: raw.description.as_ref().map(|d| d.pick(lang)),
    }
}

/// An index the dictionary does not have is passed over.
fn unpack(
    file: &FestivalsFile,
    day: &PackedFestivalTableDay,
    lang: Language,
) -> Vec<FestivalTableEntry> {
    { day.festivals.iter() }
        .filter_map(|&i| file.dict.get(usize::try_from(i).ok()?))
        .map(|entry| flatten_dict(entry, lang))
        .collect()
}

fn unpack_v1(day: &RawFestivalTableDay, lang: Language) -> Vec<FestivalTableEntry> {
    day.festivals
        .iter()
        .map(|raw| flatten_v1(raw, lang))
        .collect()
}

/// Festival days for a year; `None` when out of range.
pub fn read_festivals_for_year(
    source: &AnyFestivalsFile,
    year: i32,
    lang: Language,
) -> Option<Vec<FestivalTableDay>> {
    let flat = |date: &String, festivals| FestivalTableDay {
        date: date.clone(),
        festivals,
    };
    Some(match source {
        AnyFestivalsFile::V2(file) => { file.years.get(&year)?.iter() }
            .map(|day| flat(&day.date, unpack(file, day, lang)))
            .collect(),
        AnyFestivalsFile::V1(file) => { file.years.get(&year)?.iter() }
            .map(|day| flat(&day.date, unpack_v1(day, lang)))
            .collect(),
    })
}

/// Festival emissions for one date; a text must be ISO `YYYY-MM-DD`.
pub fn read_festivals_for_date<'a>(
    source: &AnyFestivalsFile,
    date: impl Into<TableDate<'a>>,
    lang: Language,
) -> Vec<FestivalTableEntry> {
    let (date, offset) = (date.into(), source.meta().timezone_offset_minutes);
    let found = match source {
        AnyFestivalsFile::V2(file) => {
            day_on(&file.years, date, offset, |d| &d.date).map(|day| unpack(file, day, lang))
        }
        AnyFestivalsFile::V1(file) => {
            day_on(&file.years, date, offset, |d| &d.date).map(|day| unpack_v1(day, lang))
        }
    };
    found.unwrap_or_default()
}
