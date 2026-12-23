use std::collections::BTreeMap;

use super::festivals_table_types::{read_description, read_format, LocalizedString};
use super::table_file::{read_languages, read_years, to_file, Years};
use crate::json_reader::{parse, At, Read};
use crate::json_writer::json_object;
use crate::types::{Language, MoonPhaseName, PanchangError, Text};

/// Exactly four per table, referenced by index.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct MoonPhaseDictEntry {
    /// The phase this row names.
    pub phase: MoonPhaseName,
    /// The phase's display name in each table language, a fixed string per phase such as "New Moon"
    /// or "अमावस्या".
    pub name: LocalizedString,
    /// A line about the phase in each language; `None`, and no key in the file, when it has none.
    pub description: Option<LocalizedString>,
}

json_object!(MoonPhaseDictEntry {
    "phase": phase,
    "name": name,
    "description"? description,
});

impl MoonPhaseDictEntry {
    fn read(at: &At<'_>) -> Read<MoonPhaseDictEntry> {
        Ok(MoonPhaseDictEntry {
            phase: at.field("phase")?.member(MoonPhaseName::ALL)?,
            name: LocalizedString::read(&at.field("name")?)?,
            description: read_description(at)?,
        })
    }
}

/// One phase instant as the Moon phase table readers of the panchang package return it, from either
/// table layout, with its name and description resolved to a single language.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct MoonPhaseTableEntry {
    /// The phase's display name in the requested language, or in the first language present when
    /// the table lacks it.
    pub name: Text,
    /// The phase the entry records.
    pub phase: MoonPhaseName,
    /// ISO UTC instant; the phase is global, only its local date depends on the time zone.
    pub time: String,
    /// The phase's gloss in the requested language, or in the first language present.
    pub description: Option<Text>,
}

json_object!(MoonPhaseTableEntry {
    "name": name,
    "phase": phase,
    "time": time,
    "description"? description,
});

/// One phase as the second format stores it: a dictionary index and an instant.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct PackedMoonPhaseEvent {
    /// Index into the dictionary.
    pub i: i32,
    /// The phase instant as epoch milliseconds.
    pub t: i64,
}

json_object!(PackedMoonPhaseEvent {
    "i": i,
    "t": t,
});

impl PackedMoonPhaseEvent {
    fn read(at: &At<'_>) -> Read<PackedMoonPhaseEvent> {
        Ok(PackedMoonPhaseEvent {
            i: at.field("i")?.whole()?,
            t: at.field("t")?.instant()?,
        })
    }
}

/// One dated row of a format 2 Moon phases table. `Session::build_moon_phases_table` emits rows
/// sorted by date and only for dates on which a phase falls.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct PackedMoonPhaseTableDay {
    /// The civil date as YYYY-MM-DD that the instant falls on at the table's fixed offset
    /// (`MoonPhaseTableMeta::timezone_offset_minutes`).
    pub date: String,
    /// The phase instants that fall on that date.
    pub phases: Vec<PackedMoonPhaseEvent>,
}

json_object!(PackedMoonPhaseTableDay {
    "date": date,
    "phases": phases,
});

impl PackedMoonPhaseTableDay {
    fn read(at: &At<'_>) -> Read<PackedMoonPhaseTableDay> {
        Ok(PackedMoonPhaseTableDay {
            date: at.field("date")?.date()?,
            phases: at.field("phases")?.list(PackedMoonPhaseEvent::read)?,
        })
    }
}

/// One dated row of a Moon phases table as the Moon phase table readers of the panchang package
/// return it.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct MoonPhaseTableDay {
    /// The civil date as YYYY-MM-DD at the table's fixed offset.
    pub date: String,
    /// The phase instants on that date in table order. A dictionary index outside the table's dict
    /// is skipped.
    pub phases: Vec<MoonPhaseTableEntry>,
}

json_object!(MoonPhaseTableDay {
    "date": date,
    "phases": phases,
});

/// No coordinates: lunar phases are location-independent instants.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct MoonPhaseTableMeta {
    /// 2 is the dictionary-encoded layout; `None` the first one, still read.
    pub format: Option<i32>,
    /// The free-text label given in the build options, copied verbatim; empty when none was given.
    pub reference_location: String,
    /// The fixed UTC offset in minutes (330 for IST) each phase instant was shifted by to pick its
    /// date key.
    pub timezone_offset_minutes: i32,
    /// The languages every name and description carries, in the order the build options gave them;
    /// en then hi when they gave none.
    pub languages: Vec<Language>,
    /// The first year the table covers, inclusive.
    pub start_year: i32,
    /// The last year the table covers, inclusive.
    pub end_year: i32,
    /// The text given in the build options; empty when none was.
    pub generated_at: String,
    /// The free-text note given in the build options, or, when `note` was `None`, the builder's
    /// default text explaining that phases are worldwide instants dated in the table's offset.
    pub note: Text,
}

json_object!(MoonPhaseTableMeta {
    "format"? format,
    "referenceLocation": reference_location,
    "timezoneOffsetMinutes": timezone_offset_minutes,
    "languages": languages,
    "startYear": start_year,
    "endYear": end_year,
    "generatedAt": generated_at,
    "note": note,
});

