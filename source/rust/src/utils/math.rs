/*
 * sin, cos, tan, asin, acos, atan_pos and atan2 are ported from fdlibm (FreeBSD's revision):
 *
 * ====================================================
 * Copyright (C) 1993 by Sun Microsystems, Inc. All rights reserved.
 *
 * Developed at SunSoft, a Sun Microsystems, Inc. business.
 * Permission to use, copy, modify, and distribute this
 * software is freely granted, provided that this notice
 * is preserved.
 * ====================================================
 */
//! The library's own transcendental functions, bit-identical to `source/ts/src/utils/math.ts`: built
//! from `+ - * /`, `sqrt` and `floor`, which IEEE 754 defines to the last bit. `f64::sin` and the
//! rest are not, and differ between platforms; `clippy.toml` bans them. Accurate to about one unit in
//! the last place. Angles must stay below 2^20 * pi/2 (1.6 million radians).
//!
//! `astronomy::trig` is a separate, faster and less exact pair for summing series.

// The literals are fdlibm's, digit for digit.
#![allow(clippy::excessive_precision, clippy::approx_constant)]

const INV_PIO2: f64 = 6.36619772367581382433e-1;
const PIO2_1: f64 = 1.57079632673412561417;
const PIO2_1T: f64 = 6.07710050650619224932e-11;
const PIO2_2: f64 = 6.07710050630396597660e-11;
const PIO2_2T: f64 = 2.02226624879595063154e-21;
const PIO2_3: f64 = 2.02226624871116645580e-21;
const PIO2_3T: f64 = 8.47842766036889956997e-32;
const PIO4: f64 = 7.85398163397448278999e-1;
const PIO4_LO: f64 = 3.06161699786838301793e-17;
const PIO2_HI: f64 = 1.57079632679489655800;
const PIO2_LO: f64 = 6.12323399573676603587e-17;
const PI: f64 = 3.14159265358979311600;
const PI_LO: f64 = 1.2246467991473531772e-16;

/// The leading 26 bits, so that the square of the result is exact.
fn head(x: f64) -> f64 {
    let c = x * 134217729.0;
    c - (c - x)
}

fn k_sin(x: f64, y: f64) -> f64 {
    let z = x * x;
    let w = z * z;
    let r = 8.33333333332248946124e-3
        + z * (-1.98412698298579493134e-4 + z * 2.75573137070700676789e-6)
        + z * w * (-2.50507602534068634195e-8 + z * 1.58969099521155010221e-10);
    let v = z * x;
    x - ((z * (0.5 * y - v * r) - y) - v * -1.66666666666666324348e-1)
}

fn k_cos(x: f64, y: f64) -> f64 {
    let z = x * x;
    let w = z * z;
    let r = z
        * (4.16666666666666019037e-2
            + z * (-1.38888888888741095749e-3 + z * 2.48015872894767294178e-5))
        + w * w
            * (-2.75573143513906633035e-7
                + z * (2.08757232129817482790e-9 + z * -1.13596475577881948265e-11));
    let hz = 0.5 * z;
    let u = 1.0 - hz;
    u + (((1.0 - u) - hz) + (z * r - x * y))
}

