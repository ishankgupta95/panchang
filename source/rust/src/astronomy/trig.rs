//! Deliberately not `f64::sin` and `f64::cos`, which are not specified to be correctly rounded and
//! so differ between platforms: a tithi boundary root-found on them would come out differently on
//! each. Less exact than `utils::math` (6e-12) but faster, for the series' hundreds of terms.

use crate::jsnum;

/// π as three ≤29-bit doubles; `PI`'s 53-bit truncation is the error this avoids.
#[allow(clippy::approx_constant)]
const PI_1: f64 = 3.141592651605606;
const PI_2: f64 = 1.9841871617964912e-9;
const PI_3: f64 = -2.4354103367885187e-18;

const INVERSE_PI: f64 = 1.0 / std::f64::consts::PI;

/// Valid for |x| below ~10⁵, the range these series produce.
pub fn sin(x: f64) -> f64 {
    let q = jsnum::round(x * INVERSE_PI);
    let r = ((x - q * PI_1) - q * PI_2) - q * PI_3;
    let r2 = r * r;
    let p = r
        * (1.0
            + r2 * (-1.0 / 6.0
                + r2 * (1.0 / 120.0
                    + r2 * (-1.0 / 5040.0
                        + r2 * (1.0 / 362880.0
                            + r2 * (-1.0 / 39916800.0
                                + r2 * (1.0 / 6227020800.0 - r2 / 1307674368000.0)))))));
    if q as i64 & 1 == 1 {
        -p
    } else {
        p
    }
}

pub fn cos(x: f64) -> f64 {
    let q = jsnum::round(x * INVERSE_PI);
    let r = ((x - q * PI_1) - q * PI_2) - q * PI_3;
    let r2 = r * r;
    let p = 1.0
        + r2 * (-1.0 / 2.0
            + r2 * (1.0 / 24.0
                + r2 * (-1.0 / 720.0
                    + r2 * (1.0 / 40320.0
                        + r2 * (-1.0 / 3628800.0
                            + r2 * (1.0 / 479001600.0
                                + r2 * (-1.0 / 87178291200.0 + r2 / 20922789888000.0)))))));
    if q as i64 & 1 == 1 {
        -p
    } else {
        p
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::testing::{read_golden, Digest, Uniform};

    #[test]
    fn bit_identical_to_typescript() {
        let golden = read_golden("astronomy/trig-golden.json");
        let ranges = golden.get("ranges").items();
        assert_eq!(ranges.len(), 5);
        for sweep in ranges {
            assert_eq!(sweep.get("samples").num(), 2_000_000.0);
            let mut digest = Digest::new();
            let seed = sweep.get("seed").num() as u32;
            for x in Uniform::new(seed, sweep.get("range").num()).take(2_000_000) {
                digest.push(sin(x));
                digest.push(cos(x));
            }
            assert_eq!(
                digest.hex(),
                sweep.get("sha256").str(),
                "{}",
                sweep.get("name").str()
            );
        }
    }

    #[test]
    fn golden_cases() {
        let golden = read_golden("astronomy/trig-golden.json");
        let cases = golden.get("cases").items();
        assert!(cases.len() > 200);
        for case in cases {
            let x = case.get("x").num();
            assert_eq!(
                sin(x).to_bits(),
                case.get("sin").num().to_bits(),
                "sin({x})"
            );
            assert_eq!(
                cos(x).to_bits(),
                case.get("cos").num().to_bits(),
                "cos({x})"
            );
        }
    }

    #[test]
    fn special_arguments() {
        for x in [f64::NAN, f64::INFINITY, f64::NEG_INFINITY] {
            assert!(sin(x).is_nan() && cos(x).is_nan());
        }
        // Math.sin(-0) is -0, but this function gives +0, in the TypeScript too.
        assert_eq!(sin(-0.0).to_bits(), 0);
        assert_eq!(cos(-0.0), 1.0);
    }
}
