//! Reading a table file into its types: what `JSON.parse` and a cast do in the TypeScript, but checked.
//! No TypeScript counterpart.
//!
//! What does not fit is `INVALID_INPUT`, with the place in the file: a missing field, another type, a
//! fraction where a whole number belongs, a text the type does not know. A key the type does not have
//! is passed over, and a null counts as missing.

use crate::jsnum::utc_ms;
use crate::json::Json;
use crate::types::{JsDate, PanchangError, PanchangErrorCode};

pub type Read<T> = Result<T, PanchangError>;

fn bad(message: String) -> PanchangError {
    PanchangError::new(message, PanchangErrorCode::InvalidInput)
}

/// The text of a file as JSON.
pub fn parse(text: &str) -> Read<Json> {
    // `JSON.parse` does not take the mark that some editors put at the start of a file either.
    Json::parse(text).map_err(|e| bad(format!("Not JSON: {e}")))
}

#[derive(Clone, Copy)]
enum Step<'a> {
    Root,
    Key(&'a str),
    Index(usize),
}

/// A value and where it is in the file. The place is only put into words for an error.
#[derive(Clone, Copy)]
pub struct At<'a> {
    value: &'a Json,
    step: Step<'a>,
    parent: Option<&'a At<'a>>,
}

impl<'a> At<'a> {
    pub fn root(value: &'a Json) -> At<'a> {
        At {
            value,
            step: Step::Root,
            parent: None,
        }
    }

    fn path(&self) -> String {
        let before = self.parent.map_or(String::new(), At::path);
        match self.step {
            Step::Root => "the file".into(),
            Step::Key(key) if self.parent.is_some_and(|p| p.parent.is_none()) => key.into(),
            Step::Key(key) => format!("{before}.{key}"),
            Step::Index(i) => format!("{before}[{i}]"),
        }
    }

    /// The error for a value that is not `wanted`.
    pub fn fail<T>(&self, wanted: &str) -> Read<T> {
        Err(bad(format!(
            "Bad table file: {} must be {wanted}",
            self.path()
        )))
    }

    /// A field, or `None` when it is missing or null.
    pub fn optional(&'a self, key: &'a str) -> Read<Option<At<'a>>> {
        let Json::Object(_) = self.value else {
            return self.fail("an object");
        };
        let value = self.value.field(key).filter(|v| **v != Json::Null);
        Ok(value.map(|value| At {
            value,
            step: Step::Key(key),
            parent: Some(self),
        }))
    }

    pub fn field(&'a self, key: &'a str) -> Read<At<'a>> {
        match self.optional(key)? {
            Some(at) => Ok(at),
            None => At {
                value: &Json::Null,
                step: Step::Key(key),
                parent: Some(self),
            }
            .fail("there"),
        }
    }

    pub fn is_list(&self) -> bool {
        matches!(self.value, Json::Array(_))
    }

    pub fn text(&self) -> Read<String> {
        match self.value {
            Json::String(text) => Ok(text.clone()),
            _ => self.fail("a text"),
        }
    }

    pub fn number(&self) -> Read<f64> {
        match self.value {
            // JSON can say 1e999, which is an infinity in JavaScript too.
            Json::Number(x) if x.is_finite() => Ok(*x),
            _ => self.fail("a number"),
        }
    }

    pub fn whole(&self) -> Read<i32> {
        match self.value {
            Json::Number(x) if f64::from(*x as i32) == *x => Ok(*x as i32),
            _ => self.fail("a whole number"),
        }
    }

    /// An instant as milliseconds, which JavaScript's `Date` must be able to hold.
    pub fn instant(&self) -> Read<i64> {
        match self.value {
            Json::Number(x) if x.trunc() == *x && x.abs() <= 8.64e15 => Ok(*x as i64),
            _ => self.fail("an instant in whole milliseconds"),
        }
    }

    pub fn boolean(&self) -> Read<bool> {
        match self.value {
            Json::Bool(b) => Ok(*b),
            _ => self.fail("true or false"),
        }
    }

    /// The member of an enum with this text.
    pub fn member<T: Copy + AsRef<str>>(&self, all: &[T]) -> Read<T> {
        let found = match self.value {
            Json::String(text) => all.iter().find(|m| m.as_ref() == text),
            _ => None,
        };
        match found {
            Some(member) => Ok(*member),
            None => {
                let texts: Vec<&str> = all.iter().map(AsRef::as_ref).collect();
                self.fail(&format!("one of {}", texts.join(", ")))
            }
        }
    }

    /// A calendar date as `YYYY-MM-DD`.
    pub fn date(&self) -> Read<String> {
        match self.value {
            Json::String(text) if is_date_key(text) => Ok(text.clone()),
            _ => self.fail("a date as YYYY-MM-DD"),
        }
    }

    pub fn list<T>(&self, read: impl Fn(&At<'_>) -> Read<T>) -> Read<Vec<T>> {
        let Json::Array(items) = self.value else {
            return self.fail("a list");
        };
        let at = |(i, value)| At {
            value,
            step: Step::Index(i),
            parent: Some(self),
        };
        { items.iter().enumerate() }
            .map(|item| read(&at(item)))
            .collect()
    }

    /// Every key of an object with its value.
    pub fn entries<K, V>(&self, read: impl Fn(&str, &At<'_>) -> Read<(K, V)>) -> Read<Vec<(K, V)>> {
        let Json::Object(entries) = self.value else {
            return self.fail("an object");
        };
        { entries.iter() }
            .map(|(key, value)| {
                let at = At {
                    value,
                    step: Step::Key(key),
                    parent: Some(self),
                };
                read(key, &at)
            })
            .collect()
    }
}

fn is_date_key(text: &str) -> bool {
    let bytes = text.as_bytes();
    let shape = bytes.len() == 10 && { bytes.iter().enumerate() }.all(|(i, b)| match i {
        4 | 7 => *b == b'-',
        _ => b.is_ascii_digit(),
    });
    if !shape {
        return false;
    }
    let part = |from: usize, to: usize| text[from..to].parse::<i32>().unwrap_or(0);
    let (year, month, day) = (part(0, 4), part(5, 7), part(8, 10));
    // A day the month does not have runs over into the next one.
    let date = JsDate::from_ms(utc_ms(year, month - 1, day));
    date.utc_full_year() == year && date.utc_month() == month - 1 && date.utc_date() == day
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_dates_of_the_calendar_are_dates() {
        for text in ["2025-01-31", "2024-02-29", "0001-01-01", "9999-12-31"] {
            assert!(is_date_key(text), "{text}");
        }
        for text in [
            "2025-02-29",
            "2025-13-01",
            "2025-00-10",
            "2025-01-00",
            "2025-1-01",
            "2025-01-011",
            "2025/01/01",
            "+025-01-01",
            "",
            "२025-01-01",
        ] {
            assert!(!is_date_key(text), "{text}");
        }
    }
}