impl MoonPhaseTableMeta {
    fn read(at: &At<'_>) -> Read<MoonPhaseTableMeta> {
        Ok(MoonPhaseTableMeta {
            format: read_format(at)?,
            reference_location: at.field("referenceLocation")?.text()?,
            timezone_offset_minutes: at.field("timezoneOffsetMinutes")?.whole()?,
            languages: read_languages(at)?,
            start_year: at.field("startYear")?.whole()?,
            end_year: at.field("endYear")?.whole()?,
            generated_at: at.field("generatedAt")?.text()?,
            note: at.field("note")?.text()?.into(),
        })
    }
}

/// A moon phases table of the second format: the four phases in a dictionary, and days that index
/// it. It is what `Session::build_moon_phases_table` returns.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct MoonPhasesFile {
    /// What the table was built for; `_meta` in the file.
    pub meta: MoonPhaseTableMeta,
    /// The phase dictionary that `PackedMoonPhaseEvent::i` indexes
    pub dict: Vec<MoonPhaseDictEntry>,
    /// The days with a phase, by year, in date order.
    pub years: BTreeMap<i32, Vec<PackedMoonPhaseTableDay>>,
}

json_object!(MoonPhasesFile {
    "_meta": meta,
    "_dict": dict,
    "years": years,
});

impl MoonPhasesFile {
    /// The text of the file: JSON with an indent of two spaces, and a new line at the end.
    pub fn to_json(&self) -> String {
        to_file(self)
    }
}

/// An entry of a table of the first format.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct MoonPhaseTableEntryRaw {
    /// The phase's name in each language.
    pub name: LocalizedString,
    /// The phase the entry records.
    pub phase: MoonPhaseName,
    /// The phase instant as an ISO 8601 UTC string, passed through unchanged by the reader.
    pub time: String,
    /// `None`, and no key in the file, when the phase has none.
    pub description: Option<LocalizedString>,
}

json_object!(MoonPhaseTableEntryRaw {
    "name": name,
    "phase": phase,
    "time": time,
    "description"? description,
});

impl MoonPhaseTableEntryRaw {
    fn read(at: &At<'_>) -> Read<MoonPhaseTableEntryRaw> {
        Ok(MoonPhaseTableEntryRaw {
            name: LocalizedString::read(&at.field("name")?)?,
            phase: at.field("phase")?.member(MoonPhaseName::ALL)?,
            time: at.field("time")?.text()?,
            description: read_description(at)?,
        })
    }
}

/// One dated row of a v1 (4.x) Moon phases table, with its entries stored inline rather than as
/// packed events.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct RawMoonPhaseTableDay {
    /// The civil date as YYYY-MM-DD at the table's fixed offset.
    pub date: String,
    /// The day's entries in file order.
    pub phases: Vec<MoonPhaseTableEntryRaw>,
}

json_object!(RawMoonPhaseTableDay {
    "date": date,
    "phases": phases,
});

impl RawMoonPhaseTableDay {
    fn read(at: &At<'_>) -> Read<RawMoonPhaseTableDay> {
        Ok(RawMoonPhaseTableDay {
            date: at.field("date")?.date()?,
            phases: at.field("phases")?.list(MoonPhaseTableEntryRaw::read)?,
        })
    }
}

/// A table of the first format, every text in its place. No builder makes one any longer.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct MoonPhasesFileV1 {
    /// What the table was built for; `_meta` in the file.
    pub meta: MoonPhaseTableMeta,
    /// The days with a phase, by year.
    pub years: BTreeMap<i32, Vec<RawMoonPhaseTableDay>>,
}

json_object!(MoonPhasesFileV1 {
    "_meta": meta,
    "years": years,
});

/// A table of either format. One with a dictionary is of the second.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub enum AnyMoonPhasesFile {
    /// The second format, with a dictionary.
    V2(MoonPhasesFile),
    /// The first format.
    V1(MoonPhasesFileV1),
}

impl AnyMoonPhasesFile {
    /// Reads the text of a file. What is not such a table gives `INVALID_INPUT`, which names the place;
    /// keys that are not known are passed over.
    pub fn from_json(text: &str) -> Result<AnyMoonPhasesFile, PanchangError> {
        let json = parse(text)?;
        let at = At::root(&json);
        let meta = MoonPhaseTableMeta::read(&at.field("_meta")?)?;
        if let Some(dict) = at.optional("_dict")?.filter(At::is_list) {
            return Ok(AnyMoonPhasesFile::V2(MoonPhasesFile {
                meta,
                dict: dict.list(MoonPhaseDictEntry::read)?,
                years: read_years(&at, PackedMoonPhaseTableDay::read)?,
            }));
        }
        let years: Years<RawMoonPhaseTableDay> = read_years(&at, RawMoonPhaseTableDay::read)?;
        Ok(AnyMoonPhasesFile::V1(MoonPhasesFileV1 { meta, years }))
    }

    /// The text of the file: JSON with an indent of two spaces, and a new line at the end.
    pub fn to_json(&self) -> String {
        match self {
            AnyMoonPhasesFile::V2(file) => to_file(file),
            AnyMoonPhasesFile::V1(file) => to_file(file),
        }
    }

    /// What the table was built for.
    pub fn meta(&self) -> &MoonPhaseTableMeta {
        match self {
            AnyMoonPhasesFile::V2(file) => &file.meta,
            AnyMoonPhasesFile::V1(file) => &file.meta,
        }
    }
}

impl From<MoonPhasesFile> for AnyMoonPhasesFile {
    fn from(file: MoonPhasesFile) -> AnyMoonPhasesFile {
        AnyMoonPhasesFile::V2(file)
    }
}
