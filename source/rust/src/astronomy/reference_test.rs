//! Against `testdata/reference/`: JPL Horizons, the US Naval Observatory and NASA's eclipse canon, which
//! do not come from the TypeScript. The bounds are the TypeScript's own.

use super::delta_t::{delta_t_seconds, tt_days_since_j2000, J2000_MS};
use super::eclipse::{get_upcoming_lunar_eclipse, get_upcoming_solar_eclipse};
use super::eclipse_geometry::{
    find_local_solar_eclipse, find_lunar_eclipse, solar_view_at, LocalSolarEclipse,
};
use super::ephemeris::Ephemeris;
use super::frame::AU_KM;
use super::lunation::search_moon_phase;
use super::moon::{get_moon_position, get_tropical_moon_longitude};
use super::moonrise::{get_moonrise, get_moonset};
use super::planet::{get_tropical_planet_longitude, PlanetBody};
use super::sun::{get_sun_position, get_tropical_sun_longitude};
use super::sunrise::{compute_sunrise, compute_sunset};
use super::topocentric::{ecliptic_to_equatorial, EARTH_EQUATORIAL_RADIUS_KM};
use crate::json::Json;
use crate::testing::{read_test_data, Errors};
use crate::types::{EclipseInfo, GeoLocation, Language, PanchangErrorCode};
use crate::utils::math::hypot;
use crate::utils::timezone::utc_date_ms;

const DAY: i64 = 86_400_000;
const J2000_JD: f64 = 2_451_545.0;

fn read(name: &str) -> Json {
    Json::parse(&read_test_data(&format!("reference/{name}.json"))).unwrap()
}

fn nums(list: &Json) -> Vec<f64> {
    list.items().iter().map(Json::num).collect()
}

fn utc_of_tt(jd_tt: f64) -> i64 {
    let tt_days = jd_tt - J2000_JD;
    let mut ms = J2000_MS as f64 + tt_days * DAY as f64;
    for _ in 0..3 {
        ms += (tt_days - tt_days_since_j2000(ms as i64)) * DAY as f64;
    }
    ms as i64
}

/// Seconds from a Julian date of TT to `ms`.
fn seconds_after_tt(ms: i64, jd_tt: f64) -> f64 {
    (tt_days_since_j2000(ms) + J2000_JD - jd_tt) * 86400.0
}

/// A civil date and a time such as `06:23`, at an offset from UTC.
fn local(date: &str, time: &str, offset_hours: f64) -> i64 {
    let date: Vec<i32> = date.split('-').map(|x| x.parse().unwrap()).collect();
    let (hours, minutes) = time.split_once(':').unwrap();
    let minutes = hours.parse::<i64>().unwrap() * 60 + minutes.parse::<i64>().unwrap();
    utc_date_ms(date[0], date[1] - 1, date[2]) + minutes * 60_000
        - (offset_hours * 3_600_000.0) as i64
}

fn at(latitude: f64, longitude: f64) -> GeoLocation {
    GeoLocation {
        latitude,
        longitude,
        elevation: None,
    }
}

fn place(of: &Json) -> GeoLocation {
    at(of.get("latitude").num(), of.get("longitude").num())
}

#[test]
fn delta_t_against_horizons() {
    let horizons = read("horizons-deltat");
    let (years, seconds) = (
        nums(horizons.get("year")),
        nums(horizons.get("deltaTSeconds")),
    );
    let mut errors = Errors::default();
    for ((jd, year), seconds) in nums(horizons.get("jd")).iter().zip(years).zip(seconds) {
        // Later leap seconds are not known, and Horizons holds the last.
        if year <= 2010.0 {
            let ms = ((jd - 2_440_587.5) * DAY as f64) as i64;
            errors.add("ΔT, s", delta_t_seconds(ms) - seconds);
        }
    }
    errors.check("ΔT, s", 1.0);
    assert_eq!(errors.count("ΔT, s"), 12);
}

