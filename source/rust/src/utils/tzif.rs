//! The system's time zone files (RFC 9636), which the standard library does not read.

use std::fs;
use std::path::{Path, PathBuf};

use super::zones::{YearlyRule, Zone};

/// After `TZDIR`, where Unix systems keep them.
const FOLDERS: [&str; 5] = [
    "/usr/share/zoneinfo",
    "/usr/share/lib/zoneinfo",
    "/usr/lib/zoneinfo",
    "/usr/lib/locale/TZ",
    "/etc/zoneinfo",
];

/// In the folder, but not the name of a zone in JavaScript.
const NOT_ZONES: [&str; 6] = [
    "posix",
    "right",
    "posixrules",
    "localtime",
    "factory",
    "systemv",
];

/// Letters, digits, `_`, `+` and `-` between slashes, so that no name leads out of the folder.
fn is_zone_name(name: &str) -> bool {
    let is_part = |part: &str| {
        let is_ok = |b: u8| b.is_ascii_alphanumeric() || b"_+-".contains(&b);
        !part.is_empty() && part.bytes().all(is_ok)
    };
    let first = name.split('/').next().unwrap_or_default();
    name.split('/').all(is_part) && !NOT_ZONES.iter().any(|n| n.eq_ignore_ascii_case(first))
}

pub fn read_system_zone(name: &str) -> Option<Zone> {
    if !is_zone_name(name) {
        return None;
    }
    let given = std::env::var_os("TZDIR").map(PathBuf::from);
    let folders = given.into_iter().chain(FOLDERS.map(PathBuf::from));
    folders
        .filter_map(|folder| read_zone_in(&folder, name))
        .next()
}

fn read_zone_in(folder: &Path, name: &str) -> Option<Zone> {
    let exact = fs::read(folder.join(name)).ok();
    parse(&exact.or_else(|| fs::read(find_in_any_case(folder, name)?).ok())?)
}

/// A name is taken in any letter case, as in JavaScript, and files are not on every system.
fn find_in_any_case(folder: &Path, name: &str) -> Option<PathBuf> {
    let mut path = folder.to_path_buf();
    for part in name.split('/') {
        let entries = fs::read_dir(&path).ok()?.filter_map(Result::ok);
        let found = entries
            .map(|entry| entry.file_name())
            .find(|file| file.eq_ignore_ascii_case(part))?;
        path.push(found);
    }
    Some(path)
}

/// What is left of a file that is being read from the front.
struct Reader<'a>(&'a [u8]);

impl<'a> Reader<'a> {
    fn take(&mut self, count: usize) -> Option<&'a [u8]> {
        let taken = self.0.get(..count)?;
        self.0 = &self.0[count..];
        Some(taken)
    }

    /// `count` items of `size` bytes each.
    fn items(&mut self, count: usize, size: usize) -> Option<std::slice::ChunksExact<'a, u8>> {
        Some(self.take(count.checked_mul(size)?)?.chunks_exact(size))
    }

    fn header(&mut self) -> Option<Header> {
        let start = self.take(20)?;
        if !start.starts_with(b"TZif") {
            return None;
        }
        let mut counts = self.items(6, 4)?.map(|b| signed(b) as usize);
        Some(Header {
            version: start[4],
            is_utc: counts.next()?,
            is_standard: counts.next()?,
            leaps: counts.next()?,
            times: counts.next()?,
            types: counts.next()?,
            letters: counts.next()?,
        })
    }
}

struct Header {
    version: u8,
    is_utc: usize,
    is_standard: usize,
    leaps: usize,
    times: usize,
    types: usize,
    letters: usize,
}

/// A big-endian number of 4 or 8 bytes.
fn signed(bytes: &[u8]) -> i64 {
    let negative = bytes.first().is_some_and(|b| b & 0x80 != 0);
    let start = if negative { -1 } else { 0 };
    bytes.iter().fold(start, |n, &b| n << 8 | i64::from(b))
}

fn block(reader: &mut Reader<'_>, header: &Header, time_size: usize) -> Option<Zone> {
    let times = reader.items(header.times, time_size)?;
    let kinds = reader.take(header.times)?;
    let types = reader.items(header.types, 6)?;
    let offsets: Vec<i32> = types.map(|b| signed(&b[..4]) as i32).collect();
    reader.take(header.letters)?;
    reader.take(header.leaps.checked_mul(time_size + 4)?)?;
    reader.take(header.is_standard)?;
    reader.take(header.is_utc)?;
    let changes = times
        .zip(kinds)
        .map(|(time, &kind)| Some((signed(time), *offsets.get(usize::from(kind))?)));
    Some(Zone {
        first: *offsets.first()?,
        changes: changes.collect::<Option<_>>()?,
        rule: None,
    })
}

