/// The final slot's end anchors to `reference_ms + duration_ms`, leaving no float gap.
pub fn build_equal_slots<T>(
    reference_ms: i64,
    duration_ms: f64,
    count: i32,
    mut make: impl FnMut(i32, i64, i64) -> T,
) -> Vec<T> {
    let ref_ms = reference_ms as f64;
    let slot_ms = duration_ms / f64::from(count);
    (0..count)
        .map(|i| {
            let start_ms = ref_ms + f64::from(i) * slot_ms;
            let end_ms = if i == count - 1 {
                ref_ms + duration_ms
            } else {
                ref_ms + f64::from(i + 1) * slot_ms
            };
            // `new Date` cuts a fraction off.
            make(i, start_ms as i64, end_ms as i64)
        })
        .collect()
}

/// First daytime Choghadiya/Hora slot by weekday: the weekday's lord, in Chaldean order.
pub const VARA_CHALDEAN_START: [i32; 7] = [0, 3, 6, 2, 5, 1, 4];

#[cfg(test)]
mod tests {
    use super::*;
    use crate::testing::read_golden;

    #[test]
    fn slots_are_those_of_the_typescript() {
        let golden = read_golden("utils/utils-golden.json");
        let cases = golden.get("slots").items();
        assert_eq!(cases.len(), 20);
        for case in cases {
            let got = build_equal_slots(
                case.get("refMs").num() as i64,
                case.get("durationMs").num(),
                case.get("count").num() as i32,
                |i, start, end| [f64::from(i), start as f64, end as f64],
            );
            let want = case.get("bounds").items();
            assert_eq!(got.len(), want.len());
            for (got, want) in got.iter().zip(want) {
                let want: Vec<f64> = want.items().iter().map(|n| n.num()).collect();
                assert_eq!(got[..], want, "{case:?}");
            }
        }
        let edges = read_golden("utils/edges-golden.json");
        for case in edges.get("anchoredSlots").items() {
            let got = build_equal_slots(
                case.get("refMs").num() as i64,
                case.get("durationMs").num(),
                case.get("count").num() as i32,
                |_, _, end| end as f64,
            );
            let want = case.get("ends").items().iter().map(|n| n.num());
            assert!(got.into_iter().eq(want), "{case:?}");
        }
        let start = golden.get("varaChaldeanStart").items();
        assert!(start
            .iter()
            .map(|n| n.num())
            .eq(VARA_CHALDEAN_START.map(f64::from)));
    }
}