#[test]
fn positions_against_horizons() {
    let horizons = read("horizons-positions");
    assert_eq!(horizons.get("timeScale").str(), "TT");
    let instants: Vec<i64> = nums(horizons.get("jdTt"))
        .into_iter()
        .map(utc_of_tt)
        .collect();
    assert_eq!(instants.len(), 250);
    let e = Ephemeris::new();
    let check = |body: &str, part: &str, bound: f64, f: &dyn Fn(i64) -> f64| {
        let rows = horizons.get("positions").get(body).items();
        assert_eq!(rows.len(), instants.len());
        let mut errors = Errors::default();
        for (&ms, row) in instants.iter().zip(rows) {
            let d = (f(ms) - row.get(part).num()).rem_euclid(360.0);
            errors.add("arcsec", (if d > 180.0 { d - 360.0 } else { d }) * 3600.0);
        }
        errors.check("arcsec", bound);
    };
    check("Sun", "elon", 0.5, &|ms| get_tropical_sun_longitude(&e, ms));
    check("Moon", "elon", 1.6, &|ms| {
        get_tropical_moon_longitude(&e, ms)
    });
    check("Sun", "elat", 1.5, &|ms| get_sun_position(&e, ms).latitude);
    check("Moon", "elat", 2.0, &|ms| {
        get_moon_position(&e, ms).latitude
    });
    for (name, body, bound) in [
        ("Mercury", PlanetBody::Mercury, 0.7),
        ("Venus", PlanetBody::Venus, 1.5),
        ("Mars", PlanetBody::Mars, 2.0),
        ("Jupiter", PlanetBody::Jupiter, 1.2),
        ("Saturn", PlanetBody::Saturn, 1.2),
    ] {
        check(name, "elon", bound, &|ms| {
            get_tropical_planet_longitude(&e, body, ms)
        });
    }
}

#[test]
fn rise_and_set_against_the_naval_observatory() {
    let usno = read("usno-riseset");
    let rows = usno.get("rows").items();
    assert_eq!(rows.len(), 72);
    let polar = |row: &&Json| row.get("latitude").num().abs() >= 80.0;
    assert!(rows.iter().any(|row| polar(&row)));
    let e = Ephemeris::new();
    let found = |event: &str, start: i64, place: &GeoLocation| {
        let got = match event {
            "sunrise" => compute_sunrise(&e, start, place, 2.0).map(Some),
            "sunset" => compute_sunset(&e, start, place, 2.0).map(Some),
            "moonrise" => get_moonrise(&e, start, place, 2.0),
            _ => get_moonset(&e, start, place, 2.0),
        };
        let none = [PanchangErrorCode::NoSunrise, PanchangErrorCode::NoSunset];
        match got {
            Ok(ms) => ms.filter(|ms| (start..start + DAY).contains(ms)),
            Err(error) => {
                assert!(none.contains(&error.code()), "{error}");
                None
            }
        }
    };
    let errors = Errors::over(rows, |row, errors| {
        let (date, offset) = (row.get("date").str(), row.get("tz").num());
        let start = local(date, "00:00", offset);
        for (event, body) in [
            ("sunrise", "Sun, s"),
            ("sunset", "Sun, s"),
            ("moonrise", "Moon, s"),
            ("moonset", "Moon, s"),
        ] {
            let got = found(event, start, &place(row));
            let published = match row.get(event) {
                Json::Null => None,
                time => Some(local(date, time.str(), offset)),
            };
            assert_eq!(got.is_some(), published.is_some(), "{event} of {row:?}");
            if let (Some(got), Some(published)) = (got, published) {
                errors.add(body, (got - published) as f64 / 1000.0);
            }
        }
    });
    for body in ["Sun, s", "Moon, s"] {
        errors.check(body, 60.0);
        assert!(errors.mean(body).abs() < 10.0);
    }
    assert_eq!(errors.count("Sun, s") + errors.count("Moon, s"), 236);
}

