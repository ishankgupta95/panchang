/**
 * Corners of the calendar and muhurta that no other golden has: options that are not the default, the order in which bad
 * input is refused, years far away, daylight saving, table files made by hand, and table files that are broken.
 */

import { createHash } from 'node:crypto';

import { computeMoonPhasesInRange } from '../source/ts/src/astronomy/moonPhase';
import { buildEclipsesTable } from '../source/ts/src/calendar/buildEclipsesTable';
import { buildFestivalsTable } from '../source/ts/src/calendar/buildFestivalsTable';
import { buildMoonPhasesTable } from '../source/ts/src/calendar/buildMoonPhasesTable';
import {
  convertGregorianToHindu, convertHinduToGregorian, getHinduNewYear, getKaliYugaYear,
} from '../source/ts/src/calendar/convert';
import type { EclipsesFile } from '../source/ts/src/calendar/eclipsesTableTypes';
import { readEclipsesForDate, readEclipsesForYear, readEclipsesYearRange } from '../source/ts/src/calendar/eclipsesTable';
import type { AnyFestivalsFile, FestivalTableMeta } from '../source/ts/src/calendar/festivalsTableTypes';
import { readFestivalsForDate, readFestivalsForYear, readFestivalsYearRange } from '../source/ts/src/calendar/festivalsTable';
import type { AnyMoonPhasesFile } from '../source/ts/src/calendar/moonPhasesTableTypes';
import {
  readMoonPhasesForDate, readMoonPhasesForYear, readMoonPhasesYearRange,
} from '../source/ts/src/calendar/moonPhasesTable';
import {
  computeEclipsesForYear, computeEclipsesInRange, computeEkadashiDatesForYear, computeFestivalsForYear,
  computeFestivalsInRange, computeSankrantisForYear, getUpcomingEclipses,
} from '../source/ts/src/calendar/yearly';
import { buildMuhurtaTable } from '../source/ts/src/muhurta/buildMuhurtaTable';
import { computeAuspiciousDatesForYear, computeAuspiciousDatesInRange, scoreMuhurta } from '../source/ts/src/muhurta/engine';
import type { MuhurtaRule } from '../source/ts/src/muhurta/engine';
import type { MuhurtaFile } from '../source/ts/src/muhurta/muhurtaTableTypes';
import {
  readBestMuhurtaDays, readMuhurtaForDate, readMuhurtaForYear, readMuhurtaOccasion, readMuhurtaYearRange,
} from '../source/ts/src/muhurta/muhurtaTable';
import type { GeoLocation } from '../source/ts/src/types/location';
import type { AyanamsaType, FestivalRegion, Language, MasaSystem } from '../source/ts/src/types/options';

/** Tables of the first format, which no builder writes any more. The golden `tables` has what is read from them. */
export const V1_FESTIVALS: AnyFestivalsFile = {
  _meta: {
    referenceLocation: 'v1', latitude: 18.5204, longitude: 73.8567,
    timezoneOffsetMinutes: 330, ayanamsa: 'lahiri', masaSystem: 'purnimanta',
    region: 'all', languages: ['en', 'hi'], startYear: 2025, endYear: 2025,
    generatedAt: '2026-08-23T00:00:00.000Z', note: 'v1 fixture',
  },
  years: {
    '2025': [
      { date: '2025-01-14', festivals: [
        { name: { en: 'Makar Sankranti', hi: 'मकर संक्रांति' }, type: 'sankranti',
          description: { en: 'Sun enters Capricorn.', hi: 'सूर्य मकर राशि में।' } },
        { name: { en: 'Pongal' }, type: 'major' },
      ] },
      { date: '2025-03-14', festivals: [
        { name: { hi: 'होली' }, type: 'major' },
      ] },
    ],
  },
};
export const V1_MOON_PHASES: AnyMoonPhasesFile = {
  _meta: {
    referenceLocation: 'v1', timezoneOffsetMinutes: 330,
    languages: ['en', 'hi'], startYear: 2025, endYear: 2025,
    generatedAt: '2026-08-23T00:00:00.000Z', note: 'v1 fixture',
  },
  years: {
    '2025': [
      { date: '2025-01-13', phases: [
        { name: { en: 'Full Moon', hi: 'पूर्णिमा' }, phase: 'full',
          time: '2025-01-13T22:26:00.000Z',
          description: { en: 'Full moon (Purnima).', hi: 'पूर्णिमा, पूर्ण चंद्रमा।' } },
      ] },
      { date: '2025-01-29', phases: [
        { name: { hi: 'अमावस्या' }, phase: 'new', time: '2025-01-29T12:36:00.000Z' },
      ] },
    ],
  },
};

const PUNE: GeoLocation = { latitude: 18.5204, longitude: 73.8567 };
const CHENNAI: GeoLocation = { latitude: 13.0827, longitude: 80.2707 };
const NEW_YORK: GeoLocation = { latitude: 40.7128, longitude: -74.006 };
const APIA: GeoLocation = { latitude: -13.8333, longitude: -171.7667 };
const LORD_HOWE: GeoLocation = { latitude: -31.55, longitude: 159.0833 };
const ALERT: GeoLocation = { latitude: 82.5018, longitude: -62.3481 };
const NOWHERE: GeoLocation = { latitude: 91, longitude: 0 };

