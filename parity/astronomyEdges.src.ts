/** Corners of the rise and set, phase and eclipse searches: what no other golden of `astronomy/` has. */

import { LongitudeCache } from '../source/ts/src/astronomy/cache';
import {
  getEclipseDuringDay, getUpcomingLunarEclipse, getUpcomingSolarEclipse, isEclipseVisibleAnyPhase,
  type EclipseInfo, type SyzygyLongitudes,
} from '../source/ts/src/astronomy/eclipse';
import { searchMoonPhase } from '../source/ts/src/astronomy/lunation';
import { getSiderealMoonLongitude, getTropicalMoonLongitude } from '../source/ts/src/astronomy/moon';
import { computeMoonPhasesForYear, computeMoonPhasesInRange } from '../source/ts/src/astronomy/moonPhase';
import { getMoonrise, getMoonset } from '../source/ts/src/astronomy/moonrise';
import { boundingNewMoons, NewMoonCache } from '../source/ts/src/astronomy/newMoon';
import { canonicalDayEvents } from '../source/ts/src/astronomy/riseSetCache';
import { getSiderealSunLongitude, getTropicalSunLongitude } from '../source/ts/src/astronomy/sun';
import { computeSunrise, computeSunset } from '../source/ts/src/astronomy/sunrise';
import { trueObliquityRadians } from '../source/ts/src/astronomy/topocentric';
import type { GeoLocation } from '../source/ts/src/types/location';
import type { AyanamsaType } from '../source/ts/src/types/options';

const DAY = 86_400_000;
/** The last instant a `Date` holds, and the last the rise and set solver takes. */
const END = 8.64e15;
const SOLVABLE = 2 ** 52;

/** `invalid` for an Invalid Date, which a port has no value for. */
const time = (d: Date | null): number | 'invalid' | null => {
  if (d === null) return null;
  return Number.isNaN(d.getTime()) ? 'invalid' : d.getTime();
};

/** The value, or the code and text of the error. A plain error has its name for a code. */
function outcome(call: () => unknown): object {
  try {
    return { value: call() };
  } catch (e) {
    return { refused: [(e as { code?: string }).code ?? (e as Error).name, (e as Error).message] };
  }
}

const place = (at: GeoLocation): (number | null)[] => [at.latitude, at.longitude, at.elevation ?? null];

const PUNE: GeoLocation = { latitude: 18.52, longitude: 73.86, elevation: 560 };
const TROMSO: GeoLocation = { latitude: 69.6492, longitude: 18.9553 };
const POLE: GeoLocation = { latitude: 90, longitude: 0 };

/** The first sunrise at Pune whose solved instant is a whole millisecond, so that a search can start on it. */
function wholeSunrise(): number {
  for (let day = 20_000; day < 50_000; day++) {
    const found = canonicalDayEvents({ body: 'sun' }, 1, PUNE, day).find(Number.isInteger);
    if (found !== undefined) return found;
  }
  throw new Error('no sunrise on a whole millisecond');
}

function searches(): object[] {
  const june = Date.UTC(2025, 5, 21);
  const december = Date.UTC(2025, 11, 21);
  const sunrise = wholeSunrise();
  const functions = { computeSunrise, computeSunset, getMoonrise, getMoonset };
  const cases: [GeoLocation, number, number][] = [
    // A limit can have a fraction, or leave nothing to search.
    ...[0, 0.3, 0.75, 1.5, -0.5, -1, -2].map((limit) => [PUNE, june + 1234, limit] as [GeoLocation, number, number]),
    [TROMSO, june, 2], [TROMSO, june, 0.5], [TROMSO, june, 60], [TROMSO, december, 2], [TROMSO, december, 60],
    [POLE, june, 3], [POLE, december, 3], [{ latitude: -90, longitude: 180 }, june, 3],
    [{ latitude: 91, longitude: 0 }, june, 2], [{ latitude: 0, longitude: -180.5 }, june, 2],
    [{ latitude: 0, longitude: 0, elevation: -501 }, june, 2], [{ latitude: 0, longitude: 0, elevation: 8848 }, june, 2],
    [PUNE, sunrise - 1, 0.5], [PUNE, sunrise, 0.5], [PUNE, sunrise + 1, 0.5], [PUNE, sunrise - DAY / 4, 0.25],
    [PUNE, SOLVABLE - 3 * DAY, 0], [PUNE, SOLVABLE - 3 * DAY, 2], [PUNE, 3 * DAY - SOLVABLE, 2], [PUNE, -SOLVABLE, 2],
    [PUNE, END, 2], [PUNE, -END, 2], [PUNE, END + 1, 2],
  ];
  return Object.entries(functions).flatMap(([fn, f]) => cases.map(([at, from, limit]) => ({
    fn, place: place(at), from, limit, ...outcome(() => time(f(new Date(from), at, limit))),
  })));
}