fn parse(bytes: &[u8]) -> Option<Zone> {
    let mut reader = Reader(bytes);
    let header = reader.header()?;
    let short = block(&mut reader, &header, 4)?;
    if header.version < b'2' {
        return Some(short);
    }
    // The same again with times of 64 bits, then the rule for the years after.
    let header = reader.header()?;
    let mut zone = block(&mut reader, &header, 8)?;
    let footer = std::str::from_utf8(reader.0).ok()?;
    let rule = footer.strip_prefix('\n')?.strip_suffix('\n')?;
    if !rule.is_empty() {
        zone.rule = Some(YearlyRule::parse(rule)?);
    }
    Some(zone)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn file(version: u8, times: &[(i64, u8)], offsets: &[i32], footer: &str) -> Vec<u8> {
        let mut out = Vec::new();
        for (size, version) in [(4, version), (8, version)] {
            out.extend(b"TZif");
            out.push(version);
            out.extend([0; 15]);
            for count in [0, 0, 0, times.len(), offsets.len(), 4] {
                out.extend((count as u32).to_be_bytes());
            }
            for (time, _) in times {
                out.extend(&time.to_be_bytes()[8 - size..]);
            }
            out.extend(times.iter().map(|(_, kind)| kind));
            for offset in offsets {
                out.extend(offset.to_be_bytes());
                out.extend([0, 0]);
            }
            out.extend(b"ABC\0");
            if version < b'2' {
                return out;
            }
        }
        out.extend(format!("\n{footer}\n").bytes());
        out
    }

    #[test]
    fn both_versions_of_the_format_are_read() {
        let times = [(-100, 1), (100, 0), (200, 1)];
        let offsets = [-2670, 3600];
        for version in [0, b'2', b'3'] {
            let zone = parse(&file(version, &times, &offsets, "")).unwrap();
            // An offset's seconds are cut off towards zero.
            for (ms, want) in [
                (-100_001, -44),
                (-100_000, 60),
                (99_999, 60),
                (100_000, -44),
                (199_999, -44),
                (200_000, 60),
                (i64::MAX, 60),
            ] {
                assert_eq!(zone.offset_minutes(ms), want, "{version} {ms}");
            }
        }
        let ruled = parse(&file(b'2', &times, &offsets, "<+02>-2")).unwrap();
        assert_eq!(ruled.offset_minutes(199_999), -44);
        assert_eq!(ruled.offset_minutes(200_000), 120);
    }

    /// Cut anywhere, a file is refused and nothing panics.
    #[test]
    fn a_damaged_file_is_no_zone() {
        let whole = file(b'2', &[(0, 1)], &[0, 60], "UTC0");
        assert!(parse(&whole).is_some());
        for end in 0..whole.len() {
            assert_eq!(parse(&whole[..end]), None, "{end}");
        }
        assert_eq!(parse(&file(b'2', &[(0, 2)], &[0, 60], "UTC0")), None);
        assert_eq!(parse(&file(b'2', &[], &[], "UTC0")), None);
        assert_eq!(parse(&file(b'2', &[], &[0], "UTC")), None);
    }

    #[test]
    fn letter_case_is_ignored_on_every_file_system() {
        let folder = std::env::temp_dir().join(format!("panchang-zones-{}", std::process::id()));
        fs::create_dir_all(folder.join("Some")).unwrap();
        fs::write(folder.join("Some/Where"), file(0, &[], &[7200], "")).unwrap();
        let found = ["Some/Where", "sOME/wHERE", "Some", "Some/Other"]
            .map(|name| read_zone_in(&folder, name).map(|zone| zone.offset_minutes(0)));
        // A Mac finds the file by either name, so the search is also tried by itself.
        let path = find_in_any_case(&folder, "sOME/wHERE");
        fs::remove_dir_all(&folder).unwrap();
        assert_eq!(path, Some(folder.join("Some/Where")));
        assert_eq!(found, [Some(120), Some(120), None, None]);
    }
}
