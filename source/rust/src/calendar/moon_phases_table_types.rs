use std::collections::BTreeMap;

use super::festivals_table_types::{read_description, read_format, LocalizedString};
use super::table_file::{read_languages, read_years, to_file, Years};
use crate::json_reader::{parse, At, Read};
use crate::json_writer::json_object;
use crate::types::{Language, MoonPhaseName, PanchangError, Text};

/// Exactly four per table, referenced by index.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct MoonPhaseDictEntry {
    pub phase: MoonPhaseName,
    pub name: LocalizedString,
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

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct MoonPhaseTableEntry {
    pub name: Text,
    pub phase: MoonPhaseName,
    /// ISO UTC instant; the phase is global, only its local date depends on the time zone.
    pub time: String,
    pub description: Option<Text>,
}

json_object!(MoonPhaseTableEntry {
    "name": name,
    "phase": phase,
    "time": time,
    "description"? description,
});

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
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

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct PackedMoonPhaseTableDay {
    pub date: String,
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

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct MoonPhaseTableDay {
    pub date: String,
    pub phases: Vec<MoonPhaseTableEntry>,
}

json_object!(MoonPhaseTableDay {
    "date": date,
    "phases": phases,
});

/// No coordinates: lunar phases are location-independent instants.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct MoonPhaseTableMeta {
    /// 2 is the dictionary-encoded layout; `None` the first one, still read.
    pub format: Option<i32>,
    pub reference_location: String,
    pub timezone_offset_minutes: i32,
    pub languages: Vec<Language>,
    pub start_year: i32,
    pub end_year: i32,
    pub generated_at: String,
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

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct MoonPhasesFile {
    pub meta: MoonPhaseTableMeta,
    pub dict: Vec<MoonPhaseDictEntry>,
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
pub struct MoonPhaseTableEntryRaw {
    pub name: LocalizedString,
    pub phase: MoonPhaseName,
    pub time: String,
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

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct RawMoonPhaseTableDay {
    pub date: String,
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
pub struct MoonPhasesFileV1 {
    pub meta: MoonPhaseTableMeta,
    pub years: BTreeMap<i32, Vec<RawMoonPhaseTableDay>>,
}

json_object!(MoonPhasesFileV1 {
    "_meta": meta,
    "years": years,
});

/// A table of either format. One with a dictionary is of the second.
#[derive(Clone, Debug, PartialEq, Eq)]
pub enum AnyMoonPhasesFile {
    V2(MoonPhasesFile),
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