/** The SHA-256 of the value's JSON, or `refused` with the code and text of the error, as in `jyotishEdges.src.ts`. */
function outcomes(calls: Record<string, () => unknown>): object {
  return Object.fromEntries(Object.entries(calls).map(([name, call]) => {
    try {
      return [name, createHash('sha256').update(JSON.stringify(call())).digest('hex')];
    } catch (e) {
      return [name, { refused: [(e as { code?: string }).code ?? (e as Error).name, (e as Error).message] }];
    }
  }));
}

interface Choices {
  timezone: number | string;
  ayanamsa: AyanamsaType;
  masaSystem: MasaSystem;
  language: Language;
  region: FestivalRegion;
}

const usual = (timezone: number | string, others: Partial<Choices> = {}): Choices => ({
  timezone, ayanamsa: 'lahiri', masaSystem: 'purnimanta', language: 'en', region: 'all', ...others,
});

function listings(): object[] {
  const cases: [number, GeoLocation, Choices][] = [
    [2025, PUNE, usual(330, { ayanamsa: 'raman', masaSystem: 'amanta', language: 'hi', region: 'gujarat' })],
    [2026, CHENNAI, usual('Asia/Kolkata', { ayanamsa: 'thirukanitham', region: 'tamil-nadu' })],
    [2027, PUNE, usual(330, { ayanamsa: 'krishnamurti', masaSystem: 'amanta', region: 'nepal' })],
    [2025, NEW_YORK, usual('America/New_York', { ayanamsa: 'true-chitra', language: 'hi', region: 'west-bengal' })],
    // Samoa had no 30 December in 2011, and Lord Howe moves its clocks by half an hour.
    [2011, APIA, usual('Pacific/Apia')], [2024, LORD_HOWE, usual('Australia/Lord_Howe')],
    // A sankranti in the night of 31 December, which is the next year's, and the new year of a sankranti late at night.
    [1001, PUNE, usual(330)], [1002, PUNE, usual(330)], [1923, PUNE, usual(330, { region: 'odisha' })],
    // The first and the last year, at both ends of the offsets.
    [1900, PUNE, usual(330)], [1900, NEW_YORK, usual(-720)], [2100, PUNE, usual(840)], [2100, NEW_YORK, usual(-300)],
    [1899, PUNE, usual(330)], [2101, PUNE, usual(330)], [0, PUNE, usual(330)], [-1, PUNE, usual(330)],
    [99, PUNE, usual(330)], [271820, PUNE, usual(330)], [275760, PUNE, usual(330)], [300000, PUNE, usual(330)],
    // What is refused first.
    [2025, NOWHERE, usual(330)], [2025, PUNE, usual(841)], [2025, PUNE, usual('Mars/Olympus')],
    [2025, NOWHERE, usual(841)], [2101, NOWHERE, usual(841)], [2101, NOWHERE, usual('Mars/Olympus')],
    [300000, PUNE, usual('Asia/Kolkata')], [2101, PUNE, usual('Asia/Kolkata')],
  ];
  return cases.map(([year, location, options]) => ({
    year, location, options, ...outcomes({
      ekadashi: () => computeEkadashiDatesForYear(year, location, options),
      sankrantis: () => computeSankrantisForYear(year, location, options),
      festivals: () => computeFestivalsForYear(year, location, options),
      eclipses: () => computeEclipsesForYear(year, location, options),
      newYear: () => getHinduNewYear(year, options.region, location, options),
    }),
  }));
}

/** 0-based month, as in `Date.UTC`. */
const at = (...parts: [number, number, number, number?, number?]): number => Date.UTC(...parts);

function ranges(): object[] {
  const last = at(2101, 0, 1) - 1;
  const cases: [number, number, GeoLocation, Choices][] = [
    // Over a change of the clocks, from a time of day that is skipped, and over the date Samoa skipped.
    [at(2025, 2, 7, 7, 30), at(2025, 2, 12), NEW_YORK, usual('America/New_York')],
    [at(2025, 9, 31, 5, 30), at(2025, 10, 5), NEW_YORK, usual('America/New_York', { masaSystem: 'amanta' })],
    [at(2011, 11, 28, 12), at(2012, 0, 3), APIA, usual('Pacific/Apia')],
    [at(2025, 8, 7), at(2025, 8, 7), PUNE, usual(330, { language: 'hi' })],
    [at(2025, 8, 8), at(2025, 8, 7), PUNE, usual(330)], [at(1900, 0, 1), at(1900, 0, 20), PUNE, usual(330)],
    [at(2100, 11, 20), last, PUNE, usual(-720)], [at(2100, 11, 20), last + 1, PUNE, usual(330)],
    [at(1900, 0, 1) - 1, at(1900, 0, 20), PUNE, usual(330)], [at(2025, 9, 8), at(2025, 9, 20), ALERT, usual(-300)],
    [at(2025, 0, 2), at(2025, 0, 1), NOWHERE, usual(841)], [at(2025, 0, 1), at(2025, 0, 2), NOWHERE, usual(841)],
    [at(2025, 0, 1), at(2025, 0, 2), PUNE, usual(841)], [at(2025, 0, 1), at(2025, 0, 2), PUNE, usual('Mars/Olympus')],
    // From half a day before an eclipse, and from a minute before the peak of a solar and of a lunar one.
    [at(2023, 9, 28, 8), at(2023, 9, 30), PUNE, usual(330)], [at(2022, 9, 25, 12, 12), at(2022, 9, 27), PUNE, usual(330)],
    [at(2025, 8, 7, 18, 10), at(2025, 8, 9), PUNE, usual(330)],
  ];
  const rule: MuhurtaRule = { occasion: 'any' };
  return cases.map(([from, to, location, options]) => {
    const start = new Date(from);
    const end = new Date(to);
    return {
      from, to, location, options, ...outcomes({
        festivals: () => computeFestivalsInRange(start, end, location, options),
        eclipses: () => computeEclipsesInRange(start, end, location),
        moonPhases: () => computeMoonPhasesInRange(start, end),
        auspicious: () => computeAuspiciousDatesInRange(rule, start, end, location, options),
        everyDay: () => computeAuspiciousDatesInRange(rule, start, end, location, { ...options, includeFailures: true }),
      }),
    };
  });
}

