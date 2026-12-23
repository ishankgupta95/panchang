//! JavaScript's number semantics, where Rust's own differ. No TypeScript counterpart: there these
//! are the language.
//!
//! `x % y` is not here: on `f64` it is JavaScript's, sign of zero included, and the test holds it to
//! that.

/// `Math.round`: a tie goes towards positive infinity, also below zero, where `f64::round` goes away
/// from zero. The sign is the argument's, so -0.2 gives -0.
pub fn round(x: f64) -> f64 {
    let f = x.floor();
    if x - f < 0.5 {
        f
    } else {
        (f + 1.0).copysign(x)
    }
}

/// `String(x)`: the shortest digits that read back as `x`, as a plain decimal from 1e-6 up to 1e21
/// and with an exponent outside. Rust's `{}` never writes an exponent, and see `even_on_a_tie`.
pub fn to_text(x: f64) -> String {
    if x.is_nan() {
        return "NaN".to_string();
    }
    if x == 0.0 {
        return "0".to_string();
    }
    let sign = if x < 0.0 { "-" } else { "" };
    if x.is_infinite() {
        return format!("{sign}Infinity");
    }
    let scientific = format!("{:e}", x.abs());
    let (mantissa, exponent) = scientific.split_once('e').expect("{:e} writes an e");
    let exponent: i32 = exponent.parse().expect("{:e} writes a whole exponent");
    // The value is 0.digits * 10^point.
    let point = exponent + 1;
    let digits = even_on_a_tie(x.abs(), mantissa.replace('.', ""), point);
    let count = digits.len() as i32;
    if (count..=21).contains(&point) {
        return format!("{sign}{digits}{}", "0".repeat((point - count) as usize));
    }
    if (1..=21).contains(&point) {
        let (whole, fraction) = digits.split_at(point as usize);
        return format!("{sign}{whole}.{fraction}");
    }
    if (-5..=0).contains(&point) {
        return format!("{sign}0.{}{digits}", "0".repeat(-point as usize));
    }
    let (first, rest) = digits.split_at(1);
    let dot = if rest.is_empty() { "" } else { "." };
    format!("{sign}{first}{dot}{rest}e{exponent:+}")
}

/// Halfway between two shortest texts JavaScript takes the one with an even last digit, and Rust the
/// upper one: 2072852477396497.25 is `2072852477396497.2` in JavaScript.
fn even_on_a_tie(x: f64, digits: String, point: i32) -> String {
    let decimals = digits.len() as i32 - point;
    let odd = digits.ends_with(['1', '3', '5', '7', '9']);
    // An odd multiple of 2^-n has exactly n decimals, the last one a 5. So x is halfway when it has one
    // decimal more than the text.
    let bits = x.to_bits();
    let binary_places = 1075 - (bits >> 52).max(1) as i32 - bits.trailing_zeros().min(52) as i32;
    if !odd || decimals < 1 || binary_places != decimals + 1 {
        return digits;
    }
    let exact = format!("{x:.*}", binary_places as usize);
    let below = exact.as_bytes()[exact.len() - 2];
    let mut other = digits.clone().into_bytes();
    if let Some(last) = other.last_mut() {
        // No carry: a 9 going up would have had a shorter text.
        *last = if *last == below { below + 1 } else { below };
    }
    let other = String::from_utf8_lossy(&other).into_owned();
    // Below a power of two doubles are twice as dense, so the lower one can be another double's text:
    // 2^-24 is 5.960464477539063e-8.
    if format!("0.{other}e{point}").parse() == Ok(x) {
        other
    } else {
        digits
    }
}

