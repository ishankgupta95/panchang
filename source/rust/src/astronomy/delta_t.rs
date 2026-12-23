//! ΔT = TT − UT, from Espenak & Meeus, *Five Millennium Canon of Solar Eclipses*
//! (NASA/TP-2006-214141), Section 4, whose post-2005 branches Earth has since outrun; measured leap
//! seconds take over wherever they exist.

const DAYS_PER_TROPICAL_YEAR: f64 = 365.24217;

#[allow(dead_code)] // only the tests use it
const J2000_JD: f64 = 2451545.0;

/// 2000-01-01 12:00 UTC.
pub(super) const J2000_MS: i64 = 946_728_000_000;

/// ΔT in seconds for a decimal year (2025.5 = mid-2025); each branch keeps the source's own centering
/// constant.
pub fn delta_t_seconds_for_year(y: f64) -> f64 {
    if y < -500.0 {
        let u = (y - 1820.0) / 100.0;
        return -20.0 + 32.0 * u * u;
    }
    if y < 500.0 {
        let u = y / 100.0;
        return 10583.6 - 1014.41 * u + 33.78311 * (u * u)
            - 5.952053 * (u * u * u)
            - 0.1798452 * (u * u * u * u)
            + 0.022174192 * (u * u * u * u * u)
            + 0.0090316521 * (u * u * u * u * u * u);
    }
    if y < 1600.0 {
        let u = (y - 1000.0) / 100.0;
        return 1574.2 - 556.01 * u + 71.23472 * (u * u) + 0.319781 * (u * u * u)
            - 0.8503463 * (u * u * u * u)
            - 0.005050998 * (u * u * u * u * u)
            + 0.0083572073 * (u * u * u * u * u * u);
    }
    if y < 1700.0 {
        let t = y - 1600.0;
        return 120.0 - 0.9808 * t - 0.01532 * (t * t) + (t * t * t) / 7129.0;
    }
    if y < 1800.0 {
        let t = y - 1700.0;
        return 8.83 + 0.1603 * t - 0.0059285 * (t * t) + 0.00013336 * (t * t * t)
            - (t * t * t * t) / 1174000.0;
    }
    if y < 1860.0 {
        let t = y - 1800.0;
        return 13.72 - 0.332447 * t + 0.0068612 * (t * t) + 0.0041116 * (t * t * t)
            - 0.00037436 * (t * t * t * t)
            + 0.0000121272 * (t * t * t * t * t)
            - 0.0000001699 * (t * t * t * t * t * t)
            + 0.000000000875 * (t * t * t * t * t * t * t);
    }
    if y < 1900.0 {
        let t = y - 1860.0;
        return 7.62 + 0.5737 * t - 0.251754 * (t * t) + 0.01680668 * (t * t * t)
            - 0.0004473624 * (t * t * t * t)
            + (t * t * t * t * t) / 233174.0;
    }
    if y < 1920.0 {
        let t = y - 1900.0;
        return -2.79 + 1.494119 * t - 0.0598939 * (t * t) + 0.0061966 * (t * t * t)
            - 0.000197 * (t * t * t * t);
    }
    if y < 1941.0 {
        let t = y - 1920.0;
        return 21.20 + 0.84493 * t - 0.076100 * (t * t) + 0.0020936 * (t * t * t);
    }
    if y < 1961.0 {
        let t = y - 1950.0;
        return 29.07 + 0.407 * t - (t * t) / 233.0 + (t * t * t) / 2547.0;
    }
    if y < 1986.0 {
        let t = y - 1975.0;
        return 45.45 + 1.067 * t - (t * t) / 260.0 - (t * t * t) / 718.0;
    }
    if y < 2005.0 {
        let t = y - 2000.0;
        return 63.86 + 0.3345 * t - 0.060374 * (t * t)
            + 0.0017275 * (t * t * t)
            + 0.000651814 * (t * t * t * t)
            + 0.00002373599 * (t * t * t * t * t);
    }
    if y < 2050.0 {
        let t = y - 2000.0;
        return 62.92 + 0.32217 * t + 0.005589 * (t * t);
    }
    if y < 2150.0 {
        let u = (y - 1820.0) / 100.0;
        return -20.0 + 32.0 * u * u - 0.5628 * (2150.0 - y);
    }
    let u = (y - 1820.0) / 100.0;
    -20.0 + 32.0 * u * u
}

