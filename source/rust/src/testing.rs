//! What the tests and the parity programs share. Not compiled into the published library.

use std::collections::BTreeMap;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicUsize, Ordering};
use std::sync::Mutex;

use crate::astronomy::ephemeris::Ephemeris;
use crate::jsnum;
use crate::json::Json;
use crate::json_writer::{JsonWriter, WriteJson};
use crate::types::GeoLocation;

/// The repository root: the tests read `testdata/`, so they need a checkout.
pub fn repo_root() -> PathBuf {
    Path::new(env!("CARGO_MANIFEST_DIR")).join("../..")
}

/// A file under `testdata/`, as text.
pub fn read_test_data(path: &str) -> String {
    let full = repo_root().join("testdata").join(path);
    std::fs::read_to_string(&full).unwrap_or_else(|e| panic!("{}: {e}", full.display()))
}

/// A file under `testdata/goldens/`.
pub fn read_golden(path: &str) -> Json {
    Json::parse(&read_test_data(&format!("goldens/{path}")))
        .unwrap_or_else(|e| panic!("{path}: {e}"))
}

/// A result as its JSON, to compare with a golden: the same keys in the same order, and equal numbers.
pub fn as_json(value: &(impl WriteJson + ?Sized)) -> Json {
    let mut out = JsonWriter::compact();
    value.write_json(&mut out);
    Json::parse(&out.finish()).unwrap()
}

/// The member of a [`crate::types`] enum that has this text.
pub fn member<T: Copy + AsRef<str>>(all: &[T], text: &str) -> T {
    let found = all.iter().find(|m| m.as_ref() == text);
    *found.unwrap_or_else(|| panic!("no member {text}"))
}

/// `latitude` and `longitude` of an object, at sea level.
pub fn place(json: &Json) -> GeoLocation {
    GeoLocation::new(json.get("latitude").num(), json.get("longitude").num())
}

/// The instant of a text as `iso_string` writes it.
pub fn iso_ms(text: &str) -> i64 {
    let field = |from: usize, to: usize| text[from..to].parse::<i64>().unwrap();
    let day = jsnum::utc_ms(
        field(0, 4) as i32,
        field(5, 7) as i32 - 1,
        field(8, 10) as i32,
    );
    let ms =
        day + ((field(11, 13) * 60 + field(14, 16)) * 60 + field(17, 19)) * 1000 + field(20, 23);
    assert_eq!(jsnum::iso_string(ms), text);
    ms
}

/// A double written as its 64 bits in hexadecimal.
pub fn bits(text: &str) -> f64 {
    f64::from_bits(u64::from_str_radix(text, 16).unwrap_or_else(|e| panic!("{text}: {e}")))
}

/// Access to a golden that must have the asked shape: anything else ends the test.
impl Json {
    pub fn get(&self, key: &str) -> &Json {
        self.field(key).unwrap_or_else(|| panic!("no key {key}"))
    }

    pub fn num(&self) -> f64 {
        match self {
            Json::Number(n) => *n,
            other => panic!("not a number: {other:?}"),
        }
    }

    /// A number that is a whole one, such as an instant.
    pub fn whole(&self) -> i64 {
        let x = self.num();
        assert_eq!(x, x.trunc(), "not whole");
        x as i64
    }

    pub fn str(&self) -> &str {
        match self {
            Json::String(s) => s,
            other => panic!("not a string: {other:?}"),
        }
    }

    pub fn items(&self) -> &[Json] {
        match self {
            Json::Array(items) => items,
            other => panic!("not a list: {other:?}"),
        }
    }

    pub fn entries(&self) -> &[(String, Json)] {
        match self {
            Json::Object(entries) => entries,
            other => panic!("not an object: {other:?}"),
        }
    }
}

/// `uniform` of `parity/goldens.src.ts`: Numerical Recipes' `ranqd1` over `[-range, range)`.
pub struct Uniform {
    state: u32,
    range: f64,
}

impl Uniform {
    pub fn new(seed: u32, range: f64) -> Uniform {
        Uniform { state: seed, range }
    }

    /// The next whole number, before it is scaled.
    pub fn draw(&mut self) -> u32 {
        self.state = self.state.wrapping_mul(1664525).wrapping_add(1_013_904_223);
        self.state
    }
}

impl Iterator for Uniform {
    type Item = f64;

