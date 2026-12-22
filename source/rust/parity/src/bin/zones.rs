//! What this machine's zone files say, for `parity/timezones-gate.src.ts`: reads names from stdin, and
//! for each writes its rule between two instants, as `ruleOf` of `parity/timezones.src.ts` finds it.

use std::io::{stdin, BufRead};

use panchang::types::Timezone;
use panchang::utils::timezone::resolve_utc_offset;
use panchang::utils::zones::Zones;

const DAY: i64 = 86_400_000;

fn rule_of(name: &str, from_ms: i64, to_ms: i64) -> Option<String> {
    let zones = Zones::system();
    let zone = Timezone::from(name);
    let at = |ms: i64| resolve_utc_offset(&zone, ms, &zones).ok();
    let mut current = at(from_ms)?;
    let mut out = format!("[{current}");
    let mut day = from_ms + DAY;
    while day <= to_ms {
        let next = at(day)?;
        if next != current {
            let (mut lo, mut hi) = (day - DAY, day);
            while hi - lo > 1 {
                let mid = (lo + hi).div_euclid(2);
                if at(mid)? == current {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            out += &format!(",[{hi},{next}]");
            current = next;
        }
        day += DAY;
    }
    Some(out + "]")
}

fn main() {
    let bounds: Vec<i64> = std::env::args()
        .skip(1)
        .map(|ms| ms.parse().expect("an instant in milliseconds"))
        .collect();
    let names: Vec<String> = stdin().lock().lines().collect::<Result<_, _>>().unwrap();
    for name in names {
        let rules = bounds
            .chunks(2)
            .map(|span| rule_of(&name, span[0], span[1]).unwrap_or("null".to_string()));
        println!("[{}]", rules.collect::<Vec<_>>().join(","));
    }
}
