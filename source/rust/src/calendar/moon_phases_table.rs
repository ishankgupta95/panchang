use super::table_file::day_on;
use crate::jsnum::is_date;
use crate::types::{
    AnyMoonPhasesFile, JsDate, Language, MoonPhaseDictEntry, MoonPhaseTableDay,
    MoonPhaseTableEntry, MoonPhaseTableEntryRaw, MoonPhasesFile, PackedMoonPhaseTableDay,
    PanchangError, PanchangErrorCode, RawMoonPhaseTableDay, TableDate, TableYearRange,
};

/// The first and the last Gregorian year a table covers.
pub fn read_moon_phases_year_range(source: &AnyMoonPhasesFile) -> TableYearRange {
    let meta = source.meta();
    TableYearRange {
        start: meta.start_year,
        end: meta.end_year,
    }
}

/// `INVALID_INPUT` for an instant JavaScript's `Date` cannot hold, where the TypeScript throws a
/// `RangeError`. Only a table made by hand has one.
fn flatten_dict(
    entry: &MoonPhaseDictEntry,
    epoch_ms: i64,
    lang: Language,
) -> Result<MoonPhaseTableEntry, PanchangError> {
    if !is_date(epoch_ms) {
        return Err(PanchangError::new(
            "Invalid time value",
            PanchangErrorCode::InvalidInput,
        ));
    }
    Ok(MoonPhaseTableEntry {
        name: entry.name.pick(lang),
        phase: entry.phase,
        time: JsDate::from_ms(epoch_ms).to_string(),
        description: entry.description.as_ref().map(|d| d.pick(lang)),
    })
}

fn flatten_v1(raw: &MoonPhaseTableEntryRaw, lang: Language) -> MoonPhaseTableEntry {
    MoonPhaseTableEntry {
        name: raw.name.pick(lang),
        phase: raw.phase,
        time: raw.time.clone(),
        description: raw.description.as_ref().map(|d| d.pick(lang)),
    }
}

/// An index the dictionary does not have is passed over.
fn unpack(
    file: &MoonPhasesFile,
    day: &PackedMoonPhaseTableDay,
    lang: Language,
) -> Result<Vec<MoonPhaseTableEntry>, PanchangError> {
    { day.phases.iter() }
        .filter_map(|p| Some((file.dict.get(usize::try_from(p.i).ok()?)?, p.t)))
        .map(|(entry, t)| flatten_dict(entry, t, lang))
        .collect()
}

fn unpack_v1(day: &RawMoonPhaseTableDay, lang: Language) -> Vec<MoonPhaseTableEntry> {
    day.phases.iter().map(|raw| flatten_v1(raw, lang)).collect()
}

/// Moon-phase days for a Gregorian year; `None` outside the table's range.
pub fn read_moon_phases_for_year(
    source: &AnyMoonPhasesFile,
    year: i32,
    lang: Language,
) -> Result<Option<Vec<MoonPhaseTableDay>>, PanchangError> {
    let mut out = Vec::new();
    match source {
        AnyMoonPhasesFile::V2(file) => {
            let Some(days) = file.years.get(&year) else {
                return Ok(None);
            };
            for day in days {
                let (date, phases) = (day.date.clone(), unpack(file, day, lang)?);
                out.push(MoonPhaseTableDay { date, phases });
            }
        }
        AnyMoonPhasesFile::V1(file) => {
            let Some(days) = file.years.get(&year) else {
                return Ok(None);
            };
            for day in days {
                let (date, phases) = (day.date.clone(), unpack_v1(day, lang));
                out.push(MoonPhaseTableDay { date, phases });
            }
        }
    }
    Ok(Some(out))
}

/// Moon phases on one date; an instant is resolved in the table's reference time zone.
pub fn read_moon_phases_for_date<'a>(
    source: &AnyMoonPhasesFile,
    date: impl Into<TableDate<'a>>,
    lang: Language,
) -> Result<Vec<MoonPhaseTableEntry>, PanchangError> {
    let (date, offset) = (date.into(), source.meta().timezone_offset_minutes);
    match source {
        AnyMoonPhasesFile::V2(file) => match day_on(&file.years, date, offset, |d| &d.date) {
            Some(day) => unpack(file, day, lang),
            None => Ok(Vec::new()),
        },
        AnyMoonPhasesFile::V1(file) => {
            let day = day_on(&file.years, date, offset, |d| &d.date);
            Ok(day.map(|day| unpack_v1(day, lang)).unwrap_or_default())
        }
    }
}