function upcoming(): object[] {
  const cases: [number, GeoLocation, number][] = [
    [at(2025, 0, 1), PUNE, 0], [at(2025, 0, 1), PUNE, 1], [at(2100, 11, 31), PUNE, 3], [at(2101, 0, 1), PUNE, 1],
    [at(1900, 0, 1) - 1, PUNE, 1], [at(2025, 0, 1), NOWHERE, 1], [at(2101, 0, 1), NOWHERE, 1],
  ];
  return cases.map(([from, location, count]) => ({
    from, location, count, ...outcomes({ eclipses: () => getUpcomingEclipses(new Date(from), location, count) }),
  }));
}

function toHindu(): object[] {
  const cases: [number, GeoLocation, Choices][] = [
    [at(2026, 4, 20), PUNE, usual(330)], [at(2026, 4, 20), PUNE, usual(330, { masaSystem: 'amanta', language: 'hi' })],
    [at(2026, 5, 20), PUNE, usual('Asia/Kolkata', { ayanamsa: 'raman' })], [at(2025, 2, 9, 6, 59), NEW_YORK, usual('America/New_York')],
    [at(1900, 0, 1), PUNE, usual(330)], [at(2101, 0, 1) - 1, PUNE, usual(330)], [at(1899, 11, 31), PUNE, usual(330)],
    [at(2025, 5, 21), ALERT, usual(-300)], [at(2025, 0, 1), NOWHERE, usual(330)], [at(2025, 0, 1), PUNE, usual(-721)],
    [at(1899, 11, 31), NOWHERE, usual(-721)],
  ];
  return cases.map(([date, location, options]) => ({
    date, location, options, ...outcomes({
      hindu: () => convertGregorianToHindu(new Date(date), location, options),
      kaliYuga: () => getKaliYugaYear(new Date(date)),
    }),
  }));
}

function toGregorian(): object[] {
  type Coords = Parameters<typeof convertHinduToGregorian>[0];
  const jyeshtha: Coords = { vikramSamvat: 2083, masaIndex: 2, paksha: 'shukla', pakshaTithi: 5 };
  const cases: [Coords, GeoLocation, Choices][] = [
    // 2026 has two months of Jyeshtha.
    [jyeshtha, PUNE, usual(330)], [{ ...jyeshtha, adhikaOnly: true }, PUNE, usual(330)],
    [{ ...jyeshtha, adhikaOnly: true, paksha: 'krishna' }, PUNE, usual(330, { masaSystem: 'amanta' })],
    [{ ...jyeshtha, masaIndex: 5, adhikaOnly: true }, PUNE, usual(330)],
    [{ ...jyeshtha, masaIndex: 0, paksha: 'krishna' }, NEW_YORK, usual('America/New_York', { ayanamsa: 'raman' })],
    // The second search of this one would begin before the first year.
    [{ ...jyeshtha, vikramSamvat: 1956, masaIndex: 0, paksha: 'krishna' }, PUNE, usual(330)],
    ...[1955, 1956, 1957, 1958, 2156, 2157, 0, -5, 1_000_000, 2_000_000_000].map(
      (vikramSamvat): [Coords, GeoLocation, Choices] => [{ ...jyeshtha, vikramSamvat }, PUNE, usual(330)]),
    ...[-1, 12].map((masaIndex): [Coords, GeoLocation, Choices] => [{ ...jyeshtha, masaIndex }, PUNE, usual(330)]),
    ...[0, 16].map((pakshaTithi): [Coords, GeoLocation, Choices] => [{ ...jyeshtha, pakshaTithi }, PUNE, usual(330)]),
    [jyeshtha, NOWHERE, usual(330)], [jyeshtha, PUNE, usual(841)], [jyeshtha, PUNE, usual('Mars/Olympus')],
    [{ ...jyeshtha, masaIndex: 12, pakshaTithi: 16, vikramSamvat: 0 }, NOWHERE, usual(841)],
    [{ ...jyeshtha, vikramSamvat: 0 }, NOWHERE, usual(841)], [{ ...jyeshtha, vikramSamvat: 0 }, PUNE, usual(841)],
  ];
  return cases.map(([coords, location, options]) => ({
    coords, location, options, ...outcomes({ dates: () => convertHinduToGregorian(coords, location, options) }),
  }));
}