    fn next(&mut self) -> Option<f64> {
        Some((f64::from(self.draw()) / 4294967296.0 * 2.0 - 1.0) * self.range)
    }
}

/// `unit01` of `parity/goldens.src.ts`, scaled to whole milliseconds from `low` to `high`.
pub fn instants(seed: u32, samples: usize, low: f64, high: f64) -> Vec<f64> {
    let mut draws = Uniform::new(seed, 1.0);
    (0..samples)
        .map(|_| (low + f64::from(draws.draw()) / 4294967296.0 * (high - low)).floor())
        .collect()
}

type Vector = Box<dyn Fn(&Ephemeris, f64) -> [f64; 3] + Send + Sync>;

/// Functions by the names a golden has for them. One that gives a vector stands for three names.
#[derive(Default)]
pub struct Accessors(Vec<(Vec<String>, Vector)>);

impl Accessors {
    pub fn add(
        &mut self,
        name: impl Into<String>,
        f: impl Fn(&Ephemeris, f64) -> f64 + Send + Sync + 'static,
    ) {
        self.0.push((
            vec![name.into()],
            Box::new(move |ephemeris, x| [f(ephemeris, x), 0.0, 0.0]),
        ));
    }

    pub fn add_vector(
        &mut self,
        name: &str,
        parts: [&str; 3],
        f: impl Fn(&Ephemeris, f64) -> [f64; 3] + Send + Sync + 'static,
    ) {
        let names = parts.map(|part| format!("{name}:{part}")).to_vec();
        self.0.push((names, Box::new(f)));
    }

    /// Every digest of the golden over `inputs` and every value of `cases` over `case_inputs`, to the
    /// bit, and no name on one side only.
    pub fn check(&self, golden: &Json, inputs: &[f64], cases: &Json, case_inputs: &[f64]) {
        assert_eq!(inputs.len() as f64, golden.get("samples").num());
        let digests = golden.get("digests");
        let mut ours: Vec<&String> = self.0.iter().flat_map(|(names, _)| names).collect();
        let mut theirs: Vec<&String> = digests.entries().iter().map(|(name, _)| name).collect();
        ours.sort();
        theirs.sort();
        assert_eq!(ours, theirs);
        for_each_in_parallel(&self.0, |(names, f)| {
            let ephemeris = Ephemeris::new();
            let mut sums = [Digest::new(), Digest::new(), Digest::new()];
            for &x in inputs {
                let values = f(&ephemeris, x);
                for (sum, value) in sums.iter_mut().zip(values).take(names.len()) {
                    sum.push(value);
                }
            }
            for ((i, name), sum) in names.iter().enumerate().zip(sums) {
                let values = cases.get(name).items();
                assert_eq!(values.len(), case_inputs.len());
                for (&x, value) in case_inputs.iter().zip(values) {
                    let got = f(&ephemeris, x)[i];
                    assert_eq!(got.to_bits(), value.num().to_bits(), "{name}({x}) is {got}");
                }
                assert_eq!(sum.hex(), digests.get(name).str(), "{name}");
            }
        });
    }
}

/// On as many threads as there are processors. A panic in one ends the test.
pub fn for_each_in_parallel<T: Sync>(items: &[T], f: impl Fn(&T) + Sync) {
    let next = AtomicUsize::new(0);
    let threads = std::thread::available_parallelism().map_or(1, |n| n.get());
    std::thread::scope(|scope| {
        for _ in 0..threads.min(items.len()) {
            scope.spawn(|| {
                while let Some(item) = items.get(next.fetch_add(1, Ordering::Relaxed)) {
                    f(item);
                }
            });
        }
    });
}

/// The text a digest takes for each item, in order, though the items are done in parallel.
pub fn in_order<T: Sync>(items: &[T], f: impl Fn(&T) -> String + Sync) -> String {
    let lines: Vec<_> = { items.iter() }
        .map(|item| (item, Mutex::new(String::new())))
        .collect();
    for_each_in_parallel(&lines, |(item, line)| *line.lock().unwrap() = f(item));
    { lines.into_iter() }
        .map(|(_, line)| line.into_inner().unwrap())
        .collect()
}

pub fn sha(text: &str) -> String {
    let mut sum = Sha256::default();
    sum.update(text.as_bytes());
    sum.hex()
}