/// The decimal year uses mean-tropical-year days, not Espenak's `(month − 0.5)/12`; they differ far
/// below the model's own error.
pub fn delta_t_seconds(ms: i64) -> f64 {
    if (LEAP_SECOND_EPOCH_MS..=OBSERVED_THROUGH_MS).contains(&ms) {
        return TT_MINUS_TAI + tai_minus_utc(ms);
    }
    let model = delta_t_seconds_for_year(decimal_year(ms));
    if ms < LEAP_SECOND_EPOCH_MS {
        return model;
    }
    model + observed_minus_model_at_handoff()
}

fn decimal_year(ms: i64) -> f64 {
    let ut_days = (ms as f64 - J2000_MS as f64) / 86_400_000.0;
    2000.0 + (ut_days - 14.0) / DAYS_PER_TROPICAL_YEAR
}

/// TAI − UTC as `(UTC epoch ms, seconds)`: the complete IERS leap-second list from 1972-01-01.
const TAI_MINUS_UTC: [(i64, f64); 28] = [
    (63_072_000_000, 10.0),    // 1972-01
    (78_796_800_000, 11.0),    // 1972-07
    (94_694_400_000, 12.0),    // 1973-01
    (126_230_400_000, 13.0),   // 1974-01
    (157_766_400_000, 14.0),   // 1975-01
    (189_302_400_000, 15.0),   // 1976-01
    (220_924_800_000, 16.0),   // 1977-01
    (252_460_800_000, 17.0),   // 1978-01
    (283_996_800_000, 18.0),   // 1979-01
    (315_532_800_000, 19.0),   // 1980-01
    (362_793_600_000, 20.0),   // 1981-07
    (394_329_600_000, 21.0),   // 1982-07
    (425_865_600_000, 22.0),   // 1983-07
    (489_024_000_000, 23.0),   // 1985-07
    (567_993_600_000, 24.0),   // 1988-01
    (631_152_000_000, 25.0),   // 1990-01
    (662_688_000_000, 26.0),   // 1991-01
    (709_948_800_000, 27.0),   // 1992-07
    (741_484_800_000, 28.0),   // 1993-07
    (773_020_800_000, 29.0),   // 1994-07
    (820_454_400_000, 30.0),   // 1996-01
    (867_715_200_000, 31.0),   // 1997-07
    (915_148_800_000, 32.0),   // 1999-01
    (1_136_073_600_000, 33.0), // 2006-01
    (1_230_768_000_000, 34.0), // 2009-01
    (1_341_100_800_000, 35.0), // 2012-07
    (1_435_708_800_000, 36.0), // 2015-07
    (1_483_228_800_000, 37.0), // 2017-01
];

/// TT − TAI, fixed by definition.
const TT_MINUS_TAI: f64 = 32.184;

/// Start of the modern UTC scale.
const LEAP_SECOND_EPOCH_MS: i64 = TAI_MINUS_UTC[0].0;

/// How far the measured era runs, 2027-01-01; bump this and the table above when a leap second is
/// announced or confirmed absent.
const OBSERVED_THROUGH_MS: i64 = 1_798_761_600_000;

fn tai_minus_utc(ms: i64) -> f64 {
    let mut offset = TAI_MINUS_UTC[0].1;
    for &(epoch, seconds) in &TAI_MINUS_UTC {
        if ms < epoch {
            break;
        }
        offset = seconds;
    }
    offset
}

/// Carried forward so the continuation keeps the model's shape without its measured bias; holding the
/// last observation flat abandons the secular slowing.
fn observed_minus_model_at_handoff() -> f64 {
    let year = decimal_year(OBSERVED_THROUGH_MS);
    TT_MINUS_TAI + tai_minus_utc(OBSERVED_THROUGH_MS) - delta_t_seconds_for_year(year)
}