function tables(): object[] {
  interface Table {
    location: GeoLocation;
    timezoneOffsetMinutes: number;
    startYear: number;
    endYear: number;
    languages?: Language[];
    ayanamsa?: AyanamsaType;
    masaSystem?: MasaSystem;
    region?: FestivalRegion;
    visibleOnly?: boolean;
    note?: string;
  }
  const pune = (startYear: number, endYear = startYear, others: Partial<Table> = {}): Table =>
    ({ location: PUNE, timezoneOffsetMinutes: 330, startYear, endYear, ...others });
  const cases: Table[] = [
    pune(2026, 2026, { ayanamsa: 'raman', masaSystem: 'amanta', region: 'kerala', visibleOnly: false, note: '' }),
    pune(2025, 2025, { languages: ['hi', 'hi'], note: 'A "note" of one\'s own\n' }),
    pune(2025, 2025, { location: { ...NEW_YORK, elevation: 10 }, timezoneOffsetMinutes: -720 }),
    pune(1900, 1900, { timezoneOffsetMinutes: 840 }), pune(2100, 2100, { location: NEW_YORK, timezoneOffsetMinutes: -300 }),
    pune(1899), pune(2101), pune(2100, 2101), pune(-1), pune(0), pune(300000), pune(2026, 2025),
    pune(2025, 2025, { languages: [] }), pune(2025, 2025, { timezoneOffsetMinutes: 841 }),
    pune(2025, 2025, { location: NOWHERE }),
    // What is refused first.
    pune(2026, 2025, { languages: [], timezoneOffsetMinutes: 841, location: NOWHERE }),
    pune(2025, 2025, { languages: [], timezoneOffsetMinutes: 841, location: NOWHERE }),
    pune(2025, 2025, { timezoneOffsetMinutes: 841, location: NOWHERE }), pune(2101, 2101, { timezoneOffsetMinutes: 841 }),
    pune(2101, 2101, { location: NOWHERE }),
  ];
  const rule: MuhurtaRule = { occasion: '', name: '', auspiciousVaras: [1, 3] };
  return cases.map((options) => ({
    options, ...outcomes({
      festivals: () => buildFestivalsTable(options),
      eclipses: () => buildEclipsesTable(options),
      moonPhases: () => buildMoonPhasesTable(options),
      muhurta: () => buildMuhurtaTable({ ...options, rule }),
    }),
  }));
}

function scores(): object[] {
  const days = [at(2025, 0, 15, 6), at(2025, 5, 7, 6), at(2025, 8, 7, 6)];
  const all = (count: number): number[] => Array.from({ length: count }, (_, i) => i);
  const cases: [MuhurtaRule, number, GeoLocation, Choices][] = [
    ...days.flatMap((day): [MuhurtaRule, number, GeoLocation, Choices][] => [
      // An index no day has, an empty list, and one that is in both lists.
      [{ occasion: 'x', auspiciousTithis: [-1, 30, 99], inauspiciousVaras: [7], auspiciousYogas: [] }, day, PUNE, usual(330)],
      [{ occasion: '', auspiciousTithis: all(30), inauspiciousTithis: all(30) }, day, PUNE, usual(330, { language: 'hi' })],
      // More than one exclusion on a day, so that their order shows.
      [{
        occasion: 'x', bhadra: 'exclude', excludeEkadashi: true, excludeEclipse: true, excludeAdhikaMasa: true,
        excludeGandaMula: true, excludePanchaka: true, requirePaksha: 'krishna',
      }, day, PUNE, usual('Asia/Kolkata', { ayanamsa: 'raman', masaSystem: 'amanta' })],
      [{
        occasion: 'x', excludeKharmas: true, excludeChaturmas: true, excludeAmavasya: true,
        excludeSolarMonths: [1, 9, 99], excludeLunarMonths: [2, 5],
      }, day, PUNE, usual(330)],
      [{ occasion: 'x', excludePitruPaksha: true, excludeCombustion: true }, day, PUNE, usual(330)],
      // One of the days has an eclipse, whose time is cut out; an empty list allows nothing, an unset one everything.
      [{ occasion: 'x', window: {} }, day, PUNE, usual('Asia/Kolkata')],
      [{ occasion: 'x', window: { tithis: [] } }, day, PUNE, usual(330)],
      [{
        occasion: 'x', excludeCombustion: false,
        window: {
          nakshatras: all(27), tithis: all(30), varas: [0, 3, 6, 99], excludeYogas: [-1, 3, 13, 99], excludeVishti: true,
          excludeFixedKaranas: true, excludeGandanta: true, daylightShare: 1.5, latestStartHours: 20,
        },
      }, day, PUNE, usual(330, { ayanamsa: 'raman' })],
      [{ occasion: 'x', window: { daylightShare: 0 } }, day, PUNE, usual(330)],
      [{ occasion: 'x', window: { daylightShare: 3 } }, day, PUNE, usual(330)],
      [{ occasion: 'x', window: { latestStartHours: 0 } }, day, PUNE, usual(330)],
      [{ occasion: 'x', bhadra: 'ignore', excludeBhadra: true, varaTithiYogas: false }, day, PUNE, usual(330)],
    ]),
    // An eclipse at sunset, of the Sun; at moonrise, by day, penumbral and at moonset with its peak the next day, of the Moon.
    ...[at(2022, 9, 25, 6), at(2026, 2, 3, 6), at(2025, 2, 14, 6), at(2023, 4, 5, 6), at(2047, 0, 11, 6)].map(
      (day): [MuhurtaRule, number, GeoLocation, Choices] => [{ occasion: 'x', window: {} }, day, PUNE, usual(330)]),
    [{ occasion: 'x' }, at(2025, 5, 21), ALERT, usual(-300)], [{ occasion: 'x', window: {} }, at(2025, 5, 21), ALERT, usual(-300)],
    [{ occasion: 'x' }, at(1899, 11, 31), NOWHERE, usual(841)],
    [{ occasion: 'x' }, days[0]!, NOWHERE, usual(841)], [{ occasion: 'x' }, days[0]!, PUNE, usual(841)],
  ];
  return cases.map(([rule, date, location, options]) => ({
    rule, date, location, options, ...outcomes({ score: () => scoreMuhurta(new Date(date), location, rule, options) }),
  }));
}

