/**
 * @tier 1  Reference-almanac shubh-dates calendars, 2025-2027 (Mumbai)
 *
 * The rule lists against the lists' own nakshatras, tithis and weekdays, then the
 * days themselves, and last the windows and asta printed for Delhi. Vivah is exempt
 * from tithi and weekday, the almanac applying no shuddhi for marriage.
 *
 * `FREQ` = 4: genuine cells appear at least 9 times in three years, strays at
 * most 3.
 */

import { describe, it, expect } from 'vitest';
import { computeAuspiciousDatesInRange, getDailyPanchang, scoreMuhurta, STOCK_MUHURTA_RULES } from '../../src/index';
import { isAstaDay } from '../../src/astronomy/asta';
import { readTestData } from '../testdata';

interface MuhuratDay {
  date: string;
  weekday: string;
  nakshatras: string[];
  tithis: string[];
}

const FIXTURE = readTestData<Record<string, MuhuratDay[]>>('almanac', 'almanac-muhurat-days-2025-2027.json');

const FREQ = 4;

const NAK_INDEX: Record<string, number> = {
  Ashwini: 0, Bharani: 1, Krittika: 2, Rohini: 3, Mrigashirsha: 4, Mrigashira: 4,
  Ardra: 5, Punarvasu: 6, Pushya: 7, Ashlesha: 8, Magha: 9,
  'Purva Phalguni': 10, 'Uttara Phalguni': 11, Hasta: 12, Chitra: 13,
  Swati: 14, Vishakha: 15, Anuradha: 16, Jyeshtha: 17, Moola: 18, Mula: 18,
  'Purva Ashadha': 19, 'Uttara Ashadha': 20, Shravana: 21, Dhanishta: 22, Dhanishtha: 22,
  Shatabhisha: 23, 'Purva Bhadrapada': 24, 'Uttara Bhadrapada': 25, Revati: 26,
};
/** As the almanac prints it, not the engine's tithi index. */
const TITHI_NUMBER: Record<string, number> = {
  Pratipada: 1, Dwitiya: 2, Tritiya: 3, Chaturthi: 4, Panchami: 5,
  Shashthi: 6, Saptami: 7, Ashtami: 8, Navami: 9, Dashami: 10,
  Ekadashi: 11, Dwadashi: 12, Trayodashi: 13, Chaturdashi: 14,
  Purnima: 15, Amavasya: 30,
};
const WEEKDAY_INDEX: Record<string, number> = {
  Sunday: 0, Monday: 1, Tuesday: 2, Wednesday: 3, Thursday: 4, Friday: 5, Saturday: 6,
};

const tithiNumberOf = (i: number) => (i === 29 ? 30 : (i % 15) + 1);

function frequent<T>(items: readonly T[], min = FREQ): Set<T> {
  const counts = new Map<T, number>();
  for (const x of items) counts.set(x, (counts.get(x) ?? 0) + 1);
  return new Set([...counts.entries()].filter(([, n]) => n >= min).map(([k]) => k));
}

const CASES = [
  { occasion: 'vivah', days: 233, tithiAndVara: false },
  { occasion: 'grihaPravesh', days: 121, tithiAndVara: true },
  { occasion: 'vahanKharidi', days: 311, tithiAndVara: true },
] as const;

describe.each(CASES)('$occasion: reference-almanac shubh-dates list parity, 2025-2027', ({ occasion, days, tithiAndVara }) => {
  const rows = FIXTURE[occasion]!;
  const rule = STOCK_MUHURTA_RULES[occasion]!;

  it(`fixture carries all ${days} published muhurat days`, () => {
    expect(rows.length).toBe(days);
  });

  it('operative nakshatra set matches the rule exactly', () => {
    const almanac = frequent(rows.flatMap((r) => r.nakshatras.map((n) => NAK_INDEX[n]!)));
    expect([...almanac].sort((a, b) => a - b))
      .toEqual([...(rule.auspiciousNakshatras ?? [])].sort((a, b) => a - b));
  });

  if (tithiAndVara) {
    it('the window allows every operative tithi number', () => {
      const almanac = frequent(rows.flatMap((r) => r.tithis.map((t) => TITHI_NUMBER[t]!)));
      const allowed = new Set(rule.window!.tithis!.map(tithiNumberOf));
      expect([...almanac].filter((n) => !allowed.has(n))).toEqual([]);
    });

    it('every auspicious tithi is one the almanac actually uses', () => {
      const almanac = frequent(rows.flatMap((r) => r.tithis.map((t) => TITHI_NUMBER[t]!)));
      const dead = (rule.auspiciousTithis ?? []).map(tithiNumberOf).filter((n) => !almanac.has(n));
      expect(dead).toEqual([]);
    });

    it('weekday lists agree with the almanac', () => {
      const almanac = frequent(rows.map((r) => WEEKDAY_INDEX[r.weekday]!));
      expect([...almanac].filter((v) => (rule.inauspiciousVaras ?? []).includes(v))).toEqual([]);
      expect((rule.auspiciousVaras ?? []).filter((v) => !almanac.has(v))).toEqual([]);
    });
  }
});

const MUMBAI = { latitude: 19.076, longitude: 72.8777 };
const noon = (date: string): Date => new Date(`${date}T06:30:00Z`);
const isoDay = (d: Date): string => new Date(d.getTime() + 330 * 60_000).toISOString().slice(0, 10);
const daysAfter = (date: string, n: number): string => isoDay(new Date(noon(date).getTime() + n * 86_400_000));

