//! `JSON.stringify`, compact or with an indent of two spaces. No TypeScript counterpart.
//!
//! The caller names each value in turn, so what `JSON.stringify` decides from the object is the
//! caller's here: the order of the keys, and leaving out a key whose value is `undefined`. An object
//! in JavaScript puts keys that are whole numbers first, in rising order, wherever they were added.

use crate::jsnum;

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