fn k_tan(mut x: f64, mut y: f64, odd: bool) -> f64 {
    #[allow(clippy::manual_range_contains)] // As written, NaN is not big.
    let big = x >= 0.67434 || x <= -0.67434;
    let neg = x < 0.0;
    if big {
        if neg {
            x = -x;
            y = -y;
        }
        x = (PIO4 - x) + (PIO4_LO - y);
        y = 0.0;
    }
    let z = x * x;
    let w = z * z;
    let r0 = 1.33333333333201242699e-1
        + w * (2.18694882948595424599e-2
            + w * (3.59207910759131235356e-3
                + w * (5.88041240820264096874e-4
                    + w * (7.81794442939557092300e-5 + w * -1.85586374855275456654e-5))));
    let v0 = z
        * (5.39682539762260521377e-2
            + w * (8.86323982359930005737e-3
                + w * (1.45620945432529025516e-3
                    + w * (2.46463134818469906812e-4
                        + w * (7.14072491382608190305e-5 + w * 2.59073051863633712884e-5)))));
    let s = z * x;
    let r = y + z * (s * (r0 + v0) + y) + 3.33333333333334091986e-1 * s;
    let u = x + r;
    if big {
        let v = if odd { -1.0 } else { 1.0 };
        let t = v - 2.0 * (x - (u * u / (u + v) - r));
        return if neg { -t } else { t };
    }
    if !odd {
        return u;
    }
    let h = head(u);
    let v = r - (h - x);
    let a = -1.0 / u;
    let t = head(a);
    t + a * ((1.0 + t * h) + t * v)
}

/// `x = n*pi/2 + y0 + y1` with n modulo 4. The TypeScript writes this out in each of the three
/// callers, which keeps V8 from allocating the result.
fn reduce_angle(x: f64) -> (f64, f64, i64) {
    let n = (x * INV_PIO2 + 0.5).floor();
    let ax = x.abs();
    let mut r = x - n * PIO2_1;
    let mut w = n * PIO2_1T;
    let mut y0 = r - w;
    if y0.abs() * 65536.0 < ax {
        let mut t = r;
        w = n * PIO2_2;
        r = t - w;
        w = n * PIO2_2T - ((t - r) - w);
        y0 = r - w;
        if y0.abs() * 562949953421312.0 < ax {
            t = r;
            w = n * PIO2_3;
            r = t - w;
            w = n * PIO2_3T - ((t - r) - w);
            y0 = r - w;
        }
    }
    (y0, (r - y0) - w, n as i64 & 3)
}

pub fn sin(x: f64) -> f64 {
    if x < PIO4 && x > -PIO4 {
        return if x < 1e-8 && x > -1e-8 {
            x
        } else {
            k_sin(x, 0.0)
        };
    }
    let (y0, y1, q) = reduce_angle(x);
    let v = if q & 1 == 0 {
        k_sin(y0, y1)
    } else {
        k_cos(y0, y1)
    };
    if q & 2 == 0 {
        v
    } else {
        -v
    }
}

pub fn cos(x: f64) -> f64 {
    if x < PIO4 && x > -PIO4 {
        return k_cos(x, 0.0);
    }
    let (y0, y1, q) = reduce_angle(x);
    let v = if q & 1 == 0 {
        k_cos(y0, y1)
    } else {
        k_sin(y0, y1)
    };
    if q == 1 || q == 2 {
        -v
    } else {
        v
    }
}

pub fn tan(x: f64) -> f64 {
    if x < PIO4 && x > -PIO4 {
        return if x < 1e-8 && x > -1e-8 {
            x
        } else {
            k_tan(x, 0.0, false)
        };
    }
    let (y0, y1, q) = reduce_angle(x);
    k_tan(y0, y1, q & 1 == 1)
}

fn ratio(z: f64) -> f64 {
    let p = z
        * (1.66666666666666657415e-1
            + z * (-3.25565818622400915405e-1
                + z * (2.01212532134862925881e-1
                    + z * (-4.00555345006794114027e-2
                        + z * (7.91534994289814532176e-4 + z * 3.47933107596021167570e-5)))));
    let q = 1.0
        + z * (-2.40339491173441421878
            + z * (2.02094576023350569471
                + z * (-6.88283971605453293030e-1 + z * 7.70381505559019352791e-2)));
    p / q
}