function years(): object[] {
  const cases: [number, GeoLocation, Choices][] = [
    [1899, NOWHERE, usual(841)], [1899, NOWHERE, usual(330)], [2025, NOWHERE, usual(330)], [2025, PUNE, usual(841)],
    [2025, PUNE, usual('Mars/Olympus')], [2101, PUNE, usual('Asia/Kolkata')], [300000, PUNE, usual(330)],
    [2011, APIA, usual('Pacific/Apia')],
  ];
  return cases.map(([year, location, options]) => ({
    year, location, options, ...outcomes({
      auspicious: () => computeAuspiciousDatesForYear(year, { occasion: 'x', auspiciousVaras: [5, 6] }, location, options)
        .map(({ panchang: _, ...score }) => score),
    }),
  }));
}

const FESTIVAL_META: FestivalTableMeta = {
  format: 2, referenceLocation: 'by hand', latitude: 18.5204, longitude: 73.8567, timezoneOffsetMinutes: 330,
  ayanamsa: 'lahiri', masaSystem: 'purnimanta', region: 'all', languages: ['en', 'hi'], startYear: 2025, endYear: 2026,
  generatedAt: '2026-08-23T00:00:00.000Z', note: 'a "note"',
};
const { format: _festivalFormat, ...FESTIVAL_META_V1 } = FESTIVAL_META;
const {
  latitude: _latitude, longitude: _longitude, ayanamsa: _ayanamsa, masaSystem: _masaSystem, region: _region, ...PHASE_META
} = FESTIVAL_META;
const { format: _phaseFormat, ...PHASE_META_V1 } = PHASE_META;

const BY_HAND: {
  festivals: AnyFestivalsFile; festivalsV1: AnyFestivalsFile; eclipses: EclipsesFile; moonPhases: AnyMoonPhasesFile;
  moonPhasesV1: AnyMoonPhasesFile; muhurta: MuhurtaFile;
} = {
  // An index past the end, a negative one, one language of two, and no text at all.
  festivals: {
    _meta: FESTIVAL_META,
    _dict: [
      { key: 'pongal', type: 'major', name: { hi: 'पोंगल', en: 'Pongal' }, description: { en: 'The harvest.' } },
      { key: 'holi', type: 'minor', name: { hi: 'होली' } },
      { key: 'none', type: 'sankranti', name: {}, description: {} },
    ],
    years: {
      2025: [{ date: '2025-01-14', festivals: [0, 1] }, { date: '2025-03-14', festivals: [2, 3, -1, 1] }],
      2026: [],
    },
  },
  festivalsV1: {
    _meta: FESTIVAL_META_V1,
    years: {
      2025: [
        {
          date: '2025-01-14', festivals: [
            { name: { en: 'Pongal', hi: 'पोंगल' }, type: 'major', description: { en: 'The harvest.', hi: 'फ़सल।' } },
            { name: { hi: 'होली' }, type: 'minor' },
          ],
        },
        { date: '2025-03-14', festivals: [] },
      ],
      2026: [],
    },
  },
  eclipses: {
    _meta: {
      referenceLocation: 'by hand', latitude: 18.5204, longitude: 73.8567, timezoneOffsetMinutes: 330, visibleOnly: true,
      languages: ['en', 'hi'], startYear: 2025, endYear: 2026, generatedAt: '', note: '',
    },
    years: {
      2025: [{
        date: '2025-09-07', eclipses: [
          {
            name: { en: 'Total Lunar Eclipse' }, kind: 'lunar', subtype: 'total', start: '2025-09-07T15:28:24.700Z',
            peak: '2025-09-07T18:11:48.389Z', end: '2025-09-07T20:55:07.573Z', obscuration: 1, magnitude: 1.36,
            visibleFromLocation: true, visibleAtPeak: true, description: { hi: 'ग्रास' },
            sutak: { start: '2025-09-07T07:27:05.498Z', end: '2025-09-07T19:56:33.726Z' },
          },
          {
            name: {}, kind: 'solar', subtype: 'annular', start: '', peak: '', end: '', obscuration: 0.25, magnitude: -1e-7,
            visibleFromLocation: false, visibleAtPeak: false,
          },
        ],
      }],
      2026: [],
    },
  },
  moonPhases: {
    _meta: PHASE_META,
    _dict: [
      { phase: 'new', name: { en: 'New Moon', hi: 'अमावस्या' }, description: { hi: 'नया' } },
      { phase: 'last_quarter', name: {} },
    ],
    years: {
      2025: [
        { date: '2025-01-14', phases: [{ i: 0, t: 1736807214450 }, { i: 2, t: 0 }, { i: -1, t: 0 }] },
        { date: '2025-03-14', phases: [{ i: 1, t: -1 }, { i: 0, t: 8640000000000000 }] },
      ],
      2026: [],
    },
  },
  moonPhasesV1: {
    _meta: PHASE_META_V1,
    years: {
      2025: [{
        date: '2025-01-14', phases: [
          { name: { en: 'Full Moon' }, phase: 'full', time: '2025-01-13T22:26:00.000Z', description: { en: 'Full.' } },
          { name: { hi: 'अमावस्या' }, phase: 'new', time: 'any text' },
        ],
      }],
      2026: [],
    },
  },
  // Equal scores in two years, for the order of the best days.
  muhurta: {
    _meta: {
      format: 2, occasion: 'vivah', referenceLocation: '', latitude: 18.5204, longitude: 73.8567, timezoneOffsetMinutes: 330,
      ayanamsa: 'lahiri', masaSystem: 'purnimanta', startYear: 2025, endYear: 2026, includeFailures: true, generatedAt: '',
      note: '', occasionName: 'Vivah',
    },
    _dict: [
      { code: 'auspicious_tithi', axis: 'tithi', index: 3, delta: 10 },
      { code: 'bhadra', axis: 'karana', delta: -15 },
    ],
    years: {
      2025: [
        { date: '2025-01-14', s: 60, p: 1, f: [0, 2, -1] }, { date: '2025-01-15', s: 35, p: 0, f: [1] },
        { date: '2025-03-14', s: 70, p: 1, f: [] },
      ],
      2026: [{ date: '2026-01-14', s: 60, p: 1, f: [0, 1] }, { date: '2026-02-01', s: 70, p: 1, f: [0] }],
    },
  },
};

