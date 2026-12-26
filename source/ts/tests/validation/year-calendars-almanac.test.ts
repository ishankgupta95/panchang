/**
 * @tier 1  Whole calendars of the reference almanac (testdata/almanac/almanac-year-calendars.json)
 *
 * Every festival a page names, in both directions: each of its dates is the library's, and the library has no
 * other (`ONE_WAY`: only the first). The single dates of the other fixtures were picked to settle one rule; these were not picked at all, so
 * a rule corrected for one city and year fails here if it breaks another.
 */
import { describe, it, expect } from 'vitest';
import { computeFestivalsForYear } from '../../src/calendar/yearly';
import type { FestivalRegion } from '../../src/types/options';
import { readTestData } from '../testdata';

interface Calendar {
  city: string;
  location: { latitude: number; longitude: number };
  timezone: number | string;
  year: number;
  month?: number;
  region?: FestivalRegion;
  _source: string;
  days: Record<string, string[]>;
}
interface Open {
  city: string;
  year: number;
  festival: string;
  almanac: string;
  library: string;
  note: string;
}

const FIXTURE = readTestData<{ calendars: Calendar[]; open: Open[] }>('almanac', 'almanac-year-calendars.json');
/** The pages name these only when they differ from another entry, or name some of them only. */
const ONE_WAY = new Set(['vaishnava_ekadashi', 'sankranti']);

const localDate = (d: Date, timezone: number | string): string => typeof timezone === 'number'
  ? new Date(d.getTime() + timezone * 60_000).toISOString().slice(0, 10)
  : new Intl.DateTimeFormat('en-CA', { timeZone: timezone }).format(d);

function emitted(c: Calendar): Map<string, string[]> {
  const out = new Map<string, string[]>();
  for (const { date, festival } of computeFestivalsForYear(c.year, c.location, {
    timezone: c.timezone, ...(c.region === undefined ? {} : { region: c.region }),
  })) {
    const day = localDate(date, c.timezone);
    if (c.month !== undefined && Number(day.slice(5, 7)) !== c.month) continue;
    out.set(festival.key, [...(out.get(festival.key) ?? []), day]);
  }
  return out;
}

const isOpen = (c: Calendar, festival: string, day: string): boolean => FIXTURE.open.some((o) =>
  o.city === c.city && o.year === c.year && o.festival === festival && (o.almanac === day || o.library === day));

describe('whole calendars vs the reference almanac', () => {
  for (const c of FIXTURE.calendars) {
    it(c._source, () => {
      const library = emitted(c);
      // A regional page also names festivals of other regions.
      const panIndian = c.region === undefined ? library : emitted({ ...c, region: undefined });
      const wrong: string[] = [];
      for (const [festival, days] of Object.entries(c.days)) {
        const got = library.get(festival) ?? panIndian.get(festival) ?? [];
        for (const day of days) {
          if (!got.includes(day) && !isOpen(c, festival, day)) wrong.push(`${festival} ${day}: not in the library`);
        }
        for (const day of ONE_WAY.has(festival) ? [] : got) {
          if (!days.includes(day) && !isOpen(c, festival, day)) wrong.push(`${festival} ${day}: only in the library`);
        }
      }
      expect(wrong).toEqual([]);
    });
  }
});

/** Known and open. A row that starts to agree fails here: take it out of `open`. */
describe('almanac dates the library does not give', () => {
  for (const o of FIXTURE.open) {
    it(`${o.festival} ${o.city} ${o.almanac}: ${o.note}`, () => {
      const c = FIXTURE.calendars.find((k) => k.city === o.city && k.year === o.year &&
        k.days[o.festival]?.includes(o.almanac));
      expect(c, 'the calendar that has the date').toBeDefined();
      const got = emitted({ ...c!, month: undefined }).get(o.festival) ?? [];
      expect(got).not.toContain(o.almanac);
      expect(got).toContain(o.library);
    });
  }
});

it('a zone far from the place loses no Sharad Purnima', () => {
  // In UTC the day Purnima begins at Delhi in 2041 is a civil day whose sunrise is two tithis earlier.
  const days = computeFestivalsForYear(2041, { latitude: 28.6139, longitude: 77.209 }, { timezone: 'UTC' });
  expect(days.filter((d) => d.festival.key === 'sharad_purnima')).toHaveLength(1);
});