/// `x.toFixed(digits)`: the exact value of `x` rounded to `digits` places, an exact tie going to the
/// larger magnitude, where `{:.n}` rounds it to even. From 1e21 up it is `String(x)`.
pub fn to_fixed(x: f64, digits: usize) -> String {
    if x.is_nan() || x.abs() >= 1e21 {
        return to_text(x);
    }
    let sign = if x < 0.0 { "-" } else { "" };
    // No double has more than 1074 decimals, so this is the exact value.
    let exact = format!("{:.1100}", x.abs());
    let point = exact.find('.').expect("{:.1100} writes a point");
    let kept = point + 1 + digits;
    let round_up = exact.as_bytes()[kept] >= b'5';
    let mut text = exact.into_bytes();
    text.truncate(if digits == 0 { point } else { kept });
    if round_up {
        let mut i = text.len();
        loop {
            if i == 0 {
                text.insert(0, b'1');
                break;
            }
            i -= 1;
            match text[i] {
                b'.' => {}
                b'9' => text[i] = b'0',
                _ => {
                    text[i] += 1;
                    break;
                }
            }
        }
    }
    format!("{sign}{}", String::from_utf8_lossy(&text))
}

/// `new Date(t).getTime()`: a fraction is cut off towards zero. `None` is an invalid date, NaN and
/// anything past 8.64e15 ms from 1970, which `t as i64` would turn into a valid instant.
pub fn time_clip(t: f64) -> Option<i64> {
    if t.abs() <= 8.64e15 {
        Some(t as i64)
    } else {
        None
    }
}

/// Whether a `Date` holds the instant. In the TypeScript arithmetic on one it does not hold is NaN.
pub fn is_date(ms: i64) -> bool {
    time_clip(ms as f64).is_some()
}

/// What the UTC accessors of a `Date` give, index bases included.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct UtcFields {
    pub full_year: i64,
    /// 0 = January.
    pub month: i64,
    /// 1 to 31.
    pub date: i64,
    pub hours: i64,
    pub minutes: i64,
    pub seconds: i64,
    pub milliseconds: i64,
    /// 0 = Sunday.
    pub day: i64,
}

pub fn utc_fields(ms: i64) -> UtcFields {
    let days = ms.div_euclid(86_400_000);
    let time = ms.rem_euclid(86_400_000);
    // Civil date from a day count, in years that begin in March, so that a leap day comes last.
    let shifted = days + 719_468;
    let era = shifted.div_euclid(146_097);
    let day_of_era = shifted.rem_euclid(146_097);
    let year_of_era =
        (day_of_era - day_of_era / 1460 + day_of_era / 36_524 - day_of_era / 146_096) / 365;
    let day_of_year = day_of_era - (365 * year_of_era + year_of_era / 4 - year_of_era / 100);
    let from_march = (5 * day_of_year + 2) / 153;
    let month = (from_march + 2) % 12;
    UtcFields {
        full_year: year_of_era + era * 400 + i64::from(month < 2),
        month,
        date: day_of_year - (153 * from_march + 2) / 5 + 1,
        hours: time / 3_600_000,
        minutes: time / 60_000 % 60,
        seconds: time / 1000 % 60,
        milliseconds: time % 1000,
        // 1970 began on a Thursday.
        day: (days + 4).rem_euclid(7),
    }
}

/// UTC midnight of a civil date: `month` is 0-based, and a month or a day out of range runs over into
/// its neighbours. `Date.UTC` without its reading of the years 0 to 99, for which see `JsDate::utc`.
pub fn utc_ms(year: i32, month: i32, day: i32) -> i64 {
    let year = i64::from(year) + i64::from(month.div_euclid(12));
    let month = i64::from(month.rem_euclid(12));
    // The inverse of `utc_fields`, in the same years that begin in March.
    let from_march = (month + 10) % 12;
    let year = year - i64::from(month < 2);
    let era = year.div_euclid(400);
    let year_of_era = year.rem_euclid(400);
    let day_of_era =
        365 * year_of_era + year_of_era / 4 - year_of_era / 100 + (153 * from_march + 2) / 5;
    let days = era * 146_097 + day_of_era - 719_468 + i64::from(day) - 1;
    // Far past what a `Date` holds, and far enough from the end of an `i64` to add to.
    days.clamp(-50_000_000_000, 50_000_000_000) * 86_400_000
}

