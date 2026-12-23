pub mod argala;
pub mod arudha;
pub mod ashtakavarga;
#[allow(dead_code)] // the generated tables are whole
pub mod ashtakavarga_tables;
pub mod aspects;
pub mod bhava;
pub mod chandra_balam;
pub mod charts;
pub mod dasha;
pub mod dignity;
pub mod divisionals;
pub mod doshas;
pub mod karakas;
pub mod kp_sub_lord;
pub mod lagna;
pub mod matching;
#[allow(dead_code)] // the generated tables are whole
pub mod matching_tables;
pub mod natal_basis;
pub mod pathu_porutham;
#[allow(dead_code)] // the generated tables are whole
pub mod pathu_porutham_tables;
pub mod planets;
pub mod prashna;
pub mod sade_sati;
#[allow(dead_code)] // the generated tables are whole
pub mod sahams_tables;
pub mod shadbala;
pub mod tarabala;
pub mod tithi_pravesha;
pub mod upagrahas;
pub mod varshaphala;
pub mod yogas;
pub mod yogas_catalog;

#[cfg(test)]
mod charts_test;
#[cfg(test)]
mod dasha_test;
#[cfg(test)]
mod edges_test;
#[cfg(test)]
mod goldens_test;
#[cfg(test)]
mod matching_test;
#[cfg(test)]
mod strength_test;
#[cfg(test)]
mod yearly_kp_test;
#[cfg(test)]
mod yogas_transits_test;
