//! `JSON.stringify`, compact or with an indent of two spaces. No TypeScript counterpart.
//!
//! The caller names each value in turn, so what `JSON.stringify` decides from the object is the
//! caller's here: the order of the keys, and leaving out a key whose value is `undefined`. An object
//! in JavaScript puts keys that are whole numbers first, in rising order, wherever they were added.

use std::borrow::Cow;
use std::collections::BTreeMap;

use crate::jsnum;

/// A value that knows its JSON: every result, a list or a map of them, and what they are made of.
pub trait WriteJson {
    /// For [`to_json`].
    #[doc(hidden)]
    fn write_json(&self, out: &mut JsonWriter);
}

/// The JSON of a result on one line, the same text the TypeScript package gives.
///
/// An instant is ISO 8601 in UTC, a `None` is null except in the fields that say they have no key then, and a
/// number that is not finite is null.
///
/// ```
/// use panchang::types::*;
///
/// let window = panchang::godhuli_muhurta(JsDate::from_ms(0))?;
/// let json = r#"{"start":"1969-12-31T23:36:00.000Z","end":"1970-01-01T00:24:00.000Z"}"#;
/// assert_eq!(panchang::to_json(&window), json);
/// # Ok::<(), PanchangError>(())
/// ```
pub fn to_json<T: WriteJson + ?Sized>(value: &T) -> String {
    let mut out = JsonWriter::compact();
    value.write_json(&mut out);
    out.finish()
}

/// [`to_json`] with an indent of two spaces, as the table files are written.
pub fn to_json_pretty<T: WriteJson + ?Sized>(value: &T) -> String {
    let mut out = JsonWriter::indented();
    value.write_json(&mut out);
    out.finish()
}

/// A struct's keys in order, and whether each is left out when its value is `None`. For the tests: what
/// is written comes from the same list.
#[allow(dead_code)] // only the tests use it
pub trait JsonObject: WriteJson {
    const KEYS: &'static [(&'static str, bool)];
}

/// The JSON of a struct, key by key, in the order of the object the TypeScript returns.
///
/// `"key": field` is always there, and a `None` is null. `"key"? field` is left out when it is `None`,
/// as `JSON.stringify` leaves out what is `undefined`. A field that is not listed does not compile.
macro_rules! json_object {
    ($type:ident { $($key:literal $mode:tt $field:ident),* $(,)? }) => {
        impl $crate::json_writer::WriteJson for $type {
            fn write_json(&self, out: &mut $crate::json_writer::JsonWriter) {
                let $type { $($field),* } = self;
                out.begin_object();
                $($crate::json_writer::json_object!(@write $mode out, $key, $field);)*
                out.end_object();
            }
        }
        impl $crate::json_writer::JsonObject for $type {
            const KEYS: &'static [(&'static str, bool)] =
                &[$(($key, $crate::json_writer::json_object!(@optional $mode))),*];
        }
        #[cfg(feature = "serde")]
        impl serde::Serialize for $type {
            fn serialize<S: serde::Serializer>(&self, to: S) -> Result<S::Ok, S::Error> {
                use serde::ser::SerializeStruct;
                let $type { $($field),* } = self;
                let count = 0 $(+ $crate::json_writer::json_object!(@count $mode $field))*;
                let mut out = to.serialize_struct(stringify!($type), count)?;
                $($crate::json_writer::json_object!(@serialize $mode out, $key, $field);)*
                out.end()
            }
        }
    };
    (@count : $field:ident) => { 1 };
    (@count ? $field:ident) => { usize::from($field.is_some()) };
    (@serialize : $out:ident, $key:literal, $field:ident) => {
        $out.serialize_field($key, $field)?;
    };
    (@serialize ? $out:ident, $key:literal, $field:ident) => {
        match $field {
            Some(value) => $out.serialize_field($key, value)?,
            None => $out.skip_field($key)?,
        }
    };
    (@write : $out:ident, $key:literal, $field:ident) => {
        $out.key($key);
        $crate::json_writer::WriteJson::write_json($field, $out);
    };
    (@write ? $out:ident, $key:literal, $field:ident) => {
        if let Some(value) = $field {
            $out.key($key);
            $crate::json_writer::WriteJson::write_json(value, $out);
        }
    };
    (@optional :) => { false };
    (@optional ?) => { true };
}
pub(crate) use json_object;

