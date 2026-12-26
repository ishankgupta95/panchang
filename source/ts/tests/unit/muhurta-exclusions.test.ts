/** The months and days a muhurta rule can leave out, and their edges. */
import { describe, it, expect } from 'vitest';
import {
  scoreMuhurta, computeAuspiciousDatesInRange, computeSankrantisForYear, getDailyPanchang, STOCK_MUHURTA_RULES,
} from '../../src/index';
import type { MuhurtaRule, MasaSystem } from '../../src/index';

const LUCKNOW = { latitude: 26.8467, longitude: 80.9462 };
const IST = 330;
const noon = (date: string): Date => new Date(`${date}T06:30:00Z`);
const score = (date: string, rule: MuhurtaRule, masaSystem: MasaSystem = 'purnimanta') =>
  scoreMuhurta(noon(date), LUCKNOW, rule, { timezone: IST, masaSystem });
/** The factor code that takes the day out, or null. */
const barredBy = (date: string, rule: MuhurtaRule, masaSystem?: MasaSystem): string | null => {
  const r = score(date, rule, masaSystem);
  return r.factors.find((f) => f.axis === 'exclusion')?.code ?? null;
};
const isoDay = (d: Date): string => new Date(d.getTime() + IST * 60_000).toISOString().slice(0, 10);
const daysOf = (from: string, count: number): string[] =>
  Array.from({ length: count }, (_, i) => isoDay(new Date(noon(from).getTime() + i * 86_400_000)));

const vivah = STOCK_MUHURTA_RULES.vivah!;
const grihaPravesh = STOCK_MUHURTA_RULES.grihaPravesh!;

describe('the exclusions are off unless a rule asks', () => {
  it.each(['2026-12-30', '2027-03-20', '2027-09-17', '2027-01-07'])('%s', (date) => {
    expect(barredBy(date, { occasion: 'plain' })).toBeNull();
  });

  it('only vivah and grihaPravesh ask, among the stock rules', () => {
    const asks = (r: MuhurtaRule): boolean => [
      r.excludeKharmas, r.excludeChaturmas, r.excludeAmavasya, r.excludeSolarMonths, r.excludeLunarMonths,
    ].some((x) => x !== undefined);
    expect(Object.keys(STOCK_MUHURTA_RULES).filter((k) => asks(STOCK_MUHURTA_RULES[k]!)))
      .toEqual(['vivah', 'grihaPravesh']);
  });
});

describe('excludeKharmas', () => {
  const rule: MuhurtaRule = { occasion: 'x', excludeKharmas: true };

  it('goes by the Sun at sunrise and at sunset, so the day of a Sankranti in daylight counts', () => {
    const transits = [2026, 2027].flatMap((y) => computeSankrantisForYear(y, LUCKNOW, { timezone: IST }));
    expect(transits).toHaveLength(24);
    for (const { moment, rashi } of transits) {
      const day = isoDay(moment);
      const { rise, set } = getDailyPanchang(noon(day), LUCKNOW, { timezone: IST })!.sun;
      const isKharmas = (sign: number): boolean => sign === 8 || sign === 11;
      const [enters, leaves] = [isKharmas(rashi), isKharmas((rashi + 11) % 12)];
      const out = (moment <= set && enters) || (moment > rise && leaves);
      expect(barredBy(day, rule), day).toBe(out ? 'kharmas' : null);
      const [before, after] = [isoDay(new Date(noon(day).getTime() - 86_400_000)), daysOf(day, 2)[1]!];
      expect(barredBy(before, rule), before).toBe(leaves ? 'kharmas' : null);
      expect(barredBy(after, rule), after).toBe(enters ? 'kharmas' : null);
    }
  });

  it('the Sun enters Meena at 07:05 on 15 March 2027, after sunrise, and Dhanu at 10:30 on 16 December 2026', () => {
    for (const day of ['2027-03-15', '2026-12-16']) expect(barredBy(day, rule)).toBe('kharmas');
    for (const day of ['2027-03-14', '2026-12-15', '2027-01-15', '2027-04-15']) expect(barredBy(day, rule)).toBeNull();
  });

  it('names the sign', () => {
    expect(score('2026-12-30', rule).reasons).toEqual(['Kharmas (Sun in Dhanu)']);
    expect(score('2027-03-20', rule).reasons).toEqual(['Kharmas (Sun in Meena)']);
  });
});