type Source<F extends (source: never, ...rest: never[]) => unknown> = Parameters<F>[0];

/** What is asked of every file. A text and an instant both name a day. */
const ASKED = {
  years: [2024, 2025, 2026, -1],
  dates: ['2025-01-14', '2025-03-14', '2025-09-07', '2025-01-01', '2024-01-14', '', '2025', '202', '2025-1-14', '२०२५-01-14', '02025-01-14'],
  // The last ones of 13 and 14 January, and the last one a JavaScript date can have.
  instants: [at(2025, 0, 13, 18, 29), at(2025, 0, 13, 18, 30), at(2025, 0, 14, 18, 29), at(2025, 0, 14, 18, 30), 8.64e15],
  limits: [0, 1, 3, 10],
};

function reads(kind: string, file: object): Record<string, () => unknown> {
  const languages = ['en', 'hi'] as const;
  const days = [...ASKED.dates, ...ASKED.instants.map((ms) => new Date(ms))];
  const each = (
    range: () => unknown, year: (y: number, l: Language) => unknown, day: (d: string | Date, l: Language) => unknown,
  ): Record<string, () => unknown> => ({
    range,
    years: () => languages.flatMap((l) => ASKED.years.map((y) => year(y, l))),
    days: () => languages.flatMap((l) => days.map((d) => day(d, l))),
  });
  if (kind.startsWith('festivals')) {
    const source = file as Source<typeof readFestivalsForYear>;
    return each(() => readFestivalsYearRange(source), (y, l) => readFestivalsForYear(source, y, l), (d, l) => readFestivalsForDate(source, d, l));
  }
  if (kind.startsWith('moonPhases')) {
    const source = file as Source<typeof readMoonPhasesForYear>;
    return each(() => readMoonPhasesYearRange(source), (y, l) => readMoonPhasesForYear(source, y, l), (d, l) => readMoonPhasesForDate(source, d, l));
  }
  if (kind === 'eclipses') {
    const source = file as Source<typeof readEclipsesForYear>;
    return each(() => readEclipsesYearRange(source), (y, l) => readEclipsesForYear(source, y, l), (d, l) => readEclipsesForDate(source, d, l));
  }
  const source = file as Source<typeof readMuhurtaForYear>;
  return {
    range: () => readMuhurtaYearRange(source),
    years: () => ASKED.years.map((y) => readMuhurtaForYear(source, y)),
    days: () => days.map((d) => readMuhurtaForDate(source, d)),
    occasion: () => readMuhurtaOccasion(source),
    best: () => ASKED.limits.map((limit) => readBestMuhurtaDays(source, limit)),
  };
}

const asFile = (table: unknown): string => `${JSON.stringify(table, null, 2)}\n`;
const text = (kind: string): string => asFile(BY_HAND[kind as keyof typeof BY_HAND]);

/** The first `from` of a file's text with `to` in its place. */
function changed(kind: string, from: string, to: string): string {
  const before = text(kind);
  if (!before.includes(from)) throw new Error(`goldens: ${kind} has no ${from}`);
  return before.replace(from, () => to);
}

/**
 * Changes after which a file is still one the TypeScript reads, and what it reads then. The key order, the numbers and
 * the spaces are not those it would write.
 */