/**
 * `missed`: a barred yoga is the third yoga of the day, and the almanac opens a window under it all the same.
 * `extra`: windows of the library's on days the almanac leaves out, for a reason not found.
 */
const DAY_DIFFERENCES: Readonly<Record<string, { missed: string[]; extra: string[] }>> = {
  vivah: { missed: ['2025-11-06', '2026-02-24'], extra: ['2026-04-19', '2027-04-17'] },
  grihaPravesh: { missed: [], extra: ['2025-12-04'] },
  vahanKharidi: { missed: [], extra: [] },
};

describe('the stock rules pick the published days, 2025-2027', () => {
  it.each(Object.keys(DAY_DIFFERENCES))('%s', (occasion) => {
    const published = FIXTURE[occasion]!.map((d) => d.date);
    const picked = computeAuspiciousDatesInRange(
      STOCK_MUHURTA_RULES[occasion]!, noon('2025-01-01'), noon('2027-12-31'), MUMBAI, { timezone: 330 },
    ).map((d) => isoDay(d.date));
    expect({
      missed: published.filter((d) => !picked.includes(d)),
      extra: picked.filter((d) => !published.includes(d)).sort(),
    }).toEqual(DAY_DIFFERENCES[occasion]);
  }, 60_000);
});

interface DelhiFixture {
  windows: Record<string, [date: string, ...periods: [string, string][]][]>;
  asta: ['venus' | 'jupiter', string, string][];
}
const DELHI_FIXTURE = readTestData<DelhiFixture>('almanac', 'almanac-muhurta-windows-delhi.json');
const DELHI = { latitude: 28.6139, longitude: 77.209 };

/** Garbled rows (the times of two days run together), and 2026-02-24, whose barred yoga is the day's third. */
const WINDOW_DIFFERENCES: Readonly<Record<string, readonly string[]>> = {
  vivah: ['2023-06-01', '2024-02-29', '2026-02-24'],
  grihaPravesh: ['2027-11-11'],
  vahanKharidi: [],
};

describe('the windows are those printed for Delhi', () => {
  const minutes = (hhmm: string): number => Number(hhmm.slice(0, 2)) * 60 + Number(hhmm.slice(3, 5));
  const minutesIst = (d: Date): number => ((d.getTime() / 60_000 + 330) % 1440 + 1440) % 1440;
  const near = (a: number, b: number): boolean => Math.abs(((a - b + 2160) % 1440) - 720) <= 2.5;

  it.each([['vivah', 104], ['grihaPravesh', 51], ['vahanKharidi', 53]] as const)('%s, %i days', (occasion, count) => {
    const rows = DELHI_FIXTURE.windows[occasion]!;
    expect(rows).toHaveLength(count);
    const off = rows.filter(([date, ...periods]) => {
      const { windows } = scoreMuhurta(noon(date), DELHI, STOCK_MUHURTA_RULES[occasion]!, { timezone: 330 });
      return !periods.every(([from, to]) => windows!.some(
        (w) => near(minutesIst(w.start), minutes(from)) && near(minutesIst(w.end), minutes(to))));
    });
    expect(off.map(([date]) => date)).toEqual(WINDOW_DIFFERENCES[occasion]);
  }, 60_000);
});

describe('asta bars the days printed for Delhi, with three more on each side', () => {
  it.each(DELHI_FIXTURE.asta)('%s, %s to %s', (body, from, to) => {
    /** A time before sunrise belongs to the Hindu day before. */
    const hinduDay = (at: string): string => daysAfter(at.slice(0, 10), Number(at.slice(11, 13)) < 12 ? -1 : 0);
    const [first, last] = [daysAfter(hinduDay(from), -3), daysAfter(hinduDay(to), 3)];
    const isAsta = (date: string): boolean => {
      const { sun } = getDailyPanchang(noon(date), DELHI, { timezone: 330 })!;
      return isAstaDay(body, sun.set, sun.nextRise, DELHI);
    };
    expect(isAsta(daysAfter(first, -1))).toBe(false);
    expect(isAsta(daysAfter(last, 1))).toBe(false);
    for (let date = first; date <= last; date = daysAfter(date, 1)) {
      expect(isAsta(date), date).toBe(true);
      const { factors } = scoreMuhurta(noon(date), DELHI, { occasion: 'x', excludeCombustion: true }, { timezone: 330 });
      // Venus is named when both are combust.
      expect(['venus_combust', `${body}_combust`], date).toContain(factors[0]?.code);
    }
  });
});

describe('the months and days a rule leaves out hold no published day', () => {
  it.each(Object.keys(DAY_DIFFERENCES))('%s', (occasion) => {
    const rule = { ...STOCK_MUHURTA_RULES[occasion]! };
    delete rule.window;
    const left = FIXTURE[occasion]!.filter(({ date }) =>
      scoreMuhurta(noon(date), MUMBAI, rule, { timezone: 330 }).factors[0]?.axis === 'exclusion');
    expect(left.map((d) => d.date)).toEqual([]);
  }, 60_000);

  it('housewarming days are published in Kharmas and before Devuthani, so its rule goes by the lunar month', () => {
    const rule = { occasion: 'x', excludeKharmas: true, excludeChaturmas: true };
    const barred = FIXTURE.grihaPravesh!.filter(({ date }) =>
      scoreMuhurta(new Date(`${date}T06:30:00Z`), MUMBAI, rule, { timezone: 330 }).score === 0);
    expect(barred.length).toBeGreaterThan(10);
    expect(barred.map((d) => d.date)).toContain('2026-12-30');
  }, 60_000);
});
