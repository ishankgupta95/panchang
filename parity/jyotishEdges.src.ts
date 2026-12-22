/** Corners of jyotish that no other golden has: polar places, the ends of the years, bad input, charts made by hand. */

import { createHash } from 'node:crypto';

import { computeArgala } from '../source/ts/src/jyotish/argala';
import { computeArudhas } from '../source/ts/src/jyotish/arudha';
import { computeAshtakavarga } from '../source/ts/src/jyotish/ashtakavarga';
import { computeAspects } from '../source/ts/src/jyotish/aspects';
import { computeBhava } from '../source/ts/src/jyotish/bhava';
import { computeNavamsa, computeRashiChart } from '../source/ts/src/jyotish/charts';
import {
  computeAshtottariDasha, computeCharaDasha, computeNarayanDasha, computeVimshottariDasha,
  computeVimshottariDashaFromBirth, computeYoginiDasha,
} from '../source/ts/src/jyotish/dasha';
import {
  computeKaalSarp, computeMangalCompatibility, computeMangalDosha, computePitruDosha,
} from '../source/ts/src/jyotish/doshas';
import { computeJaiminiKarakas } from '../source/ts/src/jyotish/karakas';
import { computeKpCuspalSubLords, computeKpSignificators, computeKpSubLord } from '../source/ts/src/jyotish/kpSubLord';
import { computeBhavaLagna, computeGhatiLagna, computeHoraLagna, computeSripatiLagna } from '../source/ts/src/jyotish/lagna';
import { computeAshtakoot } from '../source/ts/src/jyotish/matching';
import { computePathuPorutham } from '../source/ts/src/jyotish/pathuPorutham';
import { computePrashnaChart } from '../source/ts/src/jyotish/prashna';
import { computeSadeSati } from '../source/ts/src/jyotish/sadeSati';
import { computeBhavaBala, computeShadbala } from '../source/ts/src/jyotish/shadbala';
import { computeTithiPravesha } from '../source/ts/src/jyotish/tithiPravesha';
import { computeUpagrahas } from '../source/ts/src/jyotish/upagrahas';
import { computeVarshaphala } from '../source/ts/src/jyotish/varshaphala';
import { computeYogas } from '../source/ts/src/jyotish/yogas';
import type { NatalMoon } from '../source/ts/src/jyotish/matching';
import type { BirthChart, GrahaName } from '../source/ts/src/types/jyotish';
import type { GeoLocation } from '../source/ts/src/types/location';

const PUNE: GeoLocation = { latitude: 18.52, longitude: 73.86, elevation: 560 };
const TROMSO: GeoLocation = { latitude: 69.6492, longitude: 18.9553 };
const AS_OF = Date.UTC(2026, 7, 23);

type Calls = Record<string, () => unknown>;

/**
 * Whether a value has a hole: something JSON would leave out or write as null, but which is not null. What the caller
 * gave and only gets back, in `given`, is none, and nor is a stray key of an array, which JSON never shows.
 */
function hasHole(value: unknown, given: readonly unknown[]): boolean {
  if (given.includes(value)) return false;
  if (value === undefined || (typeof value === 'number' && !Number.isFinite(value))) return true;
  if (value instanceof Date) return Number.isNaN(value.getTime());
  if (Array.isArray(value)) return Array.from(value).some((v) => hasHole(v, given));
  return typeof value === 'object' && value !== null && Object.values(value).some((v) => hasHole(v, given));
}

/**
 * The SHA-256 of the value's JSON, or `refused` with the code and text of the error. A plain error has its name for a
 * code, and a value with a hole has `hole`: for both of these a port must give `INVALID_INPUT`.
 */
function outcomes(calls: Calls, given: readonly unknown[] = []): object {
  return Object.fromEntries(Object.entries(calls).map(([name, call]) => {
    try {
      const value = call();
      if (hasHole(value, given)) return [name, { refused: ['hole', ''] }];
      return [name, createHash('sha256').update(JSON.stringify(value)).digest('hex')];
    } catch (e) {
      return [name, { refused: [(e as { code?: string }).code ?? (e as Error).name, (e as Error).message] }];
    }
  }));
}

/** JSON has no NaN and no Infinity. */
const written = (value: number): number | string => (Number.isFinite(value) ? value : String(value));

