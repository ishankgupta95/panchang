//! `JSON.parse` for the table files and the test data. No TypeScript counterpart.

use std::collections::HashMap;
use std::fmt;

/// A JSON value. An object keeps its keys in the order of the text.
#[derive(Clone, Debug, PartialEq)]
pub enum Json {
    Null,
    Bool(bool),
    Number(f64),
    String(String),
    Array(Vec<Json>),
    Object(Vec<(String, Json)>),
}

/// Text that is not JSON, and the byte where that shows.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct JsonError {
    pub at: usize,
    pub message: &'static str,
}

impl fmt::Display for JsonError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(f, "{} at byte {}", self.message, self.at)
    }
}

impl std::error::Error for JsonError {}

impl Json {
    pub fn parse(text: &str) -> Result<Json, JsonError> {
        let mut reader = Reader {
            text,
            at: 0,
            depth: 0,
        };
        reader.space();
        let value = reader.value()?;
        reader.space();
        if reader.at < text.len() {
            return reader.fail("text after the value");
        }
        Ok(value)
    }

    /// The value under a key: `None` when the object has no such key, or this is no object.
    pub fn field(&self, key: &str) -> Option<&Json> {
        match self {
            Json::Object(entries) => entries.iter().find(|(k, _)| k == key).map(|(_, v)| v),
            _ => None,
        }
    }
}

/// Deeper nesting is refused, because it would overflow the stack.
const MAX_DEPTH: usize = 512;

const FEW_KEYS: usize = 32;

struct Reader<'a> {
    text: &'a str,
    at: usize,
    depth: usize,
}