#[test]
fn lunar_eclipses_against_the_canon() {
    let canon = read("nasa-eclipses");
    let rows = canon.get("lunar").items();
    assert_eq!(rows.len(), 457);
    let delhi = at(28.6139, 77.2090);
    let e = Ephemeris::new();
    let errors = Errors::over(rows, |row, errors| {
        let num = |key: &str| row.get(key).num();
        let greatest = utc_of_tt(num("jdGreatestTt"));
        let kind = match row.get("kind").str() {
            "T" => "total",
            "P" => "partial",
            _ => "penumbral",
        };
        let opposition = search_moon_phase(&e, 180.0, greatest - 3 * DAY, 8.0).unwrap();
        let eclipse = find_lunar_eclipse(&e, opposition).unwrap_or_else(|| panic!("{row:?}"));
        assert_eq!(eclipse.kind.as_str(), kind, "{row:?}");
        errors.add(
            "peak, s",
            seconds_after_tt(eclipse.peak, num("jdGreatestTt")),
        );
        errors.add(
            "penumbral magnitude",
            eclipse.penumbral_magnitude - num("penumbralMagnitude"),
        );
        errors.add(
            "umbral magnitude",
            eclipse.umbral_magnitude - num("umbralMagnitude"),
        );
        let mut duration = |name: &'static str, begin: Option<i64>, end: Option<i64>, want: f64| {
            if let (Some(begin), Some(end), true) = (begin, end, want > 0.0) {
                errors.add(name, (end - begin) as f64 / 60_000.0 - want);
            }
        };
        duration(
            "penumbral, min",
            Some(eclipse.penumbral_begin),
            Some(eclipse.penumbral_end),
            num("penumbralDurationMin"),
        );
        duration(
            "partial, min",
            eclipse.partial_begin,
            eclipse.partial_end,
            num("partialDurationMin"),
        );
        duration(
            "total, min",
            eclipse.total_begin,
            eclipse.total_end,
            num("totalDurationMin"),
        );

        let from = greatest - 3 * DAY;
        let info = get_upcoming_lunar_eclipse(&e, from, &delhi, 6.0, Language::En)
            .unwrap()
            .unwrap_or_else(|| panic!("{row:?}"));
        assert!((info.peak.ms() - greatest).abs() < DAY);
        let (magnitude, umbral) = (info.magnitude, num("umbralMagnitude"));
        errors.add("published magnitude", magnitude - umbral);
        assert!((0.0..=1.0).contains(&info.obscuration));
        if magnitude < 0.0 {
            errors.add("negative", 0.0);
        }
        if magnitude > 1.0 {
            errors.add("above one", 0.0);
        }
        // So near to touching that the two sources can disagree on the kind.
        if umbral.abs() < 0.002 || (umbral - 1.0).abs() < 0.002 {
            errors.add("boundary", 0.0);
        } else {
            let implied = if magnitude >= 1.0 {
                "total"
            } else if magnitude > 0.0 {
                "partial"
            } else {
                "penumbral"
            };
            assert_eq!(implied, kind, "{row:?}");
        }
        if kind == "penumbral" {
            assert_eq!(info.obscuration, 0.0);
        }
        if kind == "partial" && umbral > 0.05 && umbral < 0.95 {
            // An area, not a diameter.
            assert_ne!(info.obscuration, magnitude);
            let less = info.obscuration < magnitude;
            errors.add(if less { "less area" } else { "more area" }, 0.0);
        }
    });
    errors.check("peak, s", 4.5);
    errors.check("penumbral magnitude", 0.0004);
    errors.check("umbral magnitude", 0.0007);
    errors.check("penumbral, min", 1.2);
    errors.check("partial, min", 0.5);
    errors.check("total, min", 1.1);
    errors.check("published magnitude", 0.0007);
    assert_eq!(
        (errors.count("negative"), errors.count("above one")),
        (169, 166)
    );
    assert!(errors.count("boundary") < 10);
    assert!(errors.count("less area") > 0 && errors.count("more area") > 0);
}

/// How far the Moon's shadow axis passes from the Earth's centre, in Earth radii.
fn shadow_axis_distance(e: &Ephemeris, ms: i64) -> f64 {
    let t = tt_days_since_j2000(ms) / 36525.0;
    let (sun, moon) = (get_sun_position(e, ms), get_moon_position(e, ms));
    let s = ecliptic_to_equatorial(e, sun.longitude, sun.latitude, sun.distance, t);
    let distance = moon.distance / AU_KM;
    let m = ecliptic_to_equatorial(e, moon.longitude, moon.latitude, distance, t);
    let d = [m[0] - s[0], m[1] - s[1], m[2] - s[2]];
    let length = hypot(d[0], d[1], d[2]);
    let u = d.map(|x| x / length);
    let along = m[0] * u[0] + m[1] * u[1] + m[2] * u[2];
    let p = [
        m[0] - along * u[0],
        m[1] - along * u[1],
        m[2] - along * u[2],
    ];
    hypot(p[0], p[1], p[2]) * AU_KM / EARTH_EQUATORIAL_RADIUS_KM
}

/// Where `f` is least within `reach` of `centre`, to a tenth of a second.
fn least(f: impl Fn(i64) -> f64, centre: i64, reach: i64) -> i64 {
    let mut best = (f(centre), centre);
    let mut span = reach;
    for step in [60_000, 2_000, 100] {
        let middle = best.1;
        for ms in (middle - span..=middle + span).step_by(step) {
            let value = f(ms);
            if value < best.0 {
                best = (value, ms);
            }
        }
        span = step as i64;
    }
    best.1
}