function births(): object[] {
  const first = Date.UTC(1900, 0, 1);
  const last = Date.UTC(2101, 0, 1) - 1;
  const cases: [GeoLocation, number][] = [
    [PUNE, first], [PUNE, last], [PUNE, first - 1], [PUNE, last + 1], [PUNE, NaN],
    // Before 1970 a fraction of a millisecond is cut towards zero, not down.
    [PUNE, Date.UTC(1969, 11, 31, 23, 59, 59, 999)],
    [TROMSO, Date.UTC(2025, 5, 21, 10)], [TROMSO, Date.UTC(2025, 11, 21, 10)], [TROMSO, Date.UTC(2025, 2, 21, 10)],
    [{ latitude: 90, longitude: 0 }, Date.UTC(2025, 2, 21, 10)], [{ latitude: -90, longitude: 0 }, Date.UTC(1950, 8, 1)],
    [{ latitude: -54.8019, longitude: -68.303 }, Date.UTC(1984, 11, 21, 3)],
    [{ latitude: 0, longitude: 180 }, Date.UTC(1999, 11, 31, 23, 59)], [{ latitude: 0, longitude: -180 }, Date.UTC(2000, 1, 29, 12)],
    [{ latitude: 90.5, longitude: 0 }, 0], [{ latitude: 0, longitude: -181 }, 0],
  ];
  return cases.map(([location, at]) => {
    const birth = new Date(at);
    const asOfDate = new Date(AS_OF);
    return {
      location, at: written(at), ...outcomes({
        rashiChart: () => computeRashiChart(birth, location),
        navamsa: () => computeNavamsa(birth, location),
        horaLagna: () => computeHoraLagna(birth, location, 'lahiri', 'en'),
        ghatiLagna: () => computeGhatiLagna(birth, location, 'lahiri', 'en'),
        bhavaLagna: () => computeBhavaLagna(birth, location, 'lahiri', 'en'),
        sripatiCusps: () => computeSripatiLagna(birth, location, 'lahiri', 'en', { includeCusps: true }),
        placidus: () => computeBhava(birth, location, { houseSystem: 'placidus-kp' }),
        shadbala: () => computeShadbala(birth, location),
        bhavaBala: () => computeBhavaBala(birth, location),
        upagrahas: () => computeUpagrahas(birth, location),
        vimshottari: () => computeVimshottariDashaFromBirth(birth, 'lahiri', asOfDate),
        chara: () => computeCharaDasha(birth, location, 'lahiri', asOfDate),
        narayan: () => computeNarayanDasha(birth, location, 'lahiri', { duration: 'variable', asOfDate }),
        varshaphala: () => computeVarshaphala(birth, 1, location),
        tithiPravesha: () => computeTithiPravesha(birth, 1, location),
        kpCuspal: () => computeKpCuspalSubLords(birth, location),
        prashna: () => computePrashnaChart(birth, location),
      }),
    };
  });
}

/** What to change in a good chart. A planet stands in `planets` and `byPlanet`, and changes in both. */
interface Edit {
  drop?: GrahaName[];
  lagna?: number;
  planet?: GrahaName;
  house?: number;
  rashi?: number;
  longitude?: number;
}

function edited(chart: BirthChart, edit: Edit): BirthChart {
  const out = structuredClone(chart);
  if (edit.lagna !== undefined) out.lagna.rashi.index = edit.lagna;
  if (edit.planet !== undefined) {
    const placement = out.byPlanet[edit.planet];
    if (edit.house !== undefined) placement.house = edit.house;
    if (edit.rashi !== undefined) placement.rashi.index = edit.rashi;
    if (edit.longitude !== undefined) placement.longitude = edit.longitude;
  }
  for (const planet of edit.drop ?? []) {
    out.planets = out.planets.filter((p) => p.planet !== planet);
    delete (out.byPlanet as Partial<BirthChart['byPlanet']>)[planet];
  }
  return out;
}

const HANDMADE_BIRTH = Date.UTC(1995, 7, 15, 5, 30);

function handmade(): object[] {
  const good = computeRashiChart(new Date(HANDMADE_BIRTH), PUNE);
  const all: GrahaName[] = ['Sun', 'Moon', 'Mars', 'Mercury', 'Jupiter', 'Venus', 'Saturn', 'Rahu', 'Ketu'];
  const edits: Edit[] = [
    {}, ...all.map((planet) => ({ drop: [planet] })), { drop: all }, { drop: ['Rahu', 'Ketu'] },
    { lagna: -1 }, { lagna: 12 }, { lagna: 14 },
    { planet: 'Sun', house: 0 }, { planet: 'Moon', house: 13 },
    { planet: 'Mars', rashi: 12 }, { planet: 'Moon', rashi: -1 }, { planet: 'Rahu', rashi: 25 },
    { planet: 'Sun', longitude: NaN }, { planet: 'Venus', longitude: Infinity },
    { planet: 'Sun', longitude: -5 }, { planet: 'Saturn', longitude: 365 },
  ];
  return edits.map((edit) => {
    const chart = edited(good, edit);
    return {
      edit: edit.longitude === undefined ? edit : { ...edit, longitude: written(edit.longitude) }, ...outcomes({
        yogas: () => computeYogas(chart),
        karakas7: () => computeJaiminiKarakas(chart, { variant: '7-parashara' }),
        karakas8: () => computeJaiminiKarakas(chart, { variant: '8-jaimini' }),
        ashtakavarga: () => computeAshtakavarga(chart, { reductions: true }),
        argala: () => computeArgala(chart, { includeTrikonargala: true }),
        arudhas: () => computeArudhas(chart, 'en'),
        aspects: () => computeAspects(chart, { nodeAspects: '5-and-9' }),
        mangal: () => computeMangalDosha(chart),
        compatibility: () => computeMangalCompatibility(good, chart),
        kaalSarp: () => computeKaalSarp(chart),
        pitru: () => computePitruDosha(chart),
        kpSignificators: () => computeKpSignificators(chart),
      }, chart.planets),
    };
  });
}

