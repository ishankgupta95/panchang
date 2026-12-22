//! The goldens that cover several files.

use super::cache::{LongitudeCache, LongitudeCacheMode};
use super::ephemeris::Ephemeris;
use super::horizon::{body_altitude_degrees, is_sun_above_horizon, HorizonBody};
use super::planet::{get_planet_position, get_tropical_planet_longitude, PlanetBody};
use super::vsop87::VsopBody;
use super::{ayanamsa, delta_t, elp, frame, moon, sun, topocentric, vsop87};
use crate::json::Json;
use crate::testing::{instants, read_golden, Accessors, Uniform};
use crate::types::{AyanamsaType, GeoLocation, PanchangErrorCode};

fn nums(list: &Json) -> Vec<f64> {
    list.items().iter().map(Json::num).collect()
}

/// The instants of a golden, from its seed and span.
fn golden_instants(golden: &Json) -> Vec<f64> {
    let num = |key: &str| golden.get(key).num();
    instants(
        num("seed") as u32,
        num("samples") as usize,
        num("msLo"),
        num("msHi"),
    )
}

/// `ephemerisAccessors` of `parity/goldens.src.ts`: elp, vsop87 and frame.
#[test]
fn series_are_bit_identical_to_typescript() {
    let golden = read_golden("astronomy/ephemeris-golden.json");
    let axes = ["0", "1", "2"];
    let mut all = Accessors::default();
    all.add("moonElpLongitude", |_, t| elp::moon_elp_longitude(t));
    all.add("moonElpLatitude", |_, t| elp::moon_elp_latitude(t));
    all.add("moonElpLatitudeCoarse", |_, t| {
        elp::moon_elp_latitude_coarse(t)
    });
    all.add("moonElpDistance", |_, t| elp::moon_elp_distance(t));
    all.add("moonElpDistanceTrack", |_, t| {
        elp::moon_elp_distance_track(t)
    });
    all.add("moonElpDistanceCoarse", |_, t| {
        elp::moon_elp_distance_coarse(t)
    });
    all.add("millennia", |_, t| vsop87::millennia(t * 36525.0));
    all.add("earthRadiusCoarse", |_, t| {
        vsop87::earth_radius_coarse(t * 36525.0)
    });
    for (name, body) in [
        ("earth", VsopBody::Earth),
        ("mercury", VsopBody::Mercury),
        ("venus", VsopBody::Venus),
        ("mars", VsopBody::Mars),
        ("jupiter", VsopBody::Jupiter),
        ("saturn", VsopBody::Saturn),
    ] {
        all.add(format!("heliocentricLongitude:{name}"), move |_, t| {
            vsop87::heliocentric_longitude(body, t * 36525.0)
        });
        all.add(format!("heliocentricLatitude:{name}"), move |_, t| {
            vsop87::heliocentric_latitude(body, t * 36525.0)
        });
        all.add(format!("heliocentricRadius:{name}"), move |_, t| {
            vsop87::heliocentric_radius(body, t * 36525.0)
        });
        all.add_vector(&format!("heliocentricRect:{name}"), axes, move |_, t| {
            vsop87::heliocentric_rect(body, t * 36525.0)
        });
    }
    all.add_vector("earthRect", axes, |ephemeris, t| {
        vsop87::earth_rect(ephemeris, t * 36525.0)
    });
    all.add("meanObliquityArcsec", |_, t| {
        frame::mean_obliquity_arcsec(t)
    });
    all.add("nutationDpsi", |ephemeris, t| {
        frame::nutation(ephemeris, t).dpsi
    });
    all.add("nutationDeps", |ephemeris, t| {
        frame::nutation(ephemeris, t).deps
    });
    all.add_vector("elpToEclipticOfDate", axes, |_, t| {
        frame::elp_to_ecliptic_of_date(
            elp::moon_elp_longitude(t),
            elp::moon_elp_latitude_coarse(t),
            elp::moon_elp_distance_coarse(t),
            t,
        )
    });
    // Every power from 0 to 5.
    let synthetic = [
        2.5, 0.25, 1.5, 0.0, -1.25, 1.1, -0.7, 1.0, 0.5, 2.2, 3.3, 2.0, -0.125, 0.9, -1.9, 3.0,
        0.0625, 1.4, 0.6, 4.0, -0.03125, 2.1, -0.2, 5.0,
    ];
    all.add("evaluateVsop:synthetic", move |_, t| {
        vsop87::evaluate_vsop(&synthetic, t / 10.0)
    });

    let seed = golden.get("seed").num() as u32;
    let samples = golden.get("samples").num() as usize;
    let epochs: Vec<f64> = Uniform::new(seed, golden.get("tMaxCenturies").num())
        .take(samples)
        .collect();
    let cases = golden.get("cases");
    let case_epochs: Vec<f64> = cases.get("_t").items().iter().map(|t| t.num()).collect();
    all.check(&golden, &epochs, cases, &case_epochs);
}