describe('excludeChaturmas', () => {
  const rule: MuhurtaRule = { occasion: 'x', excludeChaturmas: true };
  /** Published Devshayani and Devuthani Ekadashi; in 2025 and 2026 the second begins after its day's sunrise. */
  const EKADASHIS: [string, string, 'at sunrise' | 'after sunrise'][] = [
    ['2023-06-29', '2023-11-23', 'at sunrise'], ['2025-07-06', '2025-11-01', 'after sunrise'],
    ['2026-07-25', '2026-11-20', 'after sunrise'], ['2027-07-14', '2027-11-10', 'at sunrise'],
  ];

  it.each(EKADASHIS)('%s to %s, which begins %s', (devshayani, devuthani, begins) => {
    const before = isoDay(new Date(noon(devshayani).getTime() - 86_400_000));
    expect(barredBy(before, rule)).toBeNull();
    expect(barredBy(devshayani, rule)).toBe('chaturmas');
    expect(daysOf(devuthani, 3).map((d) => barredBy(d, rule))).toEqual([begins === 'at sunrise' ? null : 'chaturmas', null, null]);
    expect(barredBy(isoDay(new Date(noon(devuthani).getTime() - 86_400_000)), rule)).toBe('chaturmas');
  });

  it('is one unbroken run a year, in both masa systems, with or without an adhika month', () => {
    // 2023 has Adhika Shravana, inside; 2026 Adhika Jyeshtha, outside; 2034 Adhika Ashadha, outside.
    const length: Record<number, number> = {};
    for (const year of [2023, 2025, 2026, 2034]) {
      const days = daysOf(`${year}-05-01`, 230);
      const out = days.map((d) => barredBy(d, rule) !== null);
      expect(days.map((d) => barredBy(d, rule, 'amanta') !== null)).toEqual(out);
      expect(out.filter((x, i) => x && !out[i - 1]), String(year)).toHaveLength(1);
      length[year] = out.filter(Boolean).length;
    }
    for (const year of [2025, 2026, 2034]) expect(Math.abs(length[year]! - 118)).toBeLessThanOrEqual(2);
    expect(Math.abs(length[2023]! - 148)).toBeLessThanOrEqual(2);
  }, 60_000);
});

describe('excludeAmavasya, excludeSolarMonths, excludeLunarMonths', () => {
  it('Amavasya is the tithi at sunrise', () => {
    const rule: MuhurtaRule = { occasion: 'x', excludeAmavasya: true };
    expect(daysOf('2027-01-05', 5).filter((d) => barredBy(d, rule) === 'amavasya')).toEqual(['2027-01-07']);
  });

  it('a lunar month is amanta whatever the masa system', () => {
    // 2027-04-25 is Chaitra Krishna by the amanta month, Vaishakha Krishna by the purnimanta one.
    const rule: MuhurtaRule = { occasion: 'x', excludeLunarMonths: [0] };
    for (const system of ['amanta', 'purnimanta'] as const) expect(barredBy('2027-04-25', rule, system)).toBe('lunar_month');
    expect(barredBy('2027-05-10', rule)).toBeNull();
  });

  it('a solar month is the sidereal sign at sunrise or at sunset', () => {
    const rule: MuhurtaRule = { occasion: 'x', excludeSolarMonths: [3] };
    expect(barredBy('2027-07-15', rule)).toBeNull();
    expect(barredBy('2027-07-25', rule)).toBe('solar_month');
    expect(barredBy('2027-08-20', rule)).toBeNull();
  });
});

describe('the stock wedding and housewarming rules', () => {
  const bare = (rule: MuhurtaRule): MuhurtaRule => ({
    ...rule, excludeKharmas: false, excludeChaturmas: false, excludeAmavasya: false, excludeSolarMonths: [], excludeLunarMonths: [],
  });

  it.each([
    ['2026-12-28', 'kharmas'], ['2026-12-30', 'kharmas'], ['2027-03-20', 'kharmas'], ['2027-09-17', 'chaturmas'],
    ['2027-01-07', 'kharmas'],
  ])('no wedding on %s (%s)', (date, code) => {
    expect(score(date, vivah)).toMatchObject({ score: 0, passes: false });
    expect(barredBy(date, vivah)).toBe(code);
  });

  it('no housewarming in Chaturmas or on Amavasya', () => {
    expect(barredBy('2027-09-17', grihaPravesh)).toBe('lunar_month');
    expect(barredBy('2027-01-07', grihaPravesh)).toBe('amavasya');
  });

  it('a day they still take scores as it did without the exclusions', () => {
    let taken = 0;
    for (const rule of [vivah, grihaPravesh]) {
      for (const date of [...daysOf('2027-01-01', 60), ...daysOf('2027-04-01', 60), ...daysOf('2027-11-01', 40)]) {
        const now = score(date, rule);
        if (now.factors[0]?.axis === 'exclusion') continue;
        taken++;
        expect(now).toEqual(score(date, bare(rule)));
      }
    }
    expect(taken).toBeGreaterThan(150);
  }, 60_000);

  it('Tamil weddings: Panguni and Aavani are open, Aadi, Purattasi and Margazhi are not', () => {
    const tamil: MuhurtaRule = {
      ...vivah, excludeKharmas: false, excludeChaturmas: false, excludeSolarMonths: [3, 5, 8],
    };
    const CHENNAI = { latitude: 13.0827, longitude: 80.2707 };
    const days = computeAuspiciousDatesInRange(
      tamil, noon('2027-01-01'), noon('2027-12-31'), CHENNAI, { timezone: IST, masaSystem: 'amanta' });
    const months = new Set(days.map((d) => d.panchang.calendar.masa.index));
    expect([...months].sort((a, b) => a - b)).toEqual([0, 1, 2, 4, 6, 7, 9, 10, 11]);
  }, 60_000);
});