/// Preferred over an absolute Julian Date, which near the present spends 7 of a double's ~16
/// significant digits on its integer part, leaving ~10 µs.
pub fn tt_days_since_j2000(ms: i64) -> f64 {
    let ut_days = (ms as f64 - J2000_MS as f64) / 86_400_000.0;
    ut_days + delta_t_seconds(ms) / 86400.0
}

/// Carries ~10 µs of representation loss; use only at a boundary demanding a JD.
#[allow(dead_code)] // only the tests use it
pub fn terrestrial_time_jd(ms: i64) -> f64 {
    J2000_JD + tt_days_since_j2000(ms)
}

#[allow(dead_code)] // only the tests use it
pub fn julian_centuries_tt(ms: i64) -> f64 {
    tt_days_since_j2000(ms) / 36525.0
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::jsnum::{utc_fields, utc_ms};
    use crate::json::Json;
    use crate::testing::{instants, read_golden, Digest};

    #[test]
    fn bit_identical_to_typescript() {
        let golden = read_golden("astronomy/deltat-golden.json");
        let num = |key: &str| golden.get(key).num();
        let seed = num("seed") as u32;
        let samples = num("samples") as usize;
        type Function = fn(i64) -> f64;
        let functions: [(&str, &str, Function); 4] = [
            ("deltaTSeconds", "caseInstantValues", delta_t_seconds),
            ("ttDaysSinceJ2000", "caseTtDays", tt_days_since_j2000),
            ("terrestrialTimeJd", "caseTtJd", terrestrial_time_jd),
            ("julianCenturiesTt", "caseCenturies", julian_centuries_tt),
        ];
        let measured = instants(
            seed ^ num("measuredSeedXor") as u32,
            samples,
            num("measuredMsLo"),
            num("measuredMsHi"),
        );
        assert_eq!(golden.get("digests").entries().len(), functions.len());
        for (name, cases, f) in functions {
            let mut digest = Digest::new();
            measured.iter().for_each(|&ms| digest.push(f(ms as i64)));
            assert_eq!(
                digest.hex(),
                golden.get("digests").get(name).str(),
                "{name}"
            );
            same(&golden, "caseInstants", cases, |ms| f(ms as i64));
        }
        same(&golden, "boundInstants", "boundInstantValues", |ms| {
            delta_t_seconds(ms as i64)
        });
        same(
            &golden,
            "boundYears",
            "boundYearValues",
            delta_t_seconds_for_year,
        );
        same(
            &golden,
            "caseYears",
            "caseYearValues",
            delta_t_seconds_for_year,
        );
        let after = OBSERVED_THROUGH_MS + 1000;
        let offset = delta_t_seconds(after) - delta_t_seconds_for_year(decimal_year(after));
        assert_eq!(offset, num("observedMinusModelAtHandoff"));
    }

    fn same(golden: &Json, inputs: &str, values: &str, f: impl Fn(f64) -> f64) {
        let inputs = golden.get(inputs).items();
        let values = golden.get(values).items();
        assert!(inputs.len() > 20 && inputs.len() == values.len());
        for (x, value) in inputs.iter().zip(values) {
            assert_eq!(f(x.num()).to_bits(), value.num().to_bits(), "{x:?}");
        }
    }

    /// The digests would not see an epoch that is a few seconds off.
    #[test]
    fn leap_seconds_come_at_the_start_of_january_or_july() {
        assert_eq!(J2000_MS, utc_ms(2000, 0, 1) + 43_200_000);
        assert_eq!(OBSERVED_THROUGH_MS, utc_ms(2027, 0, 1));
        for (i, (epoch, seconds)) in TAI_MINUS_UTC.into_iter().enumerate() {
            let date = utc_fields(epoch);
            assert!(date.month == 0 || date.month == 6);
            assert_eq!(epoch, utc_ms(date.full_year as i32, date.month as i32, 1));
            assert_eq!(seconds, 10.0 + i as f64);
            assert_eq!(tai_minus_utc(epoch), seconds);
            assert_eq!(
                tai_minus_utc(epoch - 1),
                if i == 0 { 10.0 } else { seconds - 1.0 }
            );
        }
    }
}
