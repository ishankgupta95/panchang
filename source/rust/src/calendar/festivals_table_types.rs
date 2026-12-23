use std::collections::BTreeMap;

use super::table_file::{read_languages, read_years, to_file, Years};
use crate::json_reader::{parse, At, Read};
use crate::json_writer::{json_object, JsonWriter, WriteJson};
use crate::types::{FestivalType, JsDate, Language, PanchangError, Text};

/// A text in each language of a table, in the order the languages were asked for.
#[derive(Clone, Debug, Default, PartialEq, Eq, Hash)]
pub struct LocalizedString(Vec<(Language, Text)>);

impl LocalizedString {
    pub fn new() -> LocalizedString {
        LocalizedString::default()
    }

    /// Adds a language, or replaces its text where it stands.
    pub fn set(&mut self, language: Language, text: impl Into<Text>) {
        let text = text.into();
        match self.0.iter_mut().find(|(known, _)| *known == language) {
            Some(entry) => entry.1 = text,
            None => self.0.push((language, text)),
        }
    }

    pub fn get(&self, language: Language) -> Option<&str> {
        let found = self.0.iter().find(|(known, _)| *known == language);
        found.map(|(_, text)| text.as_ref())
    }

    /// In the order of the file.
    pub fn iter(&self) -> impl Iterator<Item = (Language, &str)> {
        self.0
            .iter()
            .map(|(language, text)| (*language, text.as_ref()))
    }

    pub fn is_empty(&self) -> bool {
        self.0.is_empty()
    }

    /// The text in a language, else in the first there is, else nothing.
    pub(crate) fn pick(&self, language: Language) -> Text {
        let found = self.0.iter().find(|(known, _)| *known == language);
        { found.or(self.0.first()) }.map_or(Text::Borrowed(""), |(_, text)| text.clone())
    }

    pub(crate) fn read(at: &At<'_>) -> Read<LocalizedString> {
        let entries = at.entries(|key, at| {
            let Some(language) = Language::ALL.iter().find(|l| l.as_str() == key) else {
                return at.fail("under a language, en or hi");
            };
            Ok((*language, Text::from(at.text()?)))
        })?;
        Ok(LocalizedString(entries))
    }
}

impl WriteJson for LocalizedString {
    fn write_json(&self, out: &mut JsonWriter) {
        out.begin_object();
        for (language, text) in self.iter() {
            out.key(language.as_str());
            out.string(text);
        }
        out.end_object();
    }
}

/// The date a table is asked for: as its files spell it, `YYYY-MM-DD`, or as an instant, whose date is
/// that of the table's own offset.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum TableDate<'a> {
    Text(&'a str),
    Instant(JsDate),
}

impl<'a> From<&'a str> for TableDate<'a> {
    fn from(text: &'a str) -> TableDate<'a> {
        TableDate::Text(text)
    }
}

impl From<JsDate> for TableDate<'_> {
    fn from(date: JsDate) -> Self {
        TableDate::Instant(date)
    }
}

/// The first and the last year of a table.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct TableYearRange {
    pub start: i32,
    pub end: i32,
}

json_object!(TableYearRange {
    "start": start,
    "end": end,
});

/// Deduplicated across the whole table.
#[derive(Clone, Debug, PartialEq, Eq, Hash)]
pub struct FestivalDictEntry {
    pub key: Text,
    pub r#type: FestivalType,
    pub name: LocalizedString,
    pub description: Option<LocalizedString>,
}

json_object!(FestivalDictEntry {
    "key": key,
    "type": r#type,
    "name": name,
    "description"? description,
});

impl FestivalDictEntry {
    fn read(at: &At<'_>) -> Read<FestivalDictEntry> {
        Ok(FestivalDictEntry {
            key: at.field("key")?.text()?.into(),
            r#type: at.field("type")?.member(FestivalType::ALL)?,
            name: LocalizedString::read(&at.field("name")?)?,
            description: read_description(at)?,
        })
    }
}

/// The `description` of an entry, which not every one has.
pub(super) fn read_description(at: &At<'_>) -> Read<Option<LocalizedString>> {
    let description = at.optional("description")?;
    description.map(|at| LocalizedString::read(&at)).transpose()
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct FestivalTableEntry {
    /// Empty in a table of the first format, which has none.
    pub key: Text,
    pub name: Text,
    pub r#type: FestivalType,
    pub description: Option<Text>,
}

json_object!(FestivalTableEntry {
    "key": key,
    "name": name,
    "type": r#type,
    "description"? description,
});

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct FestivalTableDay {
    /// ISO `YYYY-MM-DD` in the table's reference time zone.
    pub date: String,
    pub festivals: Vec<FestivalTableEntry>,
}

json_object!(FestivalTableDay {
    "date": date,
    "festivals": festivals,
});

/// A day as it sits in the emitted JSON: indices into the dictionary.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct PackedFestivalTableDay {
    pub date: String,
    pub festivals: Vec<i32>,
}

json_object!(PackedFestivalTableDay {
    "date": date,
    "festivals": festivals,
});

