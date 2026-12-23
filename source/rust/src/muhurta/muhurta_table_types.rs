use std::collections::BTreeMap;

use crate::calendar::festivals_table_types::read_format;
use crate::calendar::table_file::{read_years, to_file};
use crate::json_reader::{parse, At, Read};
use crate::json_writer::json_object;
use crate::types::{string_enum, PanchangError, Text};

string_enum! {
    /// What a factor of a muhurta score looks at.
    pub enum MuhurtaAxis {
        /// A tithi list match; the factor carries the tithi index.
        Tithi = "tithi",
        /// A nakshatra list match; the factor carries the index.
        Nakshatra = "nakshatra",
        /// A vara list match; the factor carries the vara index.
        Vara = "vara",
        /// Carries only the Bhadra penalty (code bhadra, delta -15).
        Karana = "karana",
        /// A yoga list match; the factor carries the yoga index.
        Yoga = "yoga",
        /// A day-level special yoga: +5 for Amrit Siddhi, Sarvartha Siddhi, Ravi Pushya or Guru
        /// Pushya, -10 for Jwalamukhi.
        SpecialYoga = "specialYoga",
        /// A vara and tithi combination yoga, code vara_tithi_ followed by the `VaraTithiYogaType`.
        VaraTithiYoga = "varaTithiYoga",
        /// The day was zeroed.
        Exclusion = "exclusion",
    }
}

/// The localizable form of `MuhurtaScore`'s reasons.
#[derive(Clone, Debug, PartialEq, Eq, Hash)]
#[non_exhaustive]
pub struct MuhurtaFactor {
    /// The factor: auspicious_ or inauspicious_ plus tithi, nakshatra, vara or yoga; vara_tithi_
    /// plus the yoga type; bhadra; a special yoga type; or an exclusion code.
    pub code: Text,
    /// What the factor looks at.
    pub axis: MuhurtaAxis,
    /// The index of the tithi, nakshatra, vara or yoga that matched; `None`, and no key in JSON,
    /// for every other axis.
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

/// One scored day of a `MuhurtaFile` as the muhurta table readers of the panchang package return
/// it: a `PackedMuhurtaTableDay` with its factor indices resolved against the file's dict.
#[derive(Clone, Debug, PartialEq, Eq)]
#[non_exhaustive]
pub struct MuhurtaTableDay {
    /// ISO `YYYY-MM-DD` in the table's reference time zone.
    pub date: String,
    /// 0..100.
    pub score: i32,
    /// True when the packed p flag is 1.
    pub passes: bool,
    /// Every input to the score, in the order applied.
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
#[non_exhaustive]
pub struct PackedMuhurtaTableDay {
    /// The local calendar date, YYYY-MM-DD, at the table's `timezone_offset_minutes`.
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

/// Describes how a `MuhurtaFile` was built.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct MuhurtaTableMeta {
    /// Always 2.
    pub format: i32,
    /// The rule's `occasion`.
    pub occasion: Text,
    /// The label given at build time, empty if none.
    pub reference_location: String,
    /// The scored location's latitude in degrees.
    pub latitude: f64,
    /// The scored location's longitude in degrees.
    pub longitude: f64,
    /// Minutes east of UTC that every date and year boundary goes by.
    pub timezone_offset_minutes: i32,
    /// The `AyanamsaType` used, after the `AyanamsaType::Lahiri` default.
    pub ayanamsa: Text,
    /// The `MasaSystem` used, after the `MasaSystem::Purnimanta` default.
    pub masa_system: Text,
    /// The first year stored, inclusive.
    pub start_year: i32,
    /// The last year stored, inclusive.
    pub end_year: i32,
    /// When false, only days that pass the rule are stored.
    pub include_failures: bool,
    /// The text given in the build options; empty when none was.
    pub generated_at: String,
    /// The caller's note, or the library's standard text.
    pub note: Text,
    /// The rule's name; `None`, and no key in the file, when it has none.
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

/// A muhurta table for one rule at one place: what `Session::build_muhurta_table` returns, and the
/// shape of its file.
#[derive(Clone, Debug, PartialEq)]
#[non_exhaustive]
pub struct MuhurtaFile {
    /// What the table was built for; `_meta` in the file.
    pub meta: MuhurtaTableMeta,
    /// The factors that the days index; `_dict` in the file.
    pub dict: Vec<MuhurtaFactor>,
    /// Maps each calendar year as a decimal string (2026) to its days in ascending date order.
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