impl Reader<'_> {
    fn fail<T>(&self, message: &'static str) -> Result<T, JsonError> {
        Err(JsonError {
            at: self.at,
            message,
        })
    }

    fn peek(&self) -> Option<u8> {
        self.text.as_bytes().get(self.at).copied()
    }

    fn take(&mut self, byte: u8) -> bool {
        let found = self.peek() == Some(byte);
        self.at += usize::from(found);
        found
    }

    fn space(&mut self) {
        while matches!(self.peek(), Some(b' ' | b'\n' | b'\r' | b'\t')) {
            self.at += 1;
        }
    }

    fn value(&mut self) -> Result<Json, JsonError> {
        match self.peek() {
            Some(b'{') => self.nested(Self::object),
            Some(b'[') => self.nested(Self::array),
            Some(b'"') => Ok(Json::String(self.string()?)),
            Some(b't') => self.word("true", Json::Bool(true)),
            Some(b'f') => self.word("false", Json::Bool(false)),
            Some(b'n') => self.word("null", Json::Null),
            Some(b'-' | b'0'..=b'9') => self.number(),
            _ => self.fail("expected a value"),
        }
    }

    fn nested(
        &mut self,
        read: fn(&mut Self) -> Result<Json, JsonError>,
    ) -> Result<Json, JsonError> {
        if self.depth == MAX_DEPTH {
            return self.fail("nested too deeply");
        }
        self.depth += 1;
        self.at += 1;
        self.space();
        let value = read(self);
        self.depth -= 1;
        value
    }

    fn word(&mut self, word: &str, value: Json) -> Result<Json, JsonError> {
        if !self.text[self.at..].starts_with(word) {
            return self.fail("expected a value");
        }
        self.at += word.len();
        Ok(value)
    }

    fn object(&mut self) -> Result<Json, JsonError> {
        let mut entries: Vec<(String, Json)> = Vec::new();
        // Where each key is, once there are so many that looking through them is slow.
        let mut places: HashMap<String, usize> = HashMap::new();
        if self.take(b'}') {
            return Ok(Json::Object(entries));
        }
        loop {
            if self.peek() != Some(b'"') {
                return self.fail("expected a key");
            }
            let key = self.string()?;
            self.space();
            if !self.take(b':') {
                return self.fail("expected a colon");
            }
            self.space();
            let value = self.value()?;
            // A repeated key keeps its first place and takes the last value, as in JavaScript.
            let place = if entries.len() < FEW_KEYS {
                entries.iter().position(|(k, _)| *k == key)
            } else {
                if places.is_empty() {
                    let known = entries.iter().enumerate();
                    places.extend(known.map(|(i, (k, _))| (k.clone(), i)));
                }
                places.get(&key).copied()
            };
            match place {
                Some(i) => entries[i].1 = value,
                None => {
                    if !places.is_empty() {
                        places.insert(key.clone(), entries.len());
                    }
                    entries.push((key, value));
                }
            }
            self.space();
            if self.take(b'}') {
                return Ok(Json::Object(entries));
            }
            if !self.take(b',') {
                return self.fail("expected a comma or a closing brace");
            }
            self.space();
        }
    }

    fn array(&mut self) -> Result<Json, JsonError> {
        let mut items = Vec::new();
        if self.take(b']') {
            return Ok(Json::Array(items));
        }
        loop {
            items.push(self.value()?);
            self.space();
            if self.take(b']') {
                return Ok(Json::Array(items));
            }
            if !self.take(b',') {
                return self.fail("expected a comma or a closing bracket");
            }
            self.space();
        }
    }

    fn digits(&mut self) -> bool {
        let start = self.at;
        while matches!(self.peek(), Some(b'0'..=b'9')) {
            self.at += 1;
        }
        self.at > start
    }

    fn number(&mut self) -> Result<Json, JsonError> {
        let start = self.at;
        self.take(b'-');
        let whole = self.take(b'0') || self.digits();
        let fraction = !self.take(b'.') || self.digits();
        let exponent = if self.take(b'e') || self.take(b'E') {
            let _ = self.take(b'+') || self.take(b'-');
            self.digits()
        } else {
            true
        };
        if !(whole && fraction && exponent) {
            return self.fail("expected a digit");
        }
        match self.text[start..self.at].parse() {
            Ok(value) => Ok(Json::Number(value)),
            Err(_) => self.fail("expected a number"),
        }
    }

    fn string(&mut self) -> Result<String, JsonError> {
        self.at += 1;
        let mut out = String::new();
        loop {
            let start = self.at;
            while !matches!(self.peek(), None | Some(b'"' | b'\\' | 0..=0x1f)) {
                self.at += 1;
            }
            out.push_str(&self.text[start..self.at]);
            match self.peek() {
                Some(b'"') => {
                    self.at += 1;
                    return Ok(out);
                }
                Some(b'\\') => {
                    self.at += 1;
                    out.push(self.escape()?);
                }
                _ => return self.fail("a string is not closed"),
            }
        }
    }

    fn escape(&mut self) -> Result<char, JsonError> {
        let byte = self.peek();
        self.at += 1;
        match byte {
            Some(b @ (b'"' | b'\\' | b'/')) => Ok(char::from(b)),
            Some(b'b') => Ok('\u{8}'),
            Some(b'f') => Ok('\u{c}'),
            Some(b'n') => Ok('\n'),
            Some(b'r') => Ok('\r'),
            Some(b't') => Ok('\t'),
            Some(b'u') => {
                let first = self.hex4()?;
                let code = if (0xd800..0xdc00).contains(&first) && self.take(b'\\') {
                    if !self.take(b'u') {
                        return self.fail("half of a surrogate pair");
                    }
                    let second = self.hex4()?;
                    if !(0xdc00..0xe000).contains(&second) {
                        return self.fail("half of a surrogate pair");
                    }
                    0x10000 + ((first - 0xd800) << 10) + (second - 0xdc00)
                } else {
                    first
                };
                // A lone surrogate is a JavaScript string, but not a Rust one.
                match char::from_u32(code) {
                    Some(c) => Ok(c),
                    None => self.fail("half of a surrogate pair"),
                }
            }
            _ => {
                self.at -= 1;
                self.fail("unknown escape")
            }
        }
    }

    fn hex4(&mut self) -> Result<u32, JsonError> {
        let mut code = 0;
        for _ in 0..4 {
            match self.peek().and_then(|b| char::from(b).to_digit(16)) {
                Some(digit) => code = code * 16 + digit,
                None => return self.fail("expected four hexadecimal digits"),
            }
            self.at += 1;
        }
        Ok(code)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reads_every_kind_of_value() {
        let text = r#" {"a": [1, -0, 2.5e-3, 1E+2], "b": null, "c": {"d": true, "e": false}, "a b": "x\n\u0905\ud83d\ude00\/"} "#;
        let json = Json::parse(text).unwrap();
        let Some(Json::Array(a)) = json.field("a") else {
            panic!("no list")
        };
        let bits: Vec<u64> = a
            .iter()
            .map(|v| match v {
                Json::Number(n) => n.to_bits(),
                _ => panic!("not a number"),
            })
            .collect();
        assert_eq!(bits, [1.0f64, -0.0, 0.0025, 100.0].map(f64::to_bits));
        // A null and a missing key are not the same.
        assert_eq!(json.field("b"), Some(&Json::Null));
        assert_eq!(json.field("z"), None);
        assert_eq!(
            json.field("a b"),
            Some(&Json::String("x\nअ😀/".to_string()))
        );
        assert_eq!(
            Json::parse(r#"{"a":1,"b":2,"a":3}"#),
            Json::parse(r#"{"a":3,"b":2}"#)
        );
    }

    #[test]
    fn a_repeated_key_among_many_keeps_its_place_and_the_last_value() {
        let entries: Vec<_> = (0..200).map(|i| format!("\"k{}\":{i}", i % 100)).collect();
        let json = Json::parse(&format!("{{{}}}", entries.join(","))).unwrap();
        let want = (0..100).map(|i| (format!("k{i}"), Json::Number(f64::from(i + 100))));
        assert_eq!(json, Json::Object(want.collect()));
    }

    #[test]
    fn refuses_what_json_parse_refuses() {
        for text in [
            "",
            "{",
            "[1,]",
            "{\"a\":1,}",
            "{a:1}",
            "01",
            "1.",
            ".5",
            "-",
            "1e",
            "+1",
            "NaN",
            "tru",
            "\"a",
            "\"\\x\"",
            "\"\\u12g4\"",
            "\"a\nb\"",
            "1 2",
            "[1 2]",
            "'a'",
        ] {
            assert!(Json::parse(text).is_err(), "{text}");
        }
        assert!(Json::parse(&"[".repeat(100_000)).is_err());
    }
}