impl WriteJson for bool {
    fn write_json(&self, out: &mut JsonWriter) {
        out.boolean(*self);
    }
}

impl WriteJson for i32 {
    fn write_json(&self, out: &mut JsonWriter) {
        out.number(f64::from(*self));
    }
}

/// Exact up to 2^53, far past any instant.
impl WriteJson for i64 {
    fn write_json(&self, out: &mut JsonWriter) {
        out.number(*self as f64);
    }
}

impl WriteJson for f64 {
    fn write_json(&self, out: &mut JsonWriter) {
        out.number(*self);
    }
}

impl WriteJson for str {
    fn write_json(&self, out: &mut JsonWriter) {
        out.string(self);
    }
}

impl WriteJson for &str {
    fn write_json(&self, out: &mut JsonWriter) {
        out.string(self);
    }
}

impl WriteJson for String {
    fn write_json(&self, out: &mut JsonWriter) {
        out.string(self);
    }
}

impl WriteJson for Cow<'_, str> {
    fn write_json(&self, out: &mut JsonWriter) {
        out.string(self);
    }
}

/// `None` is null. A key that is left out instead says so in `json_object!`.
impl<T: WriteJson> WriteJson for Option<T> {
    fn write_json(&self, out: &mut JsonWriter) {
        match self {
            Some(value) => value.write_json(out),
            None => out.null(),
        }
    }
}

impl<T: WriteJson> WriteJson for [T] {
    fn write_json(&self, out: &mut JsonWriter) {
        out.begin_array();
        for item in self {
            item.write_json(out);
        }
        out.end_array();
    }
}

impl<T: WriteJson, const N: usize> WriteJson for [T; N] {
    fn write_json(&self, out: &mut JsonWriter) {
        self.as_slice().write_json(out);
    }
}

impl<T: WriteJson> WriteJson for Vec<T> {
    fn write_json(&self, out: &mut JsonWriter) {
        self.as_slice().write_json(out);
    }
}

/// What the keys of a `Record` can be.
pub trait JsonKey {
    fn write_key(&self, out: &mut JsonWriter);
}

/// JavaScript, too, gives keys that are whole numbers from the smallest up.
impl JsonKey for i32 {
    fn write_key(&self, out: &mut JsonWriter) {
        out.key(&self.to_string());
    }
}

/// A `Record` whose keys are the members of a union has them in the order of the enum.
impl<K: JsonKey, V: WriteJson> WriteJson for BTreeMap<K, V> {
    fn write_json(&self, out: &mut JsonWriter) {
        out.begin_object();
        for (key, value) in self {
            key.write_key(out);
            value.write_json(out);
        }
        out.end_object();
    }
}

pub struct JsonWriter {
    out: String,
    indented: bool,
    depth: usize,
    /// Nothing has been written yet in the innermost list or object.
    first: bool,
    after_key: bool,
}

impl JsonWriter {
    pub fn compact() -> JsonWriter {
        JsonWriter {
            out: String::new(),
            indented: false,
            depth: 0,
            first: true,
            after_key: false,
        }
    }

    pub fn indented() -> JsonWriter {
        JsonWriter {
            indented: true,
            ..JsonWriter::compact()
        }
    }

    pub fn begin_object(&mut self) {
        self.begin('{');
    }

    pub fn end_object(&mut self) {
        self.end('}');
    }

    pub fn begin_array(&mut self) {
        self.begin('[');
    }

    pub fn end_array(&mut self) {
        self.end(']');
    }

    pub fn key(&mut self, name: &str) {
        self.separate();
        self.quote(name);
        self.out.push_str(if self.indented { ": " } else { ":" });
        self.after_key = true;
    }

    pub fn null(&mut self) {
        self.raw("null");
    }

    pub fn boolean(&mut self, value: bool) {
        self.raw(if value { "true" } else { "false" });
    }

    /// -0 is written as 0, and NaN and the infinities as null.
    pub fn number(&mut self, value: f64) {
        if value.is_finite() {
            self.raw(&jsnum::to_text(value));
        } else {
            self.null();
        }
    }

    pub fn string(&mut self, value: &str) {
        self.separate();
        self.quote(value);
    }

    pub fn finish(self) -> String {
        debug_assert!(self.depth == 0, "a list or an object is still open");
        self.out
    }