pub fn asin(x: f64) -> f64 {
    let ax = x.abs();
    if ax < 0.5 {
        return if ax < 1e-8 { x } else { x + x * ratio(x * x) };
    }
    if ax >= 1.0 {
        return if ax == 1.0 { x * PIO2_HI } else { f64::NAN };
    }
    let t = (1.0 - ax) * 0.5;
    let r = ratio(t);
    let s = t.sqrt();
    let v = if ax >= 0.975 {
        PIO2_HI - (2.0 * (s + s * r) - PIO2_LO)
    } else {
        let w = head(s);
        let c = (t - w * w) / (s + w);
        PIO4 - ((2.0 * s * r - (PIO2_LO - 2.0 * c)) - (PIO4 - 2.0 * w))
    };
    if x > 0.0 {
        v
    } else {
        -v
    }
}

pub fn acos(x: f64) -> f64 {
    if x < 0.5 && x > -0.5 {
        return PIO2_HI - (x - (PIO2_LO - x * ratio(x * x)));
    }
    if x <= -0.5 {
        if x <= -1.0 {
            return if x == -1.0 { PI } else { f64::NAN };
        }
        let z = (1.0 + x) * 0.5;
        let s = z.sqrt();
        return PI - 2.0 * (s + (ratio(z) * s - PIO2_LO));
    }
    if x >= 1.0 {
        return if x == 1.0 { 0.0 } else { f64::NAN };
    }
    let z = (1.0 - x) * 0.5;
    let s = z.sqrt();
    let d = head(s);
    let c = (z - d * d) / (s + d);
    2.0 * (d + (ratio(z) * s + c))
}

/// For x >= 0.
fn atan_pos(mut x: f64) -> f64 {
    let (mut hi, mut lo, mut direct) = (0.0, 0.0, false);
    if x < 0.4375 {
        if x < 1e-8 {
            return x;
        }
        direct = true;
    } else if x < 0.6875 {
        hi = 4.63647609000806093515e-1;
        lo = 2.26987774529616870924e-17;
        x = (2.0 * x - 1.0) / (2.0 + x);
    } else if x < 1.1875 {
        hi = PIO4;
        lo = PIO4_LO;
        x = (x - 1.0) / (x + 1.0);
    } else if x < 2.4375 {
        hi = 9.82793723247329054082e-1;
        lo = 1.39033110312309984516e-17;
        x = (x - 1.5) / (1.0 + 1.5 * x);
    } else if x < 73786976294838206464.0 {
        hi = PIO2_HI;
        lo = PIO2_LO;
        x = -1.0 / x;
    } else {
        return PIO2_HI;
    }
    let z = x * x;
    let w = z * z;
    let s1 = z
        * (3.33333333333329318027e-1
            + w * (1.42857142725034663711e-1
                + w * (9.09088713343650656196e-2
                    + w * (6.66107313738753120669e-2
                        + w * (4.97687799461593236017e-2 + w * 1.62858201153657823623e-2)))));
    let s2 = w
        * (-1.99999999998764832476e-1
            + w * (-1.11111104054623557880e-1
                + w * (-7.69187620504482999495e-2
                    + w * (-5.83357013379057348645e-2 + w * -3.65315727442169155270e-2))));
    if direct {
        x - x * (s1 + s2)
    } else {
        hi - ((x * (s1 + s2) - lo) - x)
    }
}

pub fn atan2(y: f64, x: f64) -> f64 {
    if x.is_nan() || y.is_nan() {
        return f64::NAN;
    }
    let left = x < 0.0 || (x == 0.0 && 1.0 / x < 0.0);
    if y == 0.0 {
        return match (left, 1.0 / y < 0.0) {
            (false, _) => y,
            (true, true) => -PI,
            (true, false) => PI,
        };
    }
    let ay = y.abs();
    let ax = x.abs();
    let z = if ax == 0.0 {
        PIO2_HI
    } else {
        atan_pos(ay / ax)
    };
    let v = if left && ax != 0.0 {
        PI - (z - PI_LO)
    } else {
        z
    };
    if y < 0.0 {
        -v
    } else {
        v
    }
}