/// One call of a case: the digest of its JSON, or a refusal with the same code and text. Where the
/// TypeScript crashes, or answers with a hole in the value, the code is `INVALID_INPUT`.
pub fn check<T: WriteJson>(case: &Json, call: &str, got: Result<T, crate::types::PanchangError>) {
    match (got, case.get(call).field("refused")) {
        (Ok(got), None) => {
            let mut json = JsonWriter::compact();
            got.write_json(&mut json);
            let mut digest = Sha256::default();
            digest.update(json.finish().as_bytes());
            assert_eq!(digest.hex(), case.get(call).str(), "{call}: {case:?}");
        }
        (Err(error), Some(want)) => {
            let (code, text) = (want.items()[0].str(), want.items()[1].str());
            // Nor do the ports send a reader to React Native for a time zone.
            let own_text = matches!(code, "TypeError" | "hole" | "TIMEZONE_RESOLUTION_FAILED");
            let code = match code {
                "TypeError" | "hole" | "RangeError" => "INVALID_INPUT",
                code => code,
            };
            assert_eq!(error.code().as_str(), code, "{call}: {case:?}");
            if !own_text {
                assert_eq!(error.to_string(), text, "{call}: {case:?}");
            }
        }
        (Ok(_), Some(want)) => panic!("{call} not refused: {want:?}, {case:?}"),
        (Err(error), None) => panic!("{call}: {error}: {case:?}"),
    }
}

/// The cases of that name. Every key of one that is no input is a call, so none can be missed.
pub fn cases<'a>(
    golden: &'a Json,
    name: &str,
    count: usize,
    inputs: usize,
    calls: usize,
) -> &'a [Json] {
    let cases = golden.get(name).items();
    assert_eq!(cases.len(), count, "{name}");
    for case in cases {
        assert_eq!(case.entries().len(), inputs + calls, "{name}");
    }
    cases
}