const NEAR_THE_ENDS = [
  END, END - 1, END - DAY, END - 3 * DAY, END - 20 * DAY, END - 50 * DAY, END - 100 * DAY,
  -END, 1 - END, DAY - END, 3 * DAY - END, 20 * DAY - END, 50 * DAY - END, 100 * DAY - END,
];

function phases(): object[] {
  const search = (from: number, target: number, limit: number): object => (
    { target, from, limit, value: time(searchMoonPhase(target, new Date(from), limit)) });
  const from = Date.UTC(2025, 0, 10);
  const newMoon = searchMoonPhase(0, new Date(from), 45)!.getTime();
  return [
    // A limit at the instant found, and a start on it.
    ...[-2, -1, -0.5, 0, 0.5, 1, 2].map((ms) => search(from, 0, (newMoon - from + ms) / DAY)),
    ...[-2, -1, 0, 1, 2, 3].map((ms) => search(newMoon + ms, 0, 45)),
    ...[0, 90, 180, 359.5, -10, 400].flatMap((target) => [45, 12, 3.5, 0].map((limit) => search(0, target, limit))),
    ...NEAR_THE_ENDS.flatMap((from) => [0, 180].map((target) => search(from, target, 45))),
  ];
}

const bounds = (): object[] => NEAR_THE_ENDS.map((at) => ({
  at,
  ...outcome(() => {
    const { prev, next } = boundingNewMoons(new Date(at));
    return [time(prev), time(next)];
  }),
}));

/** One cache asked about the middle of six lunations, and about every millisecond around the end of each. */
function cachedBounds(): object[] {
  const cache = new NewMoonCache();
  const middle = Date.UTC(2025, 0, 14);
  return [0, 1, 2, 3, 4, 5].flatMap((month) => {
    const at = middle + month * 29.5 * DAY;
    const end = cache.bounding(new Date(at)).next.getTime();
    return [at, ...[-4, -3, -2, -1, 0, 1, 2, 3, 4].map((ms) => end + ms), at];
  }).map((at) => {
    const { prev, next } = cache.bounding(new Date(at));
    return { at, value: [time(prev), time(next)], hits: cache.hits };
  });
}

function phaseLists(): object[] {
  const [first, last] = [Date.UTC(1900, 0, 1), Date.UTC(2101, 0, 1) - 1];
  const list = (events: { phase: string; time: Date }[]) => events.map((e) => [e.phase, e.time.getTime()]);
  const [newMoon, , full] = computeMoonPhasesInRange(new Date(Date.UTC(2025, 0, 25)), new Date(Date.UTC(2025, 1, 20)))
    .map((e) => e.time.getTime());
  return [
    // Both ends count.
    ...[[newMoon, full], [newMoon! + 1, full! - 1], [5, 4], [first - 1, first], [last, last + 1], [first, first + 20 * DAY], [last - 20 * DAY, last], [0, 0]]
      .map(([start, end]) => ({
        start, end, ...outcome(() => list(computeMoonPhasesInRange(new Date(start!), new Date(end!)))),
      })),
    ...([[1899, 330], [1900, 840], [1900, -720], [2100, 'Asia/Kolkata'], [2101, 0], [2025, 841]] as const)
      .map(([year, timezone]) => ({ year, timezone, ...outcome(() => list(computeMoonPhasesForYear(year, { timezone }))) })),
  ];
}

const info = (e: EclipseInfo | null): object | null => (e === null ? null : {
  ...e, start: time(e.start), peak: time(e.peak), end: time(e.end), sutakStart: time(e.sutakStart), sutakEnd: time(e.sutakEnd),
});

