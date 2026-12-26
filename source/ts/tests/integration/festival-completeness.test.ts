import { describe, it, expect } from 'vitest';
import { getDailyPanchang, getInstantPanchang } from '../../src/core/panchang';
import { computeEkadashiDatesForYear, computeFestivalsForYear } from '../../src/calendar/yearly';

const SYDNEY = { latitude: -33.8688, longitude: 151.2093 };
const DELHI = { latitude: 28.6139, longitude: 77.209 };
const CHENNAI = { latitude: 13.0827, longitude: 80.2707 };
const KOCHI = { latitude: 9.9312, longitude: 76.2673 };

const keysOn = (
  y: number, m: number, d: number,
  loc: { latitude: number; longitude: number }, timezone: number | string, region?: 'kerala',
): string[] =>
  getDailyPanchang(new Date(Date.UTC(y, m - 1, d, 12)), loc, {
    timezone, ...(region === undefined ? {} : { region }),
  })!.festivals.map((f) => f.key);

const countInYear = (
  y: number, loc: { latitude: number; longitude: number }, timezone: number | string,
  key: string, region?: 'kerala',
): number =>
  computeFestivalsForYear(y, loc, { timezone, ...(region === undefined ? {} : { region }) })
    .filter((f) => f.festival.key === key).length;

describe('festivals that no day used to claim', () => {
  it('Navaratri: a kshaya Nija Pratipada on the last day of Adhika Ashwina (Sydney 2020-10-17)', () => {
    const r = getDailyPanchang(new Date(Date.UTC(2020, 9, 17, 12)), SYDNEY, { timezone: 'Australia/Sydney' })!;
    expect(r.calendar.chandramasa.isAdhika).toBe(true);
    expect(r.festivals.map((f) => f.key)).toContain('navaratri');
    expect(keysOn(2020, 10, 18, SYDNEY, 'Australia/Sydney')).not.toContain('navaratri');
    expect(countInYear(2020, SYDNEY, 'Australia/Sydney', 'navaratri')).toBe(1);
  });

  it('Sankashti: Chaturthi touching no moonrise falls back to sunrise, as Karva Chauth does (Delhi 2025-10-10)', () => {
    const keys = keysOn(2025, 10, 10, DELHI, 330);
    expect(keys).toContain('karva_chauth');
    expect(keys).toContain('sankashti_chaturthi');
    expect(countInYear(2025, DELHI, 330, 'sankashti_chaturthi')).toBe(12);
  });

  it('Smarta Ekadashi: vriddha day 1 before a kshaya Dwadashi, matching the yearly list (Chennai 2030-03-15)', () => {
    const day1 = keysOn(2030, 3, 15, CHENNAI, 330);
    const day2 = keysOn(2030, 3, 16, CHENNAI, 330);
    expect(day1).toEqual(expect.arrayContaining(['smarta_ekadashi', 'ekadashi']));
    expect(day1).not.toContain('vaishnava_ekadashi');
    expect(day2).toContain('vaishnava_ekadashi');
    expect(day2).not.toContain('smarta_ekadashi');
    const yearly = computeEkadashiDatesForYear(2030, CHENNAI, { timezone: 330 })
      .map((d) => d.toISOString().slice(0, 10));
    expect(yearly).toContain('2030-03-15');
  });

  it('Onam: a solar-month festival is not suppressed by an Adhika Bhadrapada (Kochi 2012-08-29)', () => {
    const r = getDailyPanchang(new Date(Date.UTC(2012, 7, 29, 12)), KOCHI, { timezone: 330, region: 'kerala' })!;
    expect(r.calendar.chandramasa.isAdhika).toBe(true);
    expect(r.festivals.map((f) => f.key)).toContain('onam');
    expect(countInYear(2012, KOCHI, 330, 'onam', 'kerala')).toBe(1);
  });
});

/**
 * External: the Kanchi Kamakoti Peetham article "Hindu Calendars". Magha was lost in 1983; Jan 15 to Feb 12
 * was Pausha kshaya, and a lost month's festival is observed on the same tithi of the kshaya month, its
 * example being Maha Shivaratri 1983 (Magha Krishna Chaturdashi).
 */
