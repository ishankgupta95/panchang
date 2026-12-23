use std::collections::BTreeMap;

use super::festivals_table_types::{read_description, LocalizedString};
use super::table_file::{read_languages, read_years, to_file};
use crate::json_reader::{parse, At, Read};
use crate::json_writer::json_object;
use crate::types::{EclipseKind, EclipseSubtype, Language, PanchangError, Text};

/// Sutak kāla: emitted only for eclipses visible from the location.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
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
#[non_exhaustive]
pub struct EclipseTableEntryRaw {
    /// Such as "Partial Solar Eclipse", in each language of the table.
    pub name: LocalizedString,
    /// Solar or lunar.
    pub kind: EclipseKind,
    /// The depth: as seen locally for solar, worldwide for lunar.
    pub subtype: EclipseSubtype,
    /// ISO UTC: first contact (penumbral for lunar, partial begin for solar).
    pub start: String,
    /// The instant of greatest eclipse; its local date at the table offset is the day the entry is
    /// filed under.
    pub peak: String,
    /// Last contact: partial end at the location for solar, penumbral end for lunar.
    pub end: String,
    /// Fraction of the disc's **area** covered at peak, [0, 1]; umbral for lunar.
    pub obscuration: f64,
    /// The *diameter* fraction catalogues publish: >1 total, <0 penumbral lunar.
    pub magnitude: f64,
    /// Above the horizon during at least one phase.
    pub visible_from_location: bool,
    /// True when the eclipsed body is above the horizon at `peak`.
    pub visible_at_peak: bool,
    /// A line per language with the obscuration in percent, or that there is no sutak; `None` when
    /// a file has none.
    pub description: Option<LocalizedString>,
    /// The sutak window. Only an eclipse that is visible from the place and not penumbral has one.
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
#[non_exhaustive]
pub struct EclipseTableEntry {
    /// `EclipseTableEntryRaw::name` in the requested language, or in the first language present
    /// when the table lacks it.
    pub name: Text,
    /// Solar or lunar.
    pub kind: EclipseKind,
    /// The depth: as seen locally for solar, worldwide for lunar.
    pub subtype: EclipseSubtype,
    /// First contact, copied from `EclipseTableEntryRaw::start`.
    pub start: String,
    /// The instant of greatest eclipse.
    pub peak: String,
    /// Last contact, copied from `EclipseTableEntryRaw::end`.
    pub end: String,
    /// The fraction of the disc area covered at `peak`, 0 to 1.
    pub obscuration: f64,
    /// The catalogue diameter fraction at the peak.
    pub magnitude: f64,
    /// True when the eclipsed body is above the horizon at the reference location during some
    /// phase.
    pub visible_from_location: bool,
    /// True when the eclipsed body is above the horizon at `peak`.
    pub visible_at_peak: bool,
    /// The sutak window, `None` when the entry has none.
    pub sutak: Option<EclipseSutak>,
    /// The entry's description in the requested language, or in the first language present.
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

/// One local date of an eclipses table with its entries.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct RawEclipseTableDay {
    /// The local calendar date, YYYY-MM-DD, at the table's `timezone_offset_minutes`.
    pub date: String,
    /// Holds at least one entry, ascending by peak.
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

/// One local date of an eclipses table as the eclipse table readers of the panchang package return
/// it.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct EclipseTableDay {
    /// ISO `YYYY-MM-DD`, in the table's reference time zone.
    pub date: String,
    /// The date's entries in table order.
    pub eclipses: Vec<EclipseTableEntry>,
}

json_object!(EclipseTableDay {
    "date": date,
    "eclipses": eclipses,
});

/// The _meta block of an `EclipsesFile`: the options the table was built with, after defaults were
/// applied.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct EclipseTableMeta {
    /// The label given in the build options, verbatim.
    pub reference_location: String,
    /// The reference location's latitude, degrees north.
    pub latitude: f64,
    /// The reference location's longitude, degrees east.
    pub longitude: f64,
    /// The fixed offset, minutes east of UTC, that the date keys are written in.
    pub timezone_offset_minutes: i32,
    /// The resolved option: true when `None` was given.
    pub visible_only: bool,
    /// The resolved list in emission order; `Language::En` then `Language::Hi` when none was given.
    pub languages: Vec<Language>,
    /// The first year the table covers, inclusive.
    pub start_year: i32,
    /// The last year the table covers, inclusive.
    pub end_year: i32,
    /// The text given in the build options; empty when none was.
    pub generated_at: String,
    /// The explanatory note: the caller's, or the default text describing the visibility and sutak
    /// rules.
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

/// An eclipses table: what `Session::build_eclipses_table` returns, and the shape of its file.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct EclipsesFile {
    /// What the table was built for; `_meta` in the file.
    pub meta: EclipseTableMeta,
    /// The days with an eclipse, by year, ascending by date. A year without one is there and empty.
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