#[test]
fn solar_eclipses_against_the_canon() {
    let canon = read("nasa-eclipses");
    let rows = canon.get("solar").items();
    assert_eq!(rows.len(), 452);
    let e = Ephemeris::new();
    let errors = Errors::over(rows, |row, errors| {
        let num = |key: &str| row.get(key).num();
        let greatest = utc_of_tt(num("jdGreatestTt"));

        let peak = least(|ms| shadow_axis_distance(&e, ms), greatest, 1_800_000);
        errors.add("gamma", shadow_axis_distance(&e, peak) - num("gamma").abs());
        errors.add("peak, s", seconds_after_tt(peak, num("jdGreatestTt")));

        let place = at(num("greatestLatitude"), num("greatestLongitude"));
        let conjunction = search_moon_phase(&e, 0.0, greatest - 2 * DAY, 5.0).unwrap();
        let eclipse =
            find_local_solar_eclipse(&e, conjunction, &place).unwrap_or_else(|| panic!("{row:?}"));
        let altitude = num("greatestSunAltitude");
        errors.add("altitude, deg", eclipse.peak_altitude - altitude);
        if (num("magnitude") - 1.0).abs() < 0.025 {
            // The place is rounded to a degree, which can decide between total and annular.
            errors.add("nearly central", 0.0);
            return;
        }
        let kinds: &[&str] = match row.get("kind").str() {
            "T" => &["total"],
            "A" => &["annular"],
            "H" => &["total", "annular"],
            _ => &["partial"],
        };
        assert!(kinds.contains(&eclipse.kind.as_str()), "{row:?}");
        let partial = row.get("kind").str() == "P";
        if !partial && altitude < 5.0 {
            errors.add("central and grazing", 0.0);
            return;
        }
        // The canon gives a central eclipse the ratio of the diameters.
        let view = solar_view_at(&e, eclipse.peak, &place);
        let ours = if partial {
            eclipse.magnitude
        } else {
            view.moon_semidiameter / view.sun_semidiameter
        };
        errors.add("magnitude", ours - num("magnitude"));
    });
    errors.check("gamma", 0.0002);
    errors.check("peak, s", 3.0);
    errors.check("altitude, deg", 1.2);
    errors.check("magnitude", 0.002);
    let count = |name: &str| errors.count(name);
    assert_eq!(count("magnitude"), 376);
    assert_eq!(count("nearly central"), 72);
    assert_eq!(count("central and grazing"), 4);
}

/// Every city with each of its eclipses.
fn local_rows(cities: &Json) -> Vec<(&Json, &Json)> {
    let sites = cities.get("sites").items();
    assert_eq!(sites.len(), 10);
    let rows: Vec<_> = sites
        .iter()
        .flat_map(|site| site.get("eclipses").items().iter().map(move |r| (site, r)))
        .collect();
    assert_eq!(rows.len(), 788);
    rows
}

fn noon(site: &Json, row: &Json) -> i64 {
    let offset = site.get("utcOffsetHours").num();
    local(row.get("date").str(), "12:00", offset)
}

fn local_eclipse(e: &Ephemeris, site: &Json, row: &Json) -> Option<LocalSolarEclipse> {
    let conjunction = search_moon_phase(e, 0.0, noon(site, row) - 2 * DAY, 5.0)?;
    find_local_solar_eclipse(e, conjunction, &place(site))
}

#[test]
fn local_solar_eclipses_against_the_catalogue() {
    let cities = read("nasa-eclipse-local");
    let e = Ephemeris::new();
    let errors = Errors::over(&local_rows(&cities), |&(site, row), errors| {
        let offset = site.get("utcOffsetHours").num();
        let eclipse = local_eclipse(&e, site, row).unwrap_or_else(|| panic!("{row:?}"));
        // A flag says the time is of sunrise or sunset, not of the contact.
        let after = |ms: i64, key: &str| {
            (row.get(&format!("{key}Flag")).str() == "").then(|| {
                let published = local(row.get("date").str(), row.get(key).str(), offset);
                (ms - published) as f64 / 1000.0
            })
        };
        for (name, ms, key) in [
            ("first contact, s", eclipse.partial_begin, "begins"),
            ("last contact, s", eclipse.partial_end, "ends"),
        ] {
            errors.add(
                if after(ms, key).is_some() {
                    name
                } else {
                    "clipped"
                },
                after(ms, key).unwrap_or(0.0),
            );
        }
        let Some(seconds) = after(eclipse.peak, "maximum") else {
            errors.add("clipped", 0.0);
            return;
        };
        errors.add("maximum, s", seconds);
        let known = row.get("date").str() < "2003";
        let era = if known {
            "until 2002, s"
        } else {
            "from 2003, s"
        };
        errors.add(era, seconds);
        for (name, got, key) in [
            ("altitude, deg", eclipse.peak_altitude, "sunAltitudeDeg"),
            ("azimuth, deg", eclipse.peak_azimuth, "sunAzimuthDeg"),
            ("magnitude", eclipse.magnitude, "magnitude"),
            ("obscuration", eclipse.obscuration, "obscuration"),
        ] {
            errors.add(name, got - row.get(key).num());
        }
    });
    errors.check("first contact, s", 80.0);
    errors.check("maximum, s", 80.0);
    errors.check("last contact, s", 80.0);
    errors.check("altitude, deg", 0.8);
    errors.check("azimuth, deg", 0.8);
    errors.check("magnitude", 0.004);
    errors.check("obscuration", 0.004);
    errors.check("until 2002, s", 50.0);
    assert!(errors.mean("until 2002, s").abs() < 2.0);
    // The catalogue guessed a larger ΔT for years that were still to come.
    assert!((5.0..30.0).contains(&errors.mean("from 2003, s")));
    assert_eq!(errors.count("clipped"), 370);
}

