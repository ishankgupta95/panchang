import { ttDaysSinceJ2000 } from './deltaT';
import { getSunPosition } from './sun';
import { getPlanetPosition } from './planet';
import { gastDegrees, observerVector, altitudeDegrees, eclipticToEquatorial } from './topocentric';
import type { GeoLocation } from '../types/location';

/** The two whose asta ("setting", combustion) bars weddings and other samskaras. */
export type AstaBody = 'venus' | 'jupiter';

const DAY_MS = 86_400_000;
const J2000_UT_MS = /* @__PURE__ */ Date.UTC(2000, 0, 1, 12);
/** At one astronomical unit. */
const SUN_RADIUS_DEG = 0.26656;

/** Days the almanacs add on each side: Vriddhatva (old age) before the asta, Shishutva (childhood) after it. */
const DAYS_EACH_SIDE = 3;

const BODY = /* @__PURE__ */ new Float64Array(3);
const OBSERVER = /* @__PURE__ */ new Float64Array(3);

/** True altitude: no refraction. `parallax` is for the planet; the arcs below take the Sun's centre as seen from the Earth's. */
function trueAltitude(
  position: { longitude: number; latitude: number; distance: number },
  ms: number, location: GeoLocation, parallax: boolean,
): number {
  const ttDays = ttDaysSinceJ2000(new Date(ms));
  const gast = gastDegrees(ttDays, (ms - J2000_UT_MS) / DAY_MS);
  eclipticToEquatorial(position.longitude, position.latitude, position.distance, ttDays / 36525, BODY);
  if (parallax) {
    observerVector(location.latitude, location.longitude, 0, gast, OBSERVER);
    for (let i = 0; i < 3; i++) BODY[i] = (BODY[i] as number) - (OBSERVER[i] as number);
  }
  return altitudeDegrees(BODY, location.latitude, location.longitude, gast);
}

/**
 * How far the Sun's lower edge must be below the horizon for the planet to be seen on it, degrees: Schoch's arcus
 * visionis. Venus needs less in the evening before its inferior conjunction, when it is near and bright.
 */
function arcOfVision(body: AstaBody, evening: boolean, distanceAu: number): number {
  if (body === 'jupiter') return evening ? 7.4 : 9.3;
  return evening && distanceAu < 1 ? 5.2 : 6;
}

/** The planet's true altitude when the Sun reaches its arc of vision. Where the Sun never gets so low, its lowest point within the search is used. */
function altitudeInTwilight(
  body: AstaBody, evening: boolean, distanceAu: number, riseOrSetMs: number, location: GeoLocation,
): number {
  const sun = getSunPosition(new Date(riseOrSetMs));
  const sunAltitude = SUN_RADIUS_DEG / sun.distance - arcOfVision(body, evening, distanceAu);
  let light = evening ? riseOrSetMs - 3_600_000 : riseOrSetMs + 3_600_000;
  let dark = evening ? riseOrSetMs + 9_000_000 : riseOrSetMs - 9_000_000;
  for (let i = 0; i < 16; i++) {
    const mid = Math.floor((light + dark) / 2);
    if (trueAltitude(getSunPosition(new Date(mid)), mid, location, false) > sunAltitude) light = mid;
    else dark = mid;
  }
  return trueAltitude(getPlanetPosition(body, new Date(dark)), dark, location, true);
}

/**
 * The best altitude the Hindu day gives: at dusk when the planet is east of the Sun, else at the dawn that ends the day.
 * Seen when not negative; 90 when it is too far from the Sun to ask. Near its inferior conjunction Venus can stand far
 * enough north of the Sun to be seen on the other side, so both are asked.
 */
function bestAltitude(body: AstaBody, sunsetMs: number, sunriseMs: number, location: GeoLocation): number {
  const at = new Date(sunsetMs);
  const planet = getPlanetPosition(body, at);
  const elongation = ((planet.longitude - getSunPosition(at).longitude + 540) % 360) - 180;
  if (Math.abs(elongation) > 40) return 90;

  const evening = elongation > 0;
  const altitude = altitudeInTwilight(body, evening, planet.distance, evening ? sunsetMs : sunriseMs, location);
  if (altitude >= 0 || body !== 'venus' || planet.distance > 1) return altitude;
  return Math.max(
    altitude, altitudeInTwilight(body, !evening, planet.distance, evening ? sunriseMs : sunsetMs, location),
  );
}

/**
 * Whether the planet's asta, or the three days on either side of it, touches the Hindu day from this sunset's sunrise to
 * the next one. The asta runs from the planet's last sight before conjunction to its first after, so it touches the day
 * when the planet is unseen on it or on a neighbour; hence a reach of one day more.
 */
export function isAstaDay(body: AstaBody, sunset: Date, nextSunrise: Date, location: GeoLocation): boolean {
  const altitude = (day: number): number => bestAltitude(
    body, sunset.getTime() + day * DAY_MS, nextSunrise.getTime() + day * DAY_MS, location,
  );
  const today = altitude(0);
  if (today < 0) return true;
  // No planet comes this much closer to the horizon in the days that count.
  if (today > 15) return false;
  for (let day = 1; day <= DAYS_EACH_SIDE + 1; day++) {
    if (altitude(-day) < 0 || altitude(day) < 0) return true;
  }
  return false;
}