    fn begin(&mut self, bracket: char) {
        self.separate();
        self.out.push(bracket);
        self.depth += 1;
        self.first = true;
    }

    fn end(&mut self, bracket: char) {
        self.depth -= 1;
        // An empty one stays on its line.
        if !self.first {
            self.new_line();
        }
        self.out.push(bracket);
        self.first = false;
    }

    fn raw(&mut self, text: &str) {
        self.separate();
        self.out.push_str(text);
    }

    /// The comma and the new line before an item or a key. The value after a key has neither.
    fn separate(&mut self) {
        if !self.after_key && self.depth > 0 {
            if !self.first {
                self.out.push(',');
            }
            self.new_line();
        }
        self.after_key = false;
        self.first = false;
    }

    fn new_line(&mut self) {
        if self.indented {
            self.out.push('\n');
            self.out.push_str(&"  ".repeat(self.depth));
        }
    }

    /// Only what JSON requires is escaped. JavaScript also escapes half of a surrogate pair, which a
    /// Rust string cannot hold.
    fn quote(&mut self, text: &str) {
        self.out.push('"');
        for c in text.chars() {
            match c {
                '"' => self.out.push_str("\\\""),
                '\\' => self.out.push_str("\\\\"),
                '\u{8}' => self.out.push_str("\\b"),
                '\u{c}' => self.out.push_str("\\f"),
                '\n' => self.out.push_str("\\n"),
                '\r' => self.out.push_str("\\r"),
                '\t' => self.out.push_str("\\t"),
                '\0'..='\u{1f}' => self.out.push_str(&format!("\\u{:04x}", u32::from(c))),
                _ => self.out.push(c),
            }
        }
        self.out.push('"');
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::json::Json;
    use crate::testing::read_golden;

    fn write(value: &Json, to: &mut JsonWriter) {
        match value {
            Json::Null => to.null(),
            Json::Bool(b) => to.boolean(*b),
            Json::Number(n) => to.number(*n),
            Json::String(s) => to.string(s),
            Json::Array(items) => {
                to.begin_array();
                for item in items {
                    write(item, to);
                }
                to.end_array();
            }
            Json::Object(entries) => {
                to.begin_object();
                for (key, item) in entries {
                    to.key(key);
                    write(item, to);
                }
                to.end_object();
            }
        }
    }

    fn written(value: &Json, mut to: JsonWriter) -> String {
        write(value, &mut to);
        to.finish()
    }

    #[test]
    fn every_document_is_as_in_javascript() {
        let golden = read_golden("utils/javascript-golden.json");
        let documents = golden.get("documents").items();
        assert!(documents.len() > 10);
        for document in documents {
            let value = document.get("value");
            let compact = written(value, JsonWriter::compact());
            assert_eq!(compact, document.get("compact").str());
            let indented = written(value, JsonWriter::indented());
            assert_eq!(indented, document.get("indented").str());
        }
    }

    #[test]
    fn every_number_and_string_is_as_in_javascript() {
        let golden = read_golden("utils/javascript-golden.json");
        for case in golden.get("numbers").items() {
            let bits = case.get("x").str();
            let x = f64::from_bits(u64::from_str_radix(bits, 16).unwrap());
            let text = written(&Json::Number(x), JsonWriter::compact());
            assert_eq!(text, case.get("json").str(), "{bits}");
        }
        let mut halves = 0;
        for case in golden.get("strings").items() {
            let units = case.get("units").items();
            let units: Vec<u16> = units.iter().map(|u| u.num() as u16).collect();
            match String::from_utf16(&units) {
                Ok(s) => assert_eq!(
                    written(&Json::String(s), JsonWriter::compact()),
                    case.get("json").str()
                ),
                Err(_) => halves += 1,
            }
        }
        assert_eq!(
            halves, 4,
            "strings with half of a surrogate pair, which Rust cannot hold"
        );
    }

    /// A whole file, read and written again.
    #[test]
    fn a_whole_golden_is_written_back() {
        let path =
            crate::testing::repo_root().join("testdata/goldens/utils/javascript-golden.json");
        let text = std::fs::read_to_string(path).unwrap();
        let value = Json::parse(&text).unwrap();
        assert_eq!(written(&value, JsonWriter::indented()) + "\n", text);
    }
}
