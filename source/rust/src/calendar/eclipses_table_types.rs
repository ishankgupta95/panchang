use std::collections::BTreeMap;

use super::festivals_table_types::{read_description, LocalizedString};
use super::table_file::{read_languages, read_years, to_file};
use crate::json_reader::{parse, At, Read};
use crate::json_writer::json_object;
use crate::types::{EclipseKind, EclipseSubtype, Language, PanchangError, Text};

/// Sutak kāla: emitted only for eclipses visible from the location.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct EclipseSutak {
    /// ISO UTC: 12h before first contact for solar, 9h for lunar.
    pub start: String,
    /// ISO UTC: coincides with the eclipse's end (moksha).
    pub end: String,
}

json_object!(EclipseSutak {
    "start": start,
    "end": end,
});

/// One eclipse as it sits in the JSON, every locale present.
#[derive(Clone, Debug, PartialEq)]
pub struct EclipseTableEntryRaw {
    pub name: LocalizedString,
    pub kind: EclipseKind,
    pub subtype: EclipseSubtype,
    /// ISO UTC: first contact (penumbral for lunar, partial begin for solar).
    pub start: String,
    pub peak: String,
    pub end: String,
    /// Fraction of the disc's **area** covered at peak, [0, 1]; umbral for lunar.
    pub obscuration: f64,
    /// The *diameter* fraction catalogues publish: >1 total, <0 penumbral lunar.
    pub magnitude: f64,
    /// Above the horizon during at least one phase.
    pub visible_from_location: bool,
    pub visible_at_peak: bool,
    pub description: Option<LocalizedString>,
    pub sutak: Option<EclipseSutak>,
}

// The order of the object the builder makes, not that of the TypeScript's interface.
json_object!(EclipseTableEntryRaw {
    "name": name,
    "kind": kind,
    "subtype": subtype,
    "start": start,
    "peak": peak,
    "end": end,
    "obscuration": obscuration,
    "magnitude": magnitude,
    "visibleFromLocation": visible_from_location,
    "visibleAtPeak": visible_at_peak,
    "description"? description,
    "sutak"? sutak,
});

impl EclipseTableEntryRaw {
    fn read(at: &At<'_>) -> Read<EclipseTableEntryRaw> {
        let sutak = match at.optional("sutak")? {
            Some(at) => Some(EclipseSutak {
                start: at.field("start")?.text()?,
                end: at.field("end")?.text()?,
            }),
            None => None,
        };
        Ok(EclipseTableEntryRaw {
            name: LocalizedString::read(&at.field("name")?)?,
            kind: at.field("kind")?.member(EclipseKind::ALL)?,
            subtype: at.field("subtype")?.member(EclipseSubtype::ALL)?,
            start: at.field("start")?.text()?,
            peak: at.field("peak")?.text()?,
            end: at.field("end")?.text()?,
            obscuration: at.field("obscuration")?.number()?,
            magnitude: at.field("magnitude")?.number()?,
            visible_from_location: at.field("visibleFromLocation")?.boolean()?,
            visible_at_peak: at.field("visibleAtPeak")?.boolean()?,
            description: read_description(at)?,
            sutak,
        })
    }
}

/// An [`EclipseTableEntryRaw`] in one language.
#[derive(Clone, Debug, PartialEq)]
pub struct EclipseTableEntry {
    pub name: Text,
    pub kind: EclipseKind,
    pub subtype: EclipseSubtype,
    pub start: String,
    pub peak: String,
    pub end: String,
    pub obscuration: f64,
    pub magnitude: f64,
    pub visible_from_location: bool,
    pub visible_at_peak: bool,
    pub sutak: Option<EclipseSutak>,
    pub description: Option<Text>,
}

json_object!(EclipseTableEntry {
    "name": name,
    "kind": kind,
    "subtype": subtype,
    "start": start,
    "peak": peak,
    "end": end,
    "obscuration": obscuration,
    "magnitude": magnitude,
    "visibleFromLocation": visible_from_location,
    "visibleAtPeak": visible_at_peak,
    "sutak"? sutak,
    "description"? description,
});

#[derive(Clone, Debug, PartialEq)]
pub struct RawEclipseTableDay {
    pub date: String,
    pub eclipses: Vec<EclipseTableEntryRaw>,
}

json_object!(RawEclipseTableDay {
    "date": date,
    "eclipses": eclipses,
});

impl RawEclipseTableDay {
    fn read(at: &At<'_>) -> Read<RawEclipseTableDay> {
        Ok(RawEclipseTableDay {
            date: at.field("date")?.date()?,
            eclipses: at.field("eclipses")?.list(EclipseTableEntryRaw::read)?,
        })
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct EclipseTableDay {
    /// ISO `YYYY-MM-DD`, in the table's reference time zone.
    pub date: String,
    pub eclipses: Vec<EclipseTableEntry>,
}

json_object!(EclipseTableDay {
    "date": date,
    "eclipses": eclipses,
});

#[derive(Clone, Debug, PartialEq)]
pub struct EclipseTableMeta {
    pub reference_location: String,
    pub latitude: f64,
    pub longitude: f64,
    pub timezone_offset_minutes: i32,
    pub visible_only: bool,
    pub languages: Vec<Language>,
    pub start_year: i32,
    pub end_year: i32,
    pub generated_at: String,
    pub note: Text,
}

json_object!(EclipseTableMeta {
    "referenceLocation": reference_location,
    "latitude": latitude,
    "longitude": longitude,
    "timezoneOffsetMinutes": timezone_offset_minutes,
    "visibleOnly": visible_only,
    "languages": languages,
    "startYear": start_year,
    "endYear": end_year,
    "generatedAt": generated_at,
    "note": note,
});

impl EclipseTableMeta {
    fn read(at: &At<'_>) -> Read<EclipseTableMeta> {
        Ok(EclipseTableMeta {
            reference_location: at.field("referenceLocation")?.text()?,
            latitude: at.field("latitude")?.number()?,
            longitude: at.field("longitude")?.number()?,
            timezone_offset_minutes: at.field("timezoneOffsetMinutes")?.whole()?,
            visible_only: at.field("visibleOnly")?.boolean()?,
            languages: read_languages(at)?,
            start_year: at.field("startYear")?.whole()?,
            end_year: at.field("endYear")?.whole()?,
            generated_at: at.field("generatedAt")?.text()?,
            note: at.field("note")?.text()?.into(),
        })
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct EclipsesFile {
    pub meta: EclipseTableMeta,
    pub years: BTreeMap<i32, Vec<RawEclipseTableDay>>,
}

json_object!(EclipsesFile {
    "_meta": meta,
    "years": years,
});

impl EclipsesFile {
    /// Reads the text of a file. What is not such a table gives `INVALID_INPUT`, which names the place;
    /// keys that are not known are passed over.
    pub fn from_json(text: &str) -> Result<EclipsesFile, PanchangError> {
        let json = parse(text)?;
        let at = At::root(&json);
        Ok(EclipsesFile {
            meta: EclipseTableMeta::read(&at.field("_meta")?)?,
            years: read_years(&at, RawEclipseTableDay::read)?,
        })
    }

    /// The text of the file: JSON with an indent of two spaces, and a new line at the end.
    pub fn to_json(&self) -> String {
        to_file(self)
    }
}
