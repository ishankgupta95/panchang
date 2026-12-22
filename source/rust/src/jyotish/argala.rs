use super::charts::house_from;
use crate::types::{
    ArgalaOptions, ArgalaPerBhava, ArgalaTrikona, BirthChart, GrahaName, PlanetPlacement,
};

/// Per-bhava Argala (planets in the 2nd / 4th / 11th) and Virodhargala (3rd / 10th / 12th), primary form
/// only, per Jaimini *Upadesa Sutras* Ch. 1 and BPHS Ch. 51; all 9 grahas participate, with no benefic /
/// malefic filter.
///
/// `include_trikonargala` also fills `trikona` from the 5th (sources) and 9th (virodhakas), Ketu's role
/// reversed; the 5/9 trine, not Rath's competing 5/8 "Secondary Argala".
pub fn compute_argala(chart: &BirthChart, options: ArgalaOptions) -> Vec<ArgalaPerBhava> {
    let argala_of = |bhava: i32| {
        let mut argala: Vec<PlanetPlacement> = Vec::new();
        let mut virodhargala: Vec<PlanetPlacement> = Vec::new();
        let mut sources: Vec<PlanetPlacement> = Vec::new();
        let mut virodhakas: Vec<PlanetPlacement> = Vec::new();

        for p in &chart.planets {
            let is_ketu = p.planet == GrahaName::Ketu;
            match house_from(bhava, p.house) {
                2 | 4 | 11 => argala.push(p.clone()),
                3 | 10 | 12 => virodhargala.push(p.clone()),
                from @ (5 | 9) if options.include_trikonargala => {
                    if (from == 5) != is_ketu {
                        sources.push(p.clone());
                    } else {
                        virodhakas.push(p.clone());
                    }
                }
                _ => {}
            }
        }

        ArgalaPerBhava {
            bhava,
            argala,
            virodhargala,
            trikona: { options.include_trikonargala }.then_some(ArgalaTrikona {
                sources,
                virodhakas,
            }),
        }
    };
    (1..=12).map(argala_of).collect()
}
