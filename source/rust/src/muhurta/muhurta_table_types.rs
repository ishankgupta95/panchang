use std::collections::BTreeMap;

use crate::calendar::festivals_table_types::read_format;
use crate::calendar::table_file::{read_years, to_file};
use crate::json_reader::{parse, At, Read};
use crate::json_writer::json_object;
use crate::types::{string_enum, PanchangError, Text};

string_enum! {
    pub enum MuhurtaAxis {
        Tithi = "tithi",
        Nakshatra = "nakshatra",
        Vara = "vara",
        Karana = "karana",
        Yoga = "yoga",
        SpecialYoga = "specialYoga",
        VaraTithiYoga = "varaTithiYoga",
        /// The day was zeroed.
        Exclusion = "exclusion",
    }
}

/// The localizable form of `MuhurtaScore`'s reasons.
#[derive(Clone, Debug, PartialEq, Eq, Hash)]
pub struct MuhurtaFactor {
    pub code: Text,
    pub axis: MuhurtaAxis,
    pub index: Option<i32>,
    /// Points contributed; 0 for a hard exclusion.
    pub delta: i32,
}

json_object!(MuhurtaFactor {
    "code": code,
    "axis": axis,
    "index"? index,
    "delta": delta,
});

impl MuhurtaFactor {
    fn read(at: &At<'_>) -> Read<MuhurtaFactor> {
        Ok(MuhurtaFactor {
            code: at.field("code")?.text()?.into(),
            axis: at.field("axis")?.member(MuhurtaAxis::ALL)?,
            index: at.optional("index")?.map(|at| at.whole()).transpose()?,
            delta: at.field("delta")?.whole()?,
        })
    }
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct MuhurtaTableDay {
    /// ISO `YYYY-MM-DD` in the table's reference time zone.
    pub date: String,
    /// 0..100.
    pub score: i32,
    pub passes: bool,
    pub factors: Vec<MuhurtaFactor>,
}

json_object!(MuhurtaTableDay {
    "date": date,
    "score": score,
    "passes": passes,
    "factors": factors,
});

/// A scored day as it sits in the emitted JSON: factors interned, keys terse.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct PackedMuhurtaTableDay {
    pub date: String,
    /// Score, 0..100.
    pub s: i32,
    /// 1 = passes, else 0.
    pub p: i32,
    /// Indices into the dictionary.
    pub f: Vec<i32>,
}

json_object!(PackedMuhurtaTableDay {
    "date": date,
    "s": s,
    "p": p,
    "f": f,
});

impl PackedMuhurtaTableDay {
    fn read(at: &At<'_>) -> Read<PackedMuhurtaTableDay> {
        let passes = at.field("p")?;
        Ok(PackedMuhurtaTableDay {
            date: at.field("date")?.date()?,
            s: at.field("s")?.whole()?,
            p: match passes.whole()? {
                p @ 0..=1 => p,
                _ => return passes.fail("0 or 1"),
            },
            f: at.field("f")?.list(|at| at.whole())?,
        })
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct MuhurtaTableMeta {
    /// Always 2.
    pub format: i32,
    pub occasion: Text,
    pub reference_location: String,
    pub latitude: f64,
    pub longitude: f64,
    pub timezone_offset_minutes: i32,
    pub ayanamsa: Text,
    pub masa_system: Text,
    pub start_year: i32,
    pub end_year: i32,
    /// When false, only days that pass the rule are stored.
    pub include_failures: bool,
    pub generated_at: String,
    pub note: Text,
    pub occasion_name: Option<Text>,
}

// The builder adds the name of the occasion last, wherever the TypeScript's interface has it.
json_object!(MuhurtaTableMeta {
    "format": format,
    "occasion": occasion,
    "referenceLocation": reference_location,
    "latitude": latitude,
    "longitude": longitude,
    "timezoneOffsetMinutes": timezone_offset_minutes,
    "ayanamsa": ayanamsa,
    "masaSystem": masa_system,
    "startYear": start_year,
    "endYear": end_year,
    "includeFailures": include_failures,
    "generatedAt": generated_at,
    "note": note,
    "occasionName"? occasion_name,
});

impl MuhurtaTableMeta {
    fn read(at: &At<'_>) -> Read<MuhurtaTableMeta> {
        let name = at.optional("occasionName")?;
        at.field("format")?;
        Ok(MuhurtaTableMeta {
            format: read_format(at)?.unwrap_or(2),
            occasion: at.field("occasion")?.text()?.into(),
            reference_location: at.field("referenceLocation")?.text()?,
            latitude: at.field("latitude")?.number()?,
            longitude: at.field("longitude")?.number()?,
            timezone_offset_minutes: at.field("timezoneOffsetMinutes")?.whole()?,
            ayanamsa: at.field("ayanamsa")?.text()?.into(),
            masa_system: at.field("masaSystem")?.text()?.into(),
            start_year: at.field("startYear")?.whole()?,
            end_year: at.field("endYear")?.whole()?,
            include_failures: at.field("includeFailures")?.boolean()?,
            generated_at: at.field("generatedAt")?.text()?,
            note: at.field("note")?.text()?.into(),
            occasion_name: name.map(|at| at.text()).transpose()?.map(Text::from),
        })
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct MuhurtaFile {
    pub meta: MuhurtaTableMeta,
    pub dict: Vec<MuhurtaFactor>,
    pub years: BTreeMap<i32, Vec<PackedMuhurtaTableDay>>,
}

json_object!(MuhurtaFile {
    "_meta": meta,
    "_dict": dict,
    "years": years,
});

impl MuhurtaFile {
    /// Reads the text of a file. What is not such a table gives `INVALID_INPUT`, which names the place;
    /// keys that are not known are passed over.
    pub fn from_json(text: &str) -> Result<MuhurtaFile, PanchangError> {
        let json = parse(text)?;
        let at = At::root(&json);
        Ok(MuhurtaFile {
            meta: MuhurtaTableMeta::read(&at.field("_meta")?)?,
            dict: at.field("_dict")?.list(MuhurtaFactor::read)?,
            years: read_years(&at, PackedMuhurtaTableDay::read)?,
        })
    }

    /// The text of the file: JSON with an indent of two spaces, and a new line at the end.
    pub fn to_json(&self) -> String {
        to_file(self)
    }
}
