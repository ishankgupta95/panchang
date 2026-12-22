use super::chandra_balam::compute_chandra_balam;
use super::tarabala::compute_tarabala;
use crate::testing::{as_json, read_golden};
use crate::types::Language;

#[test]
fn balams_are_those_of_the_typescript_for_every_input() {
    let golden = read_golden("jyotish/jyotish-golden.json");
    for (name, count) in [("chandraBalam", 288), ("tarabala", 1458)] {
        let cases = golden.get(name).items();
        assert_eq!(cases.len(), count);
        for case in cases {
            let index = |key: &str| case.get(key).whole() as i32;
            let (janma, transit) = (index("janma"), index("transit"));
            let find = |l: &&Language| l.as_str() == case.get("lang").str();
            let lang = *Language::ALL.iter().find(find).unwrap();
            let got = if name == "tarabala" {
                as_json(&compute_tarabala(janma, transit, lang).unwrap())
            } else {
                as_json(&compute_chandra_balam(janma, transit, lang).unwrap())
            };
            assert_eq!(&got, case.get("info"), "{name}: {janma}, {transit}");
        }
    }
}

#[test]
fn an_index_out_of_range_is_an_error() {
    for (janma, transit) in [(12, 0), (-1, 0), (0, 12)] {
        assert!(compute_chandra_balam(janma, transit, Language::En).is_err());
    }
    for (janma, transit) in [(27, 0), (-1, 0), (0, 27)] {
        assert!(compute_tarabala(janma, transit, Language::En).is_err());
    }
}
