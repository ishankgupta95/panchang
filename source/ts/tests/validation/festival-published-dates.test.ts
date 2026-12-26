/**
 * @tier 2  this repository (it inspects our own fixtures and test sources)
 *
 * Every festival the library emits has a day someone else published, or is on `UNCHECKED` with the reason. The
 * goldens and parity hold the library to its own past output, so a rule that was wrong from its first commit
 * passes both in every language; only a published date can fail it. A new festival needs a row in
 * testdata/almanac/almanac-festival-selection-2026-09.json, or a page of almanac-year-calendars.json that has it.
 * One date is enough to pass here, so it shows that a rule was compared, not that it is right every year: known
 * misses are `disagreements` in the first and `open` in the second.
 */
import { describe, it, expect } from 'vitest';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { computeFestivalsForYear } from '../../src/calendar/yearly';
import { readTestData } from '../testdata';

const HERE = dirname(fileURLToPath(import.meta.url));

/** Published dates written in a test file instead of a fixture. */
const IN_TESTS: Readonly<Record<string, string>> = {
  karva_chauth: 'festival-kala-rules-almanac.test.ts',
  baisakhi: 'regional-solar-newyear-almanac.test.ts',
  vishu: 'regional-solar-newyear-almanac.test.ts',
  pohela_boishakh: 'regional-solar-newyear-almanac.test.ts',
  ekadashi: 'ekadashi-2026-almanac.test.ts',
  smarta_ekadashi: 'ekadashi-2026-almanac.test.ts',
  vaishnava_ekadashi: 'ekadashi-2026-almanac.test.ts',
};

const OPEN = 'some published dates disagree with the library: `disagreements` in the fixture';
const DISPUTED = 'published sources disagree with each other';
const NONE = 'no published list collected';

const UNCHECKED: Readonly<Record<string, string>> = {
  phagli: 'each valley keeps its own day; none of eight published dates fits the rule',
  bohag_bihu: DISPUTED,
  magh_bihu: DISPUTED,
  kati_bihu: OPEN,
  dakshinayana: 'published for 21 June, 16 July or 17 July, by region',
  karaga: 'one night, published under either of its two dates',
  magha_shanivar: NONE,
  guru_pushya: NONE,
  ravi_pushya: NONE,
  lohri: NONE,
  surya_grahan: 'eclipses are checked against the Five Millennium Canon (tier0-own-eclipses)',
  chandra_grahan: 'eclipses are checked against the Five Millennium Canon (tier0-own-eclipses)',
};

const selection = readTestData<{ dates: { festival: string }[]; lists: { keys: string[] }[] }>(
  'almanac', 'almanac-festival-selection-2026-09.json',
);
const nakshatraSolar = readTestData<{ yearLists: { key: string }[]; entries: { key: string }[] }>(
  'almanac', 'almanac-festival-rules-2026-09-nakshatra-solar.json',
);
const calendars = readTestData<{ calendars: { days: Record<string, string[]> }[] }>(
  'almanac', 'almanac-year-calendars.json',
);
const byName = readTestData<{ expectedFestival: string }[]>('almanac', 'almanac-festivals.json');

const DELHI = { latitude: 28.6139, longitude: 77.209 };
const emitted = new Map<string, string>();
for (const year of [2024, 2025, 2026, 2027]) {
  for (const { festival } of computeFestivalsForYear(year, DELHI, { timezone: 330 })) {
    emitted.set(festival.key, festival.name);
  }
}

const names = new Set(byName.map((c) => c.expectedFestival));
const published = new Set([
  ...selection.dates.map((c) => c.festival),
  ...selection.lists.flatMap((l) => l.keys),
  ...calendars.calendars.flatMap((c) => Object.keys(c.days)),
  ...nakshatraSolar.yearLists.map((l) => l.key),
  ...nakshatraSolar.entries.map((e) => e.key),
  ...Object.keys(IN_TESTS),
  ...[...emitted].filter(([, name]) => names.has(name)).map(([key]) => key),
]);

describe('every festival has a published date', () => {
  it('the four years emit every festival the fixtures and lists name', () => {
    expect([...published, ...Object.keys(UNCHECKED)].filter((key) => !emitted.has(key))).toEqual([]);
  });

  it('no festival is without one, unless UNCHECKED says why', () => {
    expect([...emitted.keys()].filter((key) => !published.has(key) && !(key in UNCHECKED))).toEqual([]);
  });

  it('UNCHECKED holds no festival that has one', () => {
    expect(Object.keys(UNCHECKED).filter((key) => published.has(key))).toEqual([]);
  });

  it('the dates said to be in a test file are there', () => {
    for (const [key, file] of Object.entries(IN_TESTS)) {
      const words = readFileSync(join(HERE, file), 'utf8');
      expect(words.includes(`'${key}'`), `${key} in ${file}`).toBe(true);
    }
  });
});