/// `new Date(ms).toISOString()`, for a valid instant. A year outside 0 to 9999 has a sign and six
/// digits.
pub fn iso_string(ms: i64) -> String {
    let t = utc_fields(ms);
    let year = t.full_year;
    let year = if (0..=9999).contains(&year) {
        format!("{year:04}")
    } else {
        format!("{year:+07}")
    };
    format!(
        "{year}-{:02}-{:02}T{:02}:{:02}:{:02}.{:03}Z",
        t.month + 1,
        t.date,
        t.hours,
        t.minutes,
        t.seconds,
        t.milliseconds
    )
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::testing::{bits, javascript_inputs, read_golden, Digest, Sha256};

    /// The golden has one NaN for all.
    fn hex(x: f64) -> String {
        format!("{:016x}", if x.is_nan() { f64::NAN } else { x }.to_bits())
    }

    #[test]
    fn every_edge_is_as_in_javascript() {
        let golden = read_golden("utils/javascript-golden.json");
        let digits = golden.get("fixedDigits").items();
        let divisors = golden.get("divisors").items();
        let numbers = golden.get("numbers").items();
        assert!(numbers.len() > 70);
        for case in numbers {
            let x = bits(case.get("x").str());
            assert_eq!(to_text(x), case.get("text").str(), "text of {x:e}");
            assert_eq!(hex(round(x)), case.get("round").str(), "round of {x:e}");
            for (d, want) in digits.iter().zip(case.get("fixed").items()) {
                let d = d.num() as usize;
                assert_eq!(to_fixed(x, d), want.str(), "{x:e} to {d} places");
            }
            for (y, want) in divisors.iter().zip(case.get("remainder").items()) {
                assert_eq!(hex(x % y.num()), want.str(), "{x:e} % {}", y.num());
            }
            let time = match case.get("time") {
                crate::json::Json::Null => None,
                ms => Some(ms.num() as i64),
            };
            assert_eq!(time_clip(x), time, "date of {x:e}");
        }
    }

    #[test]
    fn every_sweep_is_as_in_javascript() {
        let golden = read_golden("utils/javascript-golden.json");
        let digits = golden.get("fixedDigits").items();
        let divisors = golden.get("divisors").items();
        let sweeps = golden.get("sweeps").entries();
        assert_eq!(sweeps.len(), 6);
        for (name, sweep) in sweeps {
            let samples = sweep.get("samples").num() as usize;
            let inputs = javascript_inputs(name, samples);
            assert_eq!(inputs.len(), samples, "{name}");
            let (mut input, mut rounded, mut remainder) =
                (Digest::new(), Digest::new(), Digest::new());
            let (mut text, mut fixed) = (Sha256::default(), Sha256::default());
            for (i, &x) in inputs.iter().enumerate() {
                input.push(x);
                rounded.push(round(x));
                remainder.push(x % divisors[i % divisors.len()].num());
                text.update(format!("{}\n", to_text(x)).as_bytes());
                if (i as f64) < sweep.get("fixedSamples").num() {
                    let d = digits[i % digits.len()].num() as usize;
                    fixed.update(format!("{}\n", to_fixed(x, d)).as_bytes());
                }
            }
            assert_eq!(input.hex(), sweep.get("input").str(), "{name}: input");
            assert_eq!(text.hex(), sweep.get("text").str(), "{name}: text");
            assert_eq!(rounded.hex(), sweep.get("round").str(), "{name}: round");
            assert_eq!(fixed.hex(), sweep.get("fixed").str(), "{name}: toFixed");
            assert_eq!(
                remainder.hex(),
                sweep.get("remainder").str(),
                "{name}: remainder"
            );
        }
    }

    #[test]
    fn instants_are_written_as_in_javascript() {
        let golden = read_golden("types/jsdate-golden.json");
        let instants = golden.get("instants").items();
        assert!(instants.len() > 400);
        for instant in instants {
            let ms = instant.get("ms").num() as i64;
            assert_eq!(iso_string(ms), instant.get("iso").str());
        }
    }
}