/// No overflow guard: lengths here are astronomical units or kilometres. Pass `z = 0.0` for two sides.
pub fn hypot(x: f64, y: f64, z: f64) -> f64 {
    (x * x + y * y + z * z).sqrt()
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::testing::{read_golden, Digest, Uniform};

    type Function = fn(f64, f64) -> f64;

    /// Accuracy is the TypeScript side's to prove (`tests/unit/math.test.ts`): equal bits, equal accuracy.
    #[test]
    fn bit_identical_to_typescript() {
        let functions: [(&str, Function); 11] = [
            ("sin:7", |a, _| sin(a)),
            ("sin:1e6", |a, _| sin(a)),
            ("cos:7", |a, _| cos(a)),
            ("cos:1e6", |a, _| cos(a)),
            ("tan:7", |a, _| tan(a)),
            ("tan:1e6", |a, _| tan(a)),
            ("asin:1", |a, _| asin(a)),
            ("acos:1", |a, _| acos(a)),
            ("atan2:1", atan2),
            ("atan2:4e5", atan2),
            ("hypot:4e5", |a, b| hypot(a, b, a - b)),
        ];
        let golden = read_golden("utils/utils-golden.json");
        let samples = golden.get("mathSamples").num() as usize;
        let sweeps = golden.get("math").entries();
        assert_eq!(sweeps.len(), functions.len());
        for (name, sweep) in sweeps {
            let (_, f) = functions
                .iter()
                .find(|(n, _)| n == name)
                .unwrap_or_else(|| panic!("no function for sweep {name}"));
            let mut digest = Digest::new();
            let mut previous = 0.5;
            let seed = sweep.get("seed").num() as u32;
            for x in Uniform::new(seed, sweep.get("range").num()).take(samples) {
                digest.push(f(x, previous));
                previous = x;
            }
            assert_eq!(digest.hex(), sweep.get("sha256").str(), "{name}");
        }
    }

    #[test]
    fn edge_cases_follow_ecmascript() {
        for (name, got, want) in [
            ("sin(-0)", sin(-0.0), -0.0),
            ("tan(-0)", tan(-0.0), -0.0),
            ("asin(-0)", asin(-0.0), -0.0),
            ("cos(0)", cos(0.0), 1.0),
            ("asin(1)", asin(1.0), PI / 2.0),
            ("asin(-1)", asin(-1.0), -PI / 2.0),
            ("acos(1)", acos(1.0), 0.0),
            ("acos(-1)", acos(-1.0), PI),
            ("atan2(0, 1)", atan2(0.0, 1.0), 0.0),
            ("atan2(-0, 1)", atan2(-0.0, 1.0), -0.0),
            ("atan2(0, -1)", atan2(0.0, -1.0), PI),
            ("atan2(-0, -1)", atan2(-0.0, -1.0), -PI),
            ("atan2(0, -0)", atan2(0.0, -0.0), PI),
            ("atan2(1, 0)", atan2(1.0, 0.0), PI / 2.0),
            ("atan2(-1, -0)", atan2(-1.0, -0.0), -PI / 2.0),
        ] {
            assert_eq!(got.to_bits(), want.to_bits(), "{name} = {got}, want {want}");
        }
        for (name, got) in [
            ("sin(NaN)", sin(f64::NAN)),
            ("cos(NaN)", cos(f64::NAN)),
            ("tan(NaN)", tan(f64::NAN)),
            ("asin(NaN)", asin(f64::NAN)),
            ("acos(NaN)", acos(f64::NAN)),
            ("atan2(NaN, 1)", atan2(f64::NAN, 1.0)),
            ("atan2(1, NaN)", atan2(1.0, f64::NAN)),
            ("asin(1.0000001)", asin(1.0000001)),
            ("acos(-2)", acos(-2.0)),
            ("sin(Infinity)", sin(f64::INFINITY)),
        ] {
            assert!(got.is_nan(), "{name} = {got}, want NaN");
        }
    }
}
