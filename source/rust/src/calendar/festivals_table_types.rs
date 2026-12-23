use std::collections::BTreeMap;

use super::table_file::{read_languages, read_years, to_file, Years};
use crate::json_reader::{parse, At, Read};
use crate::json_writer::{json_object, JsonWriter, WriteJson};
use crate::types::{FestivalType, JsDate, Language, PanchangError, Text};

/// A text in each language of a table, in the order the languages were asked for.
#[derive(Clone, Debug, Default, PartialEq, Eq, Hash)]
pub struct LocalizedString(Vec<(Language, Text)>);

impl LocalizedString {
    /// Without a text.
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

    /// The text in this language, if there is one.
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

    /// Whether it has no text at all.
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
#[non_exhaustive]
pub enum TableDate<'a> {
    /// `YYYY-MM-DD`.
    Text(&'a str),
    /// An instant.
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
#[non_exhaustive]
pub struct TableYearRange {
    /// The first year the table covers, inclusive.
    pub start: i32,
    /// The last year the table covers, inclusive.
    pub end: i32,
}

json_object!(TableYearRange {
    "start": start,
    "end": end,
});

/// Deduplicated across the whole table.
#[derive(Clone, Debug, PartialEq, Eq, Hash)]
#[non_exhaustive]
pub struct FestivalDictEntry {
    /// The festival's stable identifier, copied from `FestivalInfo::key`.
    pub key: Text,
    /// The kind of the festival.
    pub r#type: FestivalType,
    /// The festival's name in each language the table was built for.
    pub name: LocalizedString,
    /// `None`, and no key in the file, when the festival has none.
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

/// One festival as the festival table readers of the panchang package return it, from either table
/// layout, with its name and description resolved to a single language.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct FestivalTableEntry {
    /// Empty in a table of the first format, which has none.
    pub key: Text,
    /// The festival's name in the requested language, or in the first language present when the
    /// table lacks it.
    pub name: Text,
    /// The kind of the festival.
    pub r#type: FestivalType,
    /// The entry's description in the requested language, or in the first language present.
    pub description: Option<Text>,
}

json_object!(FestivalTableEntry {
    "key": key,
    "name": name,
    "type": r#type,
    "description"? description,
});

/// One dated row of a festivals table as the festival table readers of the panchang package return
/// it.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct FestivalTableDay {
    /// ISO `YYYY-MM-DD` in the table's reference time zone.
    pub date: String,
    /// The day's entries in table order. A dictionary index outside the table's dict is skipped.
    pub festivals: Vec<FestivalTableEntry>,
}

json_object!(FestivalTableDay {
    "date": date,
    "festivals": festivals,
});

/// A day as it sits in the emitted JSON: indices into the dictionary.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct PackedFestivalTableDay {
    /// The civil date as YYYY-MM-DD at the table's fixed offset
    /// (`FestivalTableMeta::timezone_offset_minutes`).
    pub date: String,
    /// Holds 0-based indices into `FestivalsFile::dict`, in the order the day's festivals were
    /// emitted.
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

/// The _meta block of a festivals table: the inputs `Session::build_festivals_table` was given,
/// recorded so a reader can tell which place, offset, region and years the table applies to.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct FestivalTableMeta {
    /// 2 is the dictionary-encoded layout; `None` the first one, still read.
    pub format: Option<i32>,
    /// The free-text place name given in the build options, copied verbatim; empty when none was
    /// given.
    pub reference_location: String,
    /// The build location's latitude in degrees, north positive, within -90 to 90.
    pub latitude: f64,
    /// The build location's longitude in degrees, east positive, within -180 to 180.
    pub longitude: f64,
    /// The fixed UTC offset in minutes (330 for IST) that every date key in the table was computed
    /// in.
    pub timezone_offset_minutes: i32,
    /// The text of the ayanamsa the festivals were computed with.
    pub ayanamsa: Text,
    /// The text of the month system the festivals were computed with.
    pub masa_system: Text,
    /// The text of the region the table was built for.
    pub region: Text,
    /// The languages every name and description carries, in the order the build options gave them;
    /// en then hi when they gave none.
    pub languages: Vec<Language>,
    /// The first Gregorian year present in years, inclusive.
    pub start_year: i32,
    /// The last Gregorian year present in years, inclusive.
    pub end_year: i32,
    /// The text given in the build options; empty when none was.
    pub generated_at: String,
    /// The free-text note given in the build options, or, when `note` was `None`, the builder's
    /// default text saying eclipses are excluded.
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

/// A festivals table of the second format: every festival once in a dictionary, and days that index
/// it. It is what `Session::build_festivals_table` returns.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct FestivalsFile {
    /// What the table was built for; `_meta` in the file.
    pub meta: FestivalTableMeta,
    /// The festivals that the days index; `_dict` in the file.
    pub dict: Vec<FestivalDictEntry>,
    /// The days with a festival, by year, in date order. A year without one is there and empty.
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
#[non_exhaustive]
pub struct FestivalTableEntryRaw {
    /// The festival's name in each language.
    pub name: LocalizedString,
    /// The kind of the festival.
    pub r#type: FestivalType,
    /// `None`, and no key in the file, when the festival has none.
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

/// One dated row of a v1 (4.x) festivals table, with its entries stored inline rather than as
/// dictionary indices.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct RawFestivalTableDay {
    /// The civil date as YYYY-MM-DD at the table's fixed offset.
    pub date: String,
    /// The day's entries in file order.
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
#[non_exhaustive]
pub struct FestivalsFileV1 {
    /// What the table was built for; `_meta` in the file.
    pub meta: FestivalTableMeta,
    /// The days with a festival, by year.
    pub years: BTreeMap<i32, Vec<RawFestivalTableDay>>,
}

json_object!(FestivalsFileV1 {
    "_meta": meta,
    "years": years,
});

/// A table of either format. One with a dictionary is of the second.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub enum AnyFestivalsFile {
    /// The second format, with a dictionary.
    V2(FestivalsFile),
    /// The first format.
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

    /// What the table was built for.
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