/// How far results are from a published source, by what is compared.
#[derive(Default)]
pub struct Errors(BTreeMap<&'static str, Vec<f64>>);

impl Errors {
    /// `f` over every row, in parallel. What it gives [`Errors::add`] is put together in the end.
    pub fn over<T: Sync>(rows: &[T], f: impl Fn(&T, &mut Errors) + Sync) -> Errors {
        let all = Mutex::new(Errors::default());
        for_each_in_parallel(rows, |row| {
            let mut errors = Errors::default();
            f(row, &mut errors);
            let mut all = all.lock().unwrap();
            for (name, values) in errors.0 {
                all.0.entry(name).or_default().extend(values);
            }
        });
        all.into_inner().unwrap()
    }

    pub fn add(&mut self, name: &'static str, error: f64) {
        self.0.entry(name).or_default().push(error);
    }

    pub fn count(&self, name: &str) -> usize {
        self.0.get(name).map_or(0, Vec::len)
    }

    pub fn mean(&self, name: &str) -> f64 {
        self.0[name].iter().sum::<f64>() / self.count(name) as f64
    }

    /// Fails on an error of `bound` or more, and on NaN.
    pub fn check(&self, name: &str, bound: f64) {
        for error in &self.0[name] {
            assert!(error.abs() < bound, "{name}: {error}, the bound is {bound}");
        }
    }
}

/// `INPUTS` of `parity/javascript.src.ts`.
pub fn javascript_inputs(name: &str, samples: usize) -> Vec<f64> {
    let uniform = |seed, range| Uniform::new(seed, range).take(samples);
    match name {
        "bits" => {
            let mut draws = Uniform::new(0x7e01, 1.0);
            std::iter::from_fn(|| {
                let high = u64::from(draws.draw());
                Some(f64::from_bits(high << 32 | u64::from(draws.draw())))
            })
            .filter(|x| x.is_finite())
            .take(samples)
            .collect()
        }
        "degrees" => uniform(0x7e02, 360.0).collect(),
        "thousandths" => uniform(0x7e03, 1e7)
            .map(|x| jsnum::round(x) / 1000.0)
            .collect(),
        "sixteenths" => uniform(0x7e04, 1e5)
            .map(|x| jsnum::round(x) / 16.0)
            .collect(),
        "large" => uniform(0x7e05, 1.0)
            .map(|x| (x * x * x * x * x * 1e23).floor())
            .collect(),
        "powersOfTwo" => (-1074i64..=1023)
            .flat_map(|e| {
                let bits = if e < -1022 {
                    1u64 << (e + 1074)
                } else {
                    ((e + 1023) as u64) << 52
                };
                [bits - 1, bits, bits + 1].map(f64::from_bits)
            })
            .collect(),
        _ => panic!("no input {name}"),
    }
}

/// SHA-256 over doubles, little-endian, as the goldens take it.
#[derive(Default)]
pub struct Digest(Sha256);

impl Digest {
    pub fn new() -> Digest {
        Digest::default()
    }

    pub fn push(&mut self, value: f64) {
        self.0.update(&value.to_bits().to_le_bytes());
    }

    pub fn hex(self) -> String {
        self.0.hex()
    }
}

/// FIPS 180-4. Here because the crate takes no dependency, not even for its tests.
pub struct Sha256 {
    state: [u32; 8],
    block: [u8; 64],
    length: u64,
}

const ROUND: [u32; 64] = [
    0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
    0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
    0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
    0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
    0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
    0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
    0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
    0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2,
];

impl Default for Sha256 {
    fn default() -> Sha256 {
        Sha256 {
            state: [
                0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a, 0x510e527f, 0x9b05688c, 0x1f83d9ab,
                0x5be0cd19,
            ],
            block: [0; 64],
            length: 0,
        }
    }
}

impl Sha256 {
    pub fn update(&mut self, mut bytes: &[u8]) {
        while !bytes.is_empty() {
            let used = (self.length % 64) as usize;
            let taken = bytes.len().min(64 - used);
            self.block[used..used + taken].copy_from_slice(&bytes[..taken]);
            self.length += taken as u64;
            bytes = &bytes[taken..];
            if used + taken == 64 {
                self.compress();
            }
        }
    }

    pub fn hex(mut self) -> String {
        let bits = self.length * 8;
        self.update(&[0x80]);
        while self.length % 64 != 56 {
            self.update(&[0]);
        }
        self.update(&bits.to_be_bytes());
        self.state
            .iter()
            .map(|word| format!("{word:08x}"))
            .collect()
    }

    fn compress(&mut self) {
        let mut w = [0u32; 64];
        for (word, bytes) in w.iter_mut().zip(self.block.chunks_exact(4)) {
            *word = u32::from_be_bytes([bytes[0], bytes[1], bytes[2], bytes[3]]);
        }
        for i in 16..64 {
            let s0 = w[i - 15].rotate_right(7) ^ w[i - 15].rotate_right(18) ^ (w[i - 15] >> 3);
            let s1 = w[i - 2].rotate_right(17) ^ w[i - 2].rotate_right(19) ^ (w[i - 2] >> 10);
            w[i] = w[i - 16]
                .wrapping_add(s0)
                .wrapping_add(w[i - 7])
                .wrapping_add(s1);
        }
        let [mut a, mut b, mut c, mut d, mut e, mut f, mut g, mut h] = self.state;
        for i in 0..64 {
            let s1 = e.rotate_right(6) ^ e.rotate_right(11) ^ e.rotate_right(25);
            let t1 = h
                .wrapping_add(s1)
                .wrapping_add((e & f) ^ (!e & g))
                .wrapping_add(ROUND[i])
                .wrapping_add(w[i]);
            let s0 = a.rotate_right(2) ^ a.rotate_right(13) ^ a.rotate_right(22);
            let t2 = s0.wrapping_add((a & b) ^ (a & c) ^ (b & c));
            h = g;
            g = f;
            f = e;
            e = d.wrapping_add(t1);
            d = c;
            c = b;
            b = a;
            a = t1.wrapping_add(t2);
        }
        for (sum, word) in self.state.iter_mut().zip([a, b, c, d, e, f, g, h]) {
            *sum = sum.wrapping_add(word);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sha256_matches_the_published_examples() {
        for (text, want) in [
            (
                "",
                "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            ),
            (
                "abc",
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            ),
            (
                "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq",
                "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            ),
        ] {
            let mut sha = Sha256::default();
            sha.update(text.as_bytes());
            assert_eq!(sha.hex(), want);
        }
    }

    #[test]
    fn a_golden_is_found_and_read() {
        let golden = read_golden("astronomy/trig-golden.json");
        assert_eq!(
            golden.get("_meta").get("source").str(),
            "src/astronomy/trig.ts"
        );
    }
}
