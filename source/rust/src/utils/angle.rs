use std::f64::consts::PI;

pub fn normalize360(degrees: f64) -> f64 {
    let mut r = degrees % 360.0;
    if r < 0.0 {
        r += 360.0;
    }
    if r >= 360.0 {
        r -= 360.0;
    }
    // -0 becomes 0, and NaN stays.
    if r == 0.0 {
        0.0
    } else {
        r
    }
}

pub fn deg_to_rad(degrees: f64) -> f64 {
    degrees * (PI / 180.0)
}

pub fn rad_to_deg(radians: f64) -> f64 {
    radians * (180.0 / PI)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::testing::{bits, read_golden, Digest, Uniform};

    #[test]
    fn angles_are_the_bits_of_the_typescript() {
        let golden = read_golden("utils/edges-golden.json");
        type Function = fn(f64) -> f64;
        let functions: [(&str, Function); 3] = [
            ("normalize360", normalize360),
            ("degToRad", deg_to_rad),
            ("radToDeg", rad_to_deg),
        ];
        for case in golden.get("angles").items() {
            let x = bits(case.get("x").str());
            for (name, f) in functions {
                let (got, want) = (f(x), bits(case.get(name).str()));
                let same = got.to_bits() == want.to_bits() || got.is_nan() && want.is_nan();
                assert!(same, "{name}({x:e}) = {got:e}, want {want:e}");
            }
        }
        let samples = golden.get("angleSamples").num() as usize;
        for (name, f) in functions {
            let sweep = golden.get("angleSweeps").get(name);
            let mut digest = Digest::new();
            let seed = sweep.get("seed").num() as u32;
            for x in Uniform::new(seed, sweep.get("range").num()).take(samples) {
                digest.push(f(x));
            }
            assert_eq!(digest.hex(), sweep.get("sha256").str(), "{name}");
        }
    }
}