#[test]
fn published_solar_eclipses_against_the_catalogue() {
    let cities = read("nasa-eclipse-local");
    let e = Ephemeris::new();
    let find = |from: i64, site: &Json| -> Option<EclipseInfo> {
        get_upcoming_solar_eclipse(&e, from, &place(site), 4.0, Language::En).unwrap()
    };
    let errors = Errors::over(&local_rows(&cities), |&(site, row), errors| {
        let info = find(noon(site, row) - 2 * DAY, site).unwrap_or_else(|| panic!("{row:?}"));
        let kind = match row.get("localType").str().to_lowercase().as_str() {
            "p" => "partial",
            "a" => "annular",
            "t" => "total",
            other => panic!("{other}"),
        };
        assert_eq!(info.subtype.as_str(), kind, "{row:?}");
        assert!(!info.description.contains("not visible"));
        if row.get("maximumFlag").str() == "" {
            let first = &cities.get("sites").items()[0];
            if std::ptr::eq(site, first) {
                let maximum = local(
                    row.get("date").str(),
                    row.get("maximum").str(),
                    site.get("utcOffsetHours").num(),
                );
                assert!((info.peak.ms() - maximum).abs() < 6 * 3_600_000);
                errors.add("magnitude", info.magnitude - row.get("magnitude").num());
                errors.add(
                    "obscuration",
                    info.obscuration - row.get("obscuration").num(),
                );
            }
        } else {
            // Described as seen at sunrise or sunset, which is what the catalogue has then.
            let (before, _) = info.description.split_once('%').unwrap();
            let percent: f64 = before.rsplit(' ').next().unwrap().parse().unwrap();
            errors.add(
                "as seen, percent",
                percent - row.get("obscuration").num() * 100.0,
            );
        }
    });
    errors.check("magnitude", 0.004);
    errors.check("obscuration", 0.004);
    errors.check("as seen, percent", 6.0);
    assert_eq!(errors.count("magnitude"), 66);
    assert_eq!(errors.count("as seen, percent"), 126);
}

#[test]
fn an_eclipse_the_catalogue_does_not_list_is_not_seen() {
    let (cities, canon) = (read("nasa-eclipse-local"), read("nasa-eclipses"));
    let site = |name: &str| {
        let mut sites = cities.get("sites").items().iter();
        sites.find(|s| s.get("name").str() == name).unwrap()
    };
    let row_of = |site: &Json, date: &str| {
        let mut rows = site.get("eclipses").items().iter();
        rows.find(|r| r.get("date").str() == date).cloned()
    };
    let e = Ephemeris::new();

    let sydney = site("Sydney, Australia");
    let row = row_of(sydney, "2028-07-22").unwrap();
    assert_eq!(row.get("localType").str(), "t");
    let eclipse = local_eclipse(&e, sydney, &row).unwrap();
    assert_eq!(eclipse.kind.as_str(), "total");

    let london = site("London, England");
    let unlisted: Vec<&Json> = canon
        .get("solar")
        .items()
        .iter()
        .filter(|row| {
            let date = row.get("date").str();
            ("1901".."2000").contains(&date) && row_of(london, date).is_none()
        })
        .collect();
    assert!(unlisted.len() > 40);
    // As far as the TypeScript goes. The catalogue leaves out 1956-12-02, which ends with the Sun a
    // quarter of a degree up.
    for row in unlisted.into_iter().take(60) {
        let greatest = utc_of_tt(row.get("jdGreatestTt").num());
        let conjunction = search_moon_phase(&e, 0.0, greatest - 2 * DAY, 5.0).unwrap();
        if let Some(found) = find_local_solar_eclipse(&e, conjunction, &place(london)) {
            let seen = found.begin_altitude > 0.0 || found.end_altitude > 0.0;
            assert!(!seen, "{row:?}");
        }
    }
}