const LOOSE: readonly [string, string, string][] = [
  ['festivals', '"format": 2,', '"format": 2.0, "more": {"a": [null]},'],
  ['festivals', '"description": {\n        "en": "The harvest."\n      }', '"description": null, "extra": 1'],
  ['festivals', '"2025": [', '"2026": [{"date": "2026-01-01", "festivals": [0]}], "2025": ['],
  ['festivals', '"en": "Pongal"', '"en": "Pongal", "hi": "again"'],
  ['festivalsV1', '"years": {', '"_dict": null, "years": {'],
  ['festivalsV1', '"years": {', '"_dict": {}, "years": {'],
  ['eclipses', '"magnitude": 1.36', '"magnitude": 136e-2'],
  ['eclipses', '"visibleAtPeak": false', '"visibleAtPeak": false, "sutak": null, "description": null'],
  ['moonPhases', '"t": -1\n', '"t": -1e0\n'],
  ['moonPhasesV1', '"years": {', '"_dict": 0, "years": {'],
  ['muhurta', '"index": 3,', ''],
  // Equal scores on days that are not in order.
  ['muhurta', '"date": "2025-01-14",\n        "s": 60', '"date": "2025-12-14", "s": 35'],
  ['muhurta', ',\n    "occasionName": "Vivah"', ''],
];

/**
 * Changes after which a file is none, and what a port says. The TypeScript casts and does not look, so this is the one
 * place where the expected text is not its own: it is `at` and then what must be there.
 */
const BROKEN: readonly [string, string, string, string][] = [
  ['festivals', '"_meta": {', '"_meta": [], "x": {', '_meta must be an object'],
  ['festivals', '"_meta": {', '"meta": {', '_meta must be there'],
  ['festivals', '"_meta": {', '"_meta": null, "x": {', '_meta must be there'],
  ['festivals', '"format": 2', '"format": 1', '_meta.format must be 2, the only format with a number'],
  ['festivals', '"format": 2', '"format": "2"', '_meta.format must be a whole number'],
  ['festivals', '"referenceLocation": "by hand"', '"referenceLocation": 5', '_meta.referenceLocation must be a text'],
  ['festivals', '"latitude": 18.5204', '"latitude": "18.5204"', '_meta.latitude must be a number'],
  ['festivals', '"longitude": 73.8567', '"longitude": 1e999', '_meta.longitude must be a number'],
  ['festivals', '"timezoneOffsetMinutes": 330', '"timezoneOffsetMinutes": 330.5', '_meta.timezoneOffsetMinutes must be a whole number'],
  ['festivals', '"ayanamsa": "lahiri",', '', '_meta.ayanamsa must be there'],
  ['festivals', '"masaSystem": "purnimanta",', '', '_meta.masaSystem must be there'],
  ['festivals', '"region": "all",', '', '_meta.region must be there'],
  ['festivals', '"en",\n', '"en", "sa",\n', '_meta.languages[1] must be one of en, hi'],
  ['festivals', '"startYear": 2025', '"startYear": 3000000000', '_meta.startYear must be a whole number'],
  ['festivals', '"endYear": 2026,', '', '_meta.endYear must be there'],
  ['festivals', '"generatedAt": "2026-08-23T00:00:00.000Z"', '"generatedAt": null', '_meta.generatedAt must be there'],
  ['festivals', '"note": "a \\"note\\""', '"note": false', '_meta.note must be a text'],
  ['festivals', '"key": "pongal",', '', '_dict[0].key must be there'],
  ['festivals', '"type": "minor"', '"type": "Minor"',
    '_dict[1].type must be one of major, minor, ekadashi, smarta_ekadashi, vaishnava_ekadashi, pradosha, sankranti, eclipse'],
  ['festivals', '"en": "Pongal"', '"ta": "Pongal"', '_dict[0].name.ta must be under a language, en or hi'],
  ['festivals', '"en": "Pongal"', '"en": null', '_dict[0].name.en must be a text'],
  ['festivals', '"en": "The harvest."', '"en": ["The harvest."]', '_dict[0].description.en must be a text'],
  ['festivals', '"years": {', '"Years": {', 'years must be there'],
  ['festivals', '"years": {', '"years": [], "x": {', 'years must be an object'],
  ['festivals', '"2026": []', '"2026": null', 'years.2026 must be a list'],
  ...['02026', '+2026', '-1', '2026.0', '', 'all', '99999999999'].map((key): [string, string, string, string] =>
    ['festivals', '"2026": []', `"${key}": []`, `years.${key} must be under a year, such as 2025`]),
  ...['2025-02-29', '2025-1-14', '2025-01-14T00:00', '2025-00-14', '2025-01-32', '25-01-14', ''].map(
    (date): [string, string, string, string] =>
      ['festivals', '"date": "2025-01-14"', `"date": "${date}"`, 'years.2025[0].date must be a date as YYYY-MM-DD']),
  ['festivals', '"date": "2025-01-14"', '"date": 20250114', 'years.2025[0].date must be a date as YYYY-MM-DD'],
  ['festivals', '          0,\n', '          0.5,\n', 'years.2025[0].festivals[0] must be a whole number'],
  ['festivals', '          0,\n', '          "0",\n', 'years.2025[0].festivals[0] must be a whole number'],
  ['festivalsV1', '"en": "Pongal",', '"en": 1,', 'years.2025[0].festivals[0].name.en must be a text'],
  ['festivalsV1', '"type": "major",', '', 'years.2025[0].festivals[0].type must be there'],
  // The second format without its dictionary is none of the first, whose days have no numbers.
  ['festivals', '"_dict": [', '"dict": [', 'years.2025[0].festivals[0] must be an object'],
  ['eclipses', '"visibleOnly": true,', '', '_meta.visibleOnly must be there'],
  ['eclipses', '"visibleOnly": true', '"visibleOnly": 1', '_meta.visibleOnly must be true or false'],
  ['eclipses', '"kind": "lunar"', '"kind": "stellar"', 'years.2025[0].eclipses[0].kind must be one of solar, lunar'],
  ['eclipses', '"subtype": "total"', '"subtype": ""', 'years.2025[0].eclipses[0].subtype must be one of partial, total, annular, penumbral'],
  ...['start', 'peak', 'end', 'visibleFromLocation', 'visibleAtPeak', 'obscuration', 'magnitude'].map(
    (key): [string, string, string, string] =>
      ['eclipses', `"${key}": `, `"no": 0, "${key}!": `, `years.2025[0].eclipses[0].${key} must be there`]),
  ['eclipses', '"sutak": {', '"sutak": [], "x": {', 'years.2025[0].eclipses[0].sutak must be an object'],
  ['eclipses', '"start": "2025-09-07T07:27:05.498Z",', '', 'years.2025[0].eclipses[0].sutak.start must be there'],
  ['moonPhases', '"phase": "new"', '"phase": "gibbous"', '_dict[0].phase must be one of new, first_quarter, full, last_quarter'],
  ['moonPhases', '"i": 0,', '', 'years.2025[0].phases[0].i must be there'],
  ['moonPhases', '"t": 0\n', '"t": 0.5\n', 'years.2025[0].phases[1].t must be an instant in whole milliseconds'],
  ['moonPhases', '"t": 0\n', '"t": 8640000000000001\n', 'years.2025[0].phases[1].t must be an instant in whole milliseconds'],
  ['moonPhasesV1', '"time": "any text"', '"time": 0', 'years.2025[0].phases[1].time must be a text'],
  ['muhurta', '"format": 2,', '', '_meta.format must be there'],
  ['muhurta', '"format": 2', '"format": 3', '_meta.format must be 2, the only format with a number'],
  ['muhurta', '"occasion": "vivah",', '', '_meta.occasion must be there'],
  ['muhurta', '"occasionName": "Vivah"', '"occasionName": 5', '_meta.occasionName must be a text'],
  ['muhurta', '"includeFailures": true', '"includeFailures": "true"', '_meta.includeFailures must be true or false'],
  ['muhurta', '"_dict": [', '"_dict": {}, "x": [', '_dict must be a list'],
  ['muhurta', '"axis": "karana"', '"axis": "karan"',
    '_dict[1].axis must be one of tithi, nakshatra, vara, karana, yoga, specialYoga, varaTithiYoga, exclusion'],
  ['muhurta', '"index": 3', '"index": 3.5', '_dict[0].index must be a whole number'],
  ['muhurta', '"delta": 10', '"delta": "10"', '_dict[0].delta must be a whole number'],
  ['muhurta', '"p": 0', '"p": 2', 'years.2025[1].p must be 0 or 1'],
  ['muhurta', '"p": 0', '"p": false', 'years.2025[1].p must be a whole number'],
  ['muhurta', '"s": 60', '"s": null', 'years.2025[0].s must be there'],
];