/// `positionAccessors` of `parity/goldens.src.ts`: sun, moon, planet, ayanamsa, topocentric and horizon.
#[test]
fn positions_are_bit_identical_to_typescript() {
    let axes = ["0", "1", "2"];
    let fields = ["longitude", "latitude", "distance"];
    let mut all = Accessors::default();
    all.add("getTropicalSunLongitude", |e, ms| {
        sun::get_tropical_sun_longitude(e, ms as i64)
    });
    all.add("getTropicalMoonLongitude", |e, ms| {
        moon::get_tropical_moon_longitude(e, ms as i64)
    });
    all.add("dateToJulianDay", |_, ms| {
        ayanamsa::date_to_julian_day(ms as i64)
    });
    all.add("getSiderealSunLongitude:lahiri", |e, ms| {
        sun::get_sidereal_sun_longitude(e, ms as i64, AyanamsaType::Lahiri).unwrap()
    });
    all.add("getSiderealMoonLongitude:lahiri", |e, ms| {
        moon::get_sidereal_moon_longitude(e, ms as i64, AyanamsaType::Lahiri).unwrap()
    });
    all.add_vector("getSunPosition", fields, |e, ms| {
        let p = sun::get_sun_position(e, ms as i64);
        [p.longitude, p.latitude, p.distance]
    });
    all.add_vector("getMoonPosition", fields, |e, ms| {
        let p = moon::get_moon_position(e, ms as i64);
        [p.longitude, p.latitude, p.distance]
    });
    all.add_vector("getMoonPositionForTrack", fields, |e, ms| {
        let p = moon::get_moon_position_for_track(e, ms as i64);
        [p.longitude, p.latitude, p.distance]
    });
    for (name, body) in [
        ("mercury", PlanetBody::Mercury),
        ("venus", PlanetBody::Venus),
        ("mars", PlanetBody::Mars),
        ("jupiter", PlanetBody::Jupiter),
        ("saturn", PlanetBody::Saturn),
    ] {
        all.add_vector(
            &format!("getPlanetPosition:{name}"),
            fields,
            move |e, ms| {
                let p = get_planet_position(e, body, ms as i64);
                [
                    get_tropical_planet_longitude(e, body, ms as i64),
                    p.latitude,
                    p.distance,
                ]
            },
        );
    }
    for &system in AyanamsaType::ALL {
        all.add(
            format!("computeAyanamsa:{}", system.as_str()),
            move |_, ms| ayanamsa::compute_ayanamsa(ms as i64, system).unwrap(),
        );
    }
    let gast = |e: &Ephemeris, ms: f64| {
        let tt_days = delta_t::tt_days_since_j2000(ms as i64);
        topocentric::gast_degrees(e, tt_days, topocentric::ut_days(ms as i64))
    };
    let pune = GeoLocation {
        elevation: Some(560.0),
        ..GeoLocation::new(18.5204, 73.8567)
    };
    // No elevation is 0.
    let polar = GeoLocation::new(78.2232, 15.6267);
    all.add("gastDegrees", gast);
    all.add("greenwichApparentSiderealDegrees", |e, ms| {
        topocentric::greenwich_apparent_sidereal_degrees(e, ms as i64)
    });
    for (name, place) in [("pune", pune), ("polar", polar)] {
        all.add_vector(&format!("observerVector:{name}"), axes, move |e, ms| {
            topocentric::observer_vector(
                place.latitude,
                place.longitude,
                place.elevation.unwrap_or(0.0),
                gast(e, ms),
            )
        });
        all.add(format!("sunAltitudeDegrees:{name}"), move |e, ms| {
            body_altitude_degrees(e, ms as i64, &place, HorizonBody::Sun)
        });
        all.add(format!("moonAltitudeDegrees:{name}"), move |e, ms| {
            body_altitude_degrees(e, ms as i64, &place, HorizonBody::Moon)
        });
        all.add(format!("isSunAboveHorizon:{name}"), move |e, ms| {
            f64::from(u8::from(is_sun_above_horizon(e, ms as i64, &place)))
        });
    }
    all.add_vector("eclipticToEquatorial", axes, |e, ms| {
        let p = moon::get_moon_position(e, ms as i64);
        let t = delta_t::julian_centuries_tt(ms as i64);
        topocentric::ecliptic_to_equatorial(e, p.longitude, p.latitude, p.distance, t)
    });
    all.add("altitudeDegrees:synthetic", move |e, ms| {
        topocentric::altitude_degrees([0.3, -0.7, 0.5], pune.latitude, pune.longitude, gast(e, ms))
    });

    let golden = read_golden("astronomy/positions-golden.json");
    let cases = nums(golden.get("caseInstants"));
    all.check(
        &golden,
        &golden_instants(&golden),
        golden.get("cases"),
        &cases,
    );

    let altitudes = nums(golden.get("refractionAltitudes"));
    let values = nums(golden.get("refractionValues"));
    assert!(altitudes.len() > 700 && altitudes.len() == values.len());
    for (&altitude, value) in altitudes.iter().zip(&values) {
        let got = topocentric::refraction_degrees(altitude);
        assert_eq!(got.to_bits(), value.to_bits(), "refraction at {altitude}");
    }
}