describe('festivals of the month lost in 1983', () => {
  const CITIES: Array<[string, { latitude: number; longitude: number }, number | string]> = [
    ['Delhi', DELHI, 330], ['Chennai', CHENNAI, 330], ['Kochi', KOCHI, 330],
    ['Sydney', SYDNEY, 'Australia/Sydney'],
    ['New York', { latitude: 40.7128, longitude: -74.006 }, 'America/New_York'],
    ['London', { latitude: 51.5074, longitude: -0.1278 }, 'Europe/London'],
  ];
  const localDay = (d: Date, timeZone: number | string): string =>
    typeof timeZone === 'number'
      ? new Date(d.getTime() + timeZone * 60_000).toISOString().slice(0, 10)
      : new Intl.DateTimeFormat('en-CA', { timeZone }).format(d);

  for (const [city, loc, timezone] of CITIES) {
    it(`${city}: Vasant Panchami and Maha Shivaratri fall once, inside Pausha kshaya`, () => {
      const year = computeFestivalsForYear(1983, loc, { timezone });
      const on = (key: string): string[] =>
        year.filter((f) => f.festival.key === key).map((f) => localDay(f.date, timezone));
      for (const key of ['vasant_panchami', 'maha_shivaratri']) {
        const days = on(key);
        expect(days).toHaveLength(1);
        expect(days[0]! >= '1983-01-15' && days[0]! <= '1983-02-12').toBe(true);
      }
      expect(on('masik_shivaratri')).not.toContain(on('maha_shivaratri')[0]);
    });
  }

  it('keeps the published month name, and the instant view agrees on the festival', () => {
    const r = getDailyPanchang(new Date(Date.UTC(1983, 1, 11, 12)), DELHI, { timezone: 330, masaSystem: 'amanta' })!;
    expect(r.calendar.chandramasa.amantaIndex).toBe(9);
    expect(r.calendar.chandramasa.isAdhika).toBe(false);
    const instant = getInstantPanchang(new Date(Date.UTC(1983, 1, 11, 12)), DELHI)!;
    const keys = instant.festivals.map((f) => f.key);
    expect(keys).toContain('maha_shivaratri');
    expect(keys).not.toContain('masik_shivaratri');
  });
});

/**
 * Every festival that is not a recurring observance falls exactly once in a civil year. The hard years are in
 * the sample: 1963 and 2088 (Ashtami between two nishitas), 1983 (a lost month), 2002 (Hasta between two
 * aparahnas). The Go twin walks 1900 to 2100 when FESTIVALS_FULL=1.
 */
describe('once-a-year festivals', () => {
  const RECURRING = new Set([
    'shravan_somvar', 'mangala_gauri', 'kartik_somvar', 'magha_shanivar', 'bonalu',
    'smarta_ekadashi', 'vaishnava_ekadashi', 'ekadashi', 'sankashti_chaturthi', 'vinayaka_chaturthi',
    'masik_shivaratri', 'masik_karthigai', 'pradosha', 'ravi_pushya', 'guru_pushya',
    'sankranti', 'surya_grahan', 'chandra_grahan',
  ]);
  /** Known gap: a sunrise-Purnima rule that skips or doubles some years. No Himachal source for the real rule yet. */
  const KNOWN_EXCEPTIONS = new Set(['phagli']);
  const YEARS = [1963, 1983, 2002, 2088, ...Array.from({ length: 10 }, (_, i) => 2024 + i)];
  const CITIES: Array<[string, { latitude: number; longitude: number }, number | string]> = [
    ['Delhi', DELHI, 330],
    ['Mumbai', { latitude: 19.076, longitude: 72.8777 }, 330],
    ['Kolkata', { latitude: 22.5726, longitude: 88.3639 }, 330],
    ['Guwahati', { latitude: 26.1445, longitude: 91.7362 }, 330],
    ['New York', { latitude: 40.7128, longitude: -74.006 }, 'America/New_York'],
    ['Singapore', { latitude: 1.3521, longitude: 103.8198 }, 480],
  ];

  for (const [city, loc, timezone] of CITIES) {
    it(`${city}: each falls exactly once in every sampled year`, () => {
      const perYear = YEARS.map((year) => {
        const counts = new Map<string, number>();
        for (const f of computeFestivalsForYear(year, loc, { timezone })) {
          counts.set(f.festival.key, (counts.get(f.festival.key) ?? 0) + 1);
        }
        return { year, counts };
      });
      const keys = new Set(perYear.flatMap(({ counts }) => [...counts.keys()]).filter((k) => !RECURRING.has(k)));
      expect(keys.size).toBe(70);
      const wrong = perYear.flatMap(({ year, counts }) =>
        [...keys]
          .filter((k) => !KNOWN_EXCEPTIONS.has(k) && counts.get(k) !== 1)
          .map((k) => `${k} ${year} x${counts.get(k) ?? 0}`));
      expect(wrong).toEqual([]);
    });
  }
});