/** Texts that are no JSON, for which `JSON.parse` throws. */
const NO_JSON = ['', ' ', '{', '[]]', '{"_meta": {},}', "{'_meta': {}}", 'undefined', '{"a": 01}', '{"a": "\n"}', '\uFEFF{}', '{} {}'];

/** Texts that are JSON and no table: each kind says that it is no object, or has no `_meta`. */
const NO_TABLE: readonly [string, string][] = [
  ['null', 'the file must be an object'], ['[]', 'the file must be an object'], ['"_meta"', 'the file must be an object'],
  ['5', 'the file must be an object'], ['{}', '_meta must be there'],
];

export function calendarEdgesGolden(): object {
  for (const none of NO_JSON) {
    let parsed = true;
    try { JSON.parse(none); } catch { parsed = false; }
    if (parsed) throw new Error(`goldens: ${JSON.stringify(none)} is JSON`);
  }
  for (const [none] of NO_TABLE) JSON.parse(none);
  const broken = BROKEN.map(([kind, from, to, says]) => {
    JSON.parse(changed(kind, from, to));
    return { kind, from, to, says };
  });
  return {
    listings: listings(), ranges: ranges(), upcoming: upcoming(), toHindu: toHindu(), toGregorian: toGregorian(),
    tables: tables(), scores: scores(), years: years(), asked: ASKED,
    files: Object.entries(BY_HAND).map(([kind, file]) => ({ kind, text: text(kind), ...outcomes(reads(kind, file)) })),
    loose: LOOSE.map(([kind, from, to]) =>
      ({ kind, from, to, ...outcomes(reads(kind, JSON.parse(changed(kind, from, to)) as object)) })),
    v1: { festivals: asFile(V1_FESTIVALS), moonPhases: asFile(V1_MOON_PHASES) },
    broken, noJson: NO_JSON, noTable: NO_TABLE.map(([none, says]) => ({ text: none, says })),
  };
}