function ages(): object[] {
  return [0, -1, 1, 60, 100, 200, 100_000, 2_147_483_647, -2_147_483_648].map((age) => ({
    age, ...outcomes({
      varshaphala: () => computeVarshaphala(new Date(HANDMADE_BIRTH), age, PUNE),
      tithiPravesha: () => computeTithiPravesha(new Date(HANDMADE_BIRTH), age, PUNE),
    }),
  }));
}

function dashas(): object[] {
  const birth = Date.UTC(1950, 0, 26, 4, 48);
  const cases: [number, number, number][] = [
    ...[-10, 0, 359.99999999999994, 360, 725.5, 13 + 20 / 60, NaN, Infinity, -Infinity]
      .map((moon): [number, number, number] => [birth, moon, AS_OF]),
    // Before the birth, long after every dasha, and no instant at all.
    [birth, 123.4, birth - 1], [birth, 123.4, birth], [birth, 123.4, 8.64e15], [birth, 123.4, -8.64e15], [birth, 123.4, NaN],
    [NaN, 123.4, AS_OF], [Date.UTC(1899, 11, 31), 123.4, AS_OF],
  ];
  return cases.map(([at, moon, asOf]) => ({
    at: written(at), moon: written(moon), asOf: written(asOf), ...outcomes({
      vimshottari: () => computeVimshottariDasha(new Date(at), moon, new Date(asOf)),
      ashtottari: () => computeAshtottariDasha(new Date(at), moon, new Date(asOf)),
      yogini: () => computeYoginiDasha(new Date(at), moon, new Date(asOf)),
    }),
  }));
}

function sadeSatis(): object[] {
  const cases: [number, number][] = [
    [-1, AS_OF], [12, AS_OF], [0, Date.UTC(1900, 0, 1)], [3, Date.UTC(2101, 0, 1) - 1], [5, Date.UTC(1850, 0, 1)], [5, NaN],
    [11, Date.UTC(1969, 11, 31, 23, 59, 59, 999)],
  ];
  return cases.map(([rashi, asOf]) => ({
    rashi, asOf: written(asOf), ...outcomes({ sadeSati: () => computeSadeSati(rashi, new Date(asOf), 'lahiri') }),
  }));
}

function moons(): object[] {
  const good: NatalMoon = { rashi: 3, nakshatra: 8 };
  const odd: NatalMoon[] = [
    { rashi: -1, nakshatra: 0 }, { rashi: 12, nakshatra: 0 }, { rashi: 0, nakshatra: -1 }, { rashi: 0, nakshatra: 27 },
    { ...good, lagnaRashi: 12 }, { ...good, lagnaRashi: -1 }, { ...good, navamsaRashi: 12 }, { ...good, navamsaRashi: -1 },
    { ...good, nakshatraPada: 0 }, { ...good, nakshatraPada: 5 },
    // A nakshatra that is not in the rashi.
    { rashi: 0, nakshatra: 20 },
  ];
  return odd.flatMap((moon) => [[moon, good], [good, moon]]).map(([boy, girl]) => ({
    boy, girl, ...outcomes({
      ashtakoot: () => computeAshtakoot(boy!, girl!),
      pathuPorutham: () => computePathuPorutham(boy!, girl!),
    }),
  }));
}

function subLords(): object[] {
  return [NaN, Infinity, -5, 360, 1e10, -1e-20].map((longitude) => ({
    longitude: written(longitude), ...outcomes({ subLord: () => computeKpSubLord(longitude) }),
  }));
}

export function jyotishEdgesGolden(): object {
  return {
    asOf: AS_OF, births: births(), handmadeFrom: { location: PUNE, at: HANDMADE_BIRTH }, handmade: handmade(),
    ages: ages(), dashas: dashas(), sadeSatis: sadeSatis(), moons: moons(), subLords: subLords(),
  };
}