function eclipses(): object[] {
  const out: object[] = [];
  const add = (fn: 'solar' | 'lunar', from: number, at: GeoLocation, within: number, lang: 'en' | 'hi'): EclipseInfo | null => {
    const search = fn === 'solar' ? getUpcomingSolarEclipse : getUpcomingLunarEclipse;
    let found: EclipseInfo | null = null;
    const result = outcome(() => {
      found = search(new Date(from), at, within, lang);
      return info(found);
    });
    out.push({
      fn, from, place: place(at), within, lang, ...result,
      anyPhase: found === null ? null : isEclipseVisibleAnyPhase(found, at),
    });
    return found;
  };
  // The deepest phase seen is at sunrise or sunset, not at the peak.
  const sites: GeoLocation[] = [
    PUNE, TROMSO, { latitude: -33.87, longitude: 151.21 }, { latitude: 40.71, longitude: -74.01 },
    { latitude: 64.15, longitude: -21.94 }, { latitude: -53.16, longitude: -70.91, elevation: 34 }, { latitude: -0, longitude: -0 },
  ];
  for (const at of sites) {
    let from = Date.UTC(1950, 0, 1);
    for (let kept = 0; kept < 6;) {
      const next = getUpcomingSolarEclipse(new Date(from), at, 40_000);
      if (next === null) break;
      if (!next.visibleFromLocation) {
        add('solar', next.start.getTime() - 3.25 * DAY, at, 5, kept % 2 === 0 ? 'en' : 'hi');
        kept++;
      }
      from = next.end.getTime() + DAY;
    }
  }
  // A total lunar eclipse from 20:11 to 02:22 UTC. The window is counted to its start; one under way counts too.
  const start = Date.UTC(2025, 2, 14, 3, 57);
  for (const from of [start - 2 * DAY, start, start + 3 * 3600_000, start + 7 * 3600_000]) {
    for (const within of [0, 0.5, 2, 2.1, 400]) add('lunar', from, PUNE, within, 'en');
  }
  for (const from of NEAR_THE_ENDS) for (const fn of ['solar', 'lunar'] as const) add(fn, from, PUNE, 60, 'en');
  add('solar', END + 1, PUNE, 5, 'en');
  add('lunar', END + 1, PUNE, 5, 'en');
  return out;
}

const DIRECT: SyzygyLongitudes = { tropicalMoon: getTropicalMoonLongitude, tropicalSun: getTropicalSunLongitude };

/** `never` holds the Moon still, `opposite` swaps new and full moon. */
const longitudes = (kind: string): SyzygyLongitudes | undefined => {
  if (kind === 'never') return { tropicalMoon: () => 10, tropicalSun: () => 0 };
  if (kind === 'opposite') return { ...DIRECT, tropicalMoon: (d) => getTropicalMoonLongitude(d) + 180 };
  if (kind === 'interpolated') {
    const cache = new LongitudeCache('lahiri', 'interpolated');
    return { tropicalMoon: (d) => cache.getTropicalMoon(d), tropicalSun: (d) => cache.getTropicalSun(d) };
  }
  return undefined;
};

function days(): object[] {
  const sites: GeoLocation[] = [PUNE, { latitude: 40.71, longitude: -74.01 }];
  // Eclipses of 2024 and 2025, and one each for the ends.
  const around = [Date.UTC(2024, 3, 8), Date.UTC(2025, 2, 14), Date.UTC(2025, 2, 29), Date.UTC(2025, 8, 7)];
  const starts = around.flatMap((day) => [-1.2, -0.7, -0.2, 0.05, 0.3, 0.8].map((part) => day + part * DAY));
  return ['direct', 'interpolated', 'never', 'opposite'].flatMap((kind) => sites.flatMap((at) => (
    [...starts, ...(kind === 'direct' ? [END - DAY, -END, END] : [])].map((sunrise) => ({
      longitudes: kind, place: place(at), sunrise, next: sunrise + DAY,
      ...outcome(() => info(getEclipseDuringDay(new Date(sunrise), new Date(sunrise + DAY), at, 'en', longitudes(kind)))),
    }))
  )));
}

export function astronomyEdgesGolden(): object {
  const instants = [Date.UTC(1900, 0, 1), -1, Date.UTC(2025, 2, 14, 6, 58, 44, 172), Date.UTC(2100, 11, 31), END, -END];
  const ayanamsas: AyanamsaType[] = ['lahiri', 'raman', 'krishnamurti', 'true-chitra', 'thirukanitham'];
  return {
    instants,
    trueObliquityRadians: instants.map((ms) => trueObliquityRadians(new Date(ms))),
    sidereal: Object.fromEntries(ayanamsas.map((type) => [type, {
      sun: instants.map((ms) => getSiderealSunLongitude(new Date(ms), type)),
      moon: instants.map((ms) => getSiderealMoonLongitude(new Date(ms), type)),
    }])),
    searches: searches(),
    phases: phases(),
    bounds: bounds(),
    cachedBounds: cachedBounds(),
    phaseLists: phaseLists(),
    eclipses: eclipses(),
    days: days(),
  };
}