impl PackedFestivalTableDay {
    fn read(at: &At<'_>) -> Read<PackedFestivalTableDay> {
        Ok(PackedFestivalTableDay {
            date: at.field("date")?.date()?,
            festivals: at.field("festivals")?.list(|at| at.whole())?,
        })
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct FestivalTableMeta {
    /// 2 is the dictionary-encoded layout; `None` the first one, still read.
    pub format: Option<i32>,
    pub reference_location: String,
    pub latitude: f64,
    pub longitude: f64,
    pub timezone_offset_minutes: i32,
    pub ayanamsa: Text,
    pub masa_system: Text,
    pub region: Text,
    pub languages: Vec<Language>,
    pub start_year: i32,
    pub end_year: i32,
    pub generated_at: String,
    pub note: Text,
}

json_object!(FestivalTableMeta {
    "format"? format,
    "referenceLocation": reference_location,
    "latitude": latitude,
    "longitude": longitude,
    "timezoneOffsetMinutes": timezone_offset_minutes,
    "ayanamsa": ayanamsa,
    "masaSystem": masa_system,
    "region": region,
    "languages": languages,
    "startYear": start_year,
    "endYear": end_year,
    "generatedAt": generated_at,
    "note": note,
});

impl FestivalTableMeta {
    fn read(at: &At<'_>) -> Read<FestivalTableMeta> {
        Ok(FestivalTableMeta {
            format: read_format(at)?,
            reference_location: at.field("referenceLocation")?.text()?,
            latitude: at.field("latitude")?.number()?,
            longitude: at.field("longitude")?.number()?,
            timezone_offset_minutes: at.field("timezoneOffsetMinutes")?.whole()?,
            ayanamsa: at.field("ayanamsa")?.text()?.into(),
            masa_system: at.field("masaSystem")?.text()?.into(),
            region: at.field("region")?.text()?.into(),
            languages: read_languages(at)?,
            start_year: at.field("startYear")?.whole()?,
            end_year: at.field("endYear")?.whole()?,
            generated_at: at.field("generatedAt")?.text()?,
            note: at.field("note")?.text()?.into(),
        })
    }
}

/// The `format` of a table that can be of the first one, which does not say so.
pub(crate) fn read_format(at: &At<'_>) -> Read<Option<i32>> {
    let Some(format) = at.optional("format")? else {
        return Ok(None);
    };
    match format.whole()? {
        2 => Ok(Some(2)),
        _ => format.fail("2, the only format with a number"),
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct FestivalsFile {
    pub meta: FestivalTableMeta,
    pub dict: Vec<FestivalDictEntry>,
    pub years: BTreeMap<i32, Vec<PackedFestivalTableDay>>,
}

json_object!(FestivalsFile {
    "_meta": meta,
    "_dict": dict,
    "years": years,
});

impl FestivalsFile {
    /// The text of the file: JSON with an indent of two spaces, and a new line at the end.
    pub fn to_json(&self) -> String {
        to_file(self)
    }
}

/// An entry of a table of the first format.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct FestivalTableEntryRaw {
    pub name: LocalizedString,
    pub r#type: FestivalType,
    pub description: Option<LocalizedString>,
}

json_object!(FestivalTableEntryRaw {
    "name": name,
    "type": r#type,
    "description"? description,
});

impl FestivalTableEntryRaw {
    fn read(at: &At<'_>) -> Read<FestivalTableEntryRaw> {
        Ok(FestivalTableEntryRaw {
            name: LocalizedString::read(&at.field("name")?)?,
            r#type: at.field("type")?.member(FestivalType::ALL)?,
            description: read_description(at)?,
        })
    }
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct RawFestivalTableDay {
    pub date: String,
    pub festivals: Vec<FestivalTableEntryRaw>,
}

json_object!(RawFestivalTableDay {
    "date": date,
    "festivals": festivals,
});

impl RawFestivalTableDay {
    fn read(at: &At<'_>) -> Read<RawFestivalTableDay> {
        Ok(RawFestivalTableDay {
            date: at.field("date")?.date()?,
            festivals: at.field("festivals")?.list(FestivalTableEntryRaw::read)?,
        })
    }
}

/// A table of the first format, every text in its place. No builder makes one any longer.
#[derive(Clone, Debug, PartialEq)]
pub struct FestivalsFileV1 {
    pub meta: FestivalTableMeta,
    pub years: BTreeMap<i32, Vec<RawFestivalTableDay>>,
}

json_object!(FestivalsFileV1 {
    "_meta": meta,
    "years": years,
});

/// A table of either format. One with a dictionary is of the second.
#[derive(Clone, Debug, PartialEq)]
pub enum AnyFestivalsFile {
    V2(FestivalsFile),
    V1(FestivalsFileV1),
}

impl AnyFestivalsFile {
    /// Reads the text of a file. What is not such a table gives `INVALID_INPUT`, which names the place;
    /// keys that are not known are passed over.
    pub fn from_json(text: &str) -> Result<AnyFestivalsFile, PanchangError> {
        let json = parse(text)?;
        let at = At::root(&json);
        let meta = FestivalTableMeta::read(&at.field("_meta")?)?;
        if let Some(dict) = at.optional("_dict")?.filter(At::is_list) {
            return Ok(AnyFestivalsFile::V2(FestivalsFile {
                meta,
                dict: dict.list(FestivalDictEntry::read)?,
                years: read_years(&at, PackedFestivalTableDay::read)?,
            }));
        }
        let years: Years<RawFestivalTableDay> = read_years(&at, RawFestivalTableDay::read)?;
        Ok(AnyFestivalsFile::V1(FestivalsFileV1 { meta, years }))
    }

    /// The text of the file: JSON with an indent of two spaces, and a new line at the end.
    pub fn to_json(&self) -> String {
        match self {
            AnyFestivalsFile::V2(file) => to_file(file),
            AnyFestivalsFile::V1(file) => to_file(file),
        }
    }

    pub fn meta(&self) -> &FestivalTableMeta {
        match self {
            AnyFestivalsFile::V2(file) => &file.meta,
            AnyFestivalsFile::V1(file) => &file.meta,
        }
    }
}

impl From<FestivalsFile> for AnyFestivalsFile {
    fn from(file: FestivalsFile) -> AnyFestivalsFile {
        AnyFestivalsFile::V2(file)
    }
}