#[test]
fn longitude_cache_is_bit_identical_to_typescript() {
    let mut all = Accessors::default();
    for (name, mode) in [
        ("exact", LongitudeCacheMode::Exact),
        ("interpolated", LongitudeCacheMode::Interpolated),
    ] {
        type Read = fn(&LongitudeCache<'_>, i64) -> f64;
        let reads: [(&str, Read); 4] = [
            ("moon", |c, ms| c.get_moon(ms)),
            ("sun", |c, ms| c.get_sun(ms)),
            ("tropicalMoon", |c, ms| c.get_tropical_moon(ms)),
            ("tropicalSun", |c, ms| c.get_tropical_sun(ms)),
        ];
        for (body, read) in reads {
            all.add(format!("longitudeCache:{name}:{body}"), move |e, ms| {
                read(
                    &LongitudeCache::new(e, AyanamsaType::Lahiri, mode),
                    ms as i64,
                )
            });
        }
    }
    let golden = read_golden("astronomy/cache-golden.json");
    let cases = nums(golden.get("caseInstants"));
    all.check(
        &golden,
        &golden_instants(&golden),
        golden.get("cases"),
        &cases,
    );
}

#[test]
fn longitude_cache_keeps_exact_instants_and_shares_its_blocks() {
    let ephemeris = Ephemeris::new();
    let ms = 1_736_856_000_000;
    let exact = LongitudeCache::new(&ephemeris, AyanamsaType::Raman, LongitudeCacheMode::Exact);
    let first = exact.get_moon(ms);
    assert_eq!(exact.get_moon(ms), first);
    assert_ne!(exact.get_moon(ms + 1), first);
    // Four quantities at one instant are four entries.
    exact.get_sun(ms);
    exact.get_tropical_sun(ms);
    exact.get_tropical_moon(ms);
    assert_eq!((exact.hits(), exact.misses(), exact.size()), (1, 5, 5));

    let mode = LongitudeCacheMode::Interpolated;
    let one = LongitudeCache::new(&ephemeris, AyanamsaType::Lahiri, mode);
    let two = LongitudeCache::new(&ephemeris, AyanamsaType::Raman, mode);
    one.get_moon(ms);
    two.get_moon(ms + 1);
    two.get_tropical_moon(ms);
    two.get_tropical_sun(ms);
    assert_eq!((one.hits(), one.misses()), (0, 1));
    assert_eq!((two.hits(), two.misses(), two.size()), (2, 1, 2));
}

#[test]
fn a_date_past_the_range_of_javascript_is_refused() {
    let e = Ephemeris::new();
    let last = 8_640_000_000_000_000;
    let lahiri = AyanamsaType::Lahiri;
    for ms in [last + 1, -last - 1, i64::MAX, i64::MIN] {
        for result in [
            ayanamsa::compute_ayanamsa(ms, lahiri),
            sun::get_sidereal_sun_longitude(&e, ms, lahiri),
            moon::get_sidereal_moon_longitude(&e, ms, lahiri),
        ] {
            assert_eq!(result.unwrap_err().code(), PanchangErrorCode::InvalidDate);
        }
    }
    assert!(ayanamsa::compute_ayanamsa(last, lahiri).is_ok());
}
