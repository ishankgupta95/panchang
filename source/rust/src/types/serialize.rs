//! `serde::Serialize` for the results whose JSON is written by hand. The macros have the rest.

use serde::ser::{SerializeMap, SerializeStruct};
use serde::{Serialize, Serializer};

use super::{GandaMulaInfo, JsDate, LocalizedString, PanchakaInfo, UnlocalizedInfo};

impl Serialize for JsDate {
    fn serialize<S: Serializer>(&self, to: S) -> Result<S::Ok, S::Error> {
        to.collect_str(self)
    }
}

impl Serialize for LocalizedString {
    fn serialize<S: Serializer>(&self, to: S) -> Result<S::Ok, S::Error> {
        let mut out = to.serialize_map(Some(self.iter().count()))?;
        for (language, text) in self.iter() {
            out.serialize_entry(&language, text)?;
        }
        out.end()
    }
}

impl<T: Serialize> Serialize for UnlocalizedInfo<T> {
    fn serialize<S: Serializer>(&self, to: S) -> Result<S::Ok, S::Error> {
        let mut out = to.serialize_struct("UnlocalizedInfo", 2)?;
        out.serialize_field("day", &self.day)?;
        out.serialize_field("night", &self.night)?;
        out.end()
    }
}

impl Serialize for GandaMulaInfo {
    fn serialize<S: Serializer>(&self, to: S) -> Result<S::Ok, S::Error> {
        match self {
            GandaMulaInfo::Inactive => {
                let mut out = to.serialize_struct("GandaMulaInfo", 1)?;
                out.serialize_field("active", &false)?;
                out.end()
            }
            GandaMulaInfo::Active {
                nakshatra_name,
                severity,
            } => {
                let mut out = to.serialize_struct("GandaMulaInfo", 3)?;
                out.serialize_field("active", &true)?;
                out.serialize_field("nakshatraName", nakshatra_name)?;
                out.serialize_field("severity", severity)?;
                out.end()
            }
        }
    }
}

impl Serialize for PanchakaInfo {
    fn serialize<S: Serializer>(&self, to: S) -> Result<S::Ok, S::Error> {
        match self {
            PanchakaInfo::Inactive => {
                let mut out = to.serialize_struct("PanchakaInfo", 1)?;
                out.serialize_field("active", &false)?;
                out.end()
            }
            PanchakaInfo::Active {
                r#type,
                name,
                is_dosha,
                onset_vara,
            } => {
                let mut out = to.serialize_struct("PanchakaInfo", 5)?;
                out.serialize_field("active", &true)?;
                out.serialize_field("type", r#type)?;
                out.serialize_field("name", name)?;
                out.serialize_field("isDosha", is_dosha)?;
                out.serialize_field("onsetVara", onset_vara)?;
                out.end()
            }
        }
    }
}
