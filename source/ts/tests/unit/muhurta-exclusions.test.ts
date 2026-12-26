/** The months and days a muhurta rule can leave out, and their edges. */
import { describe, it, expect } from 'vitest';
import {
  scoreMuhurta, computeAuspiciousDatesInRange, computeSankrantisForYear, getDailyPanchang, STOCK_MUHURTA_RULES,
} from '../../src/index';
import type { MuhurtaRule, MasaSystem } from '../../src/index';

const LUCKNOW = { latitude: 26.8467, longitude: 80.9462 };
const DELHI = { latitude: 28.6139, longitude: 77.209 };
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

  it('the stock rules that ask: no season bars first rice, seemantham and travel', () => {
    const seasons = Object.entries(STOCK_MUHURTA_RULES).map(([k, r]) => [k, [
      r.excludeKharmas && 'kharmas', r.excludeChaturmas && 'chaturmas', r.excludeSolarMonths && 'solar',
      r.excludeLunarMonths && 'lunar', r.excludePitruPaksha && 'pitru', r.excludeCombustion && 'asta',
      r.excludeAdhikaMasa && 'adhika', r.excludeEclipse && 'eclipse',
    ].filter(Boolean).join(' ')]);
    expect(Object.fromEntries(seasons)).toEqual({
      vivah: 'kharmas chaturmas solar asta adhika', grihaPravesh: 'lunar asta adhika', vahanKharidi: 'pitru adhika',
      mundan: 'chaturmas solar asta adhika eclipse', upanayanam: 'chaturmas solar asta adhika eclipse',
      karnavedha: 'kharmas chaturmas adhika', aksharabhyasam: 'solar adhika',
      vidyarambh: 'adhika', shopOpening: 'adhika',
      namakarana: 'eclipse', annaprashan: '', seemantham: '', travelStart: '',
    });
  });
});

describe('excludeKharmas', () => {
  const rule: MuhurtaRule = { occasion: 'x', excludeKharmas: true };

  it('goes by the Sun at sunrise and at the next one, so the Hindu day of a Sankranti counts', () => {
    const transits = [2026, 2027].flatMap((y) => computeSankrantisForYear(y, LUCKNOW, { timezone: IST }));
    expect(transits).toHaveLength(24);
    for (const { moment, rashi } of transits) {
      const civil = isoDay(moment);
      const beforeSunrise = moment <= getDailyPanchang(noon(civil), LUCKNOW, { timezone: IST })!.sun.rise;
      const day = beforeSunrise ? isoDay(new Date(noon(civil).getTime() - 86_400_000)) : civil;
      const isKharmas = (sign: number): boolean => sign === 8 || sign === 11;
      const [enters, leaves] = [isKharmas(rashi), isKharmas((rashi + 11) % 12)];
      expect(barredBy(day, rule), day).toBe(enters || leaves ? 'kharmas' : null);
      const [before, after] = [isoDay(new Date(noon(day).getTime() - 86_400_000)), daysOf(day, 2)[1]!];
      expect(barredBy(before, rule), before).toBe(leaves ? 'kharmas' : null);
      expect(barredBy(after, rule), after).toBe(enters ? 'kharmas' : null);
    }
  });

  it('the Sun enters Meena at 07:05 on 15 March 2027, after sunrise, and Dhanu at 10:30 on 16 December 2026', () => {
    for (const day of ['2027-03-15', '2026-12-16']) expect(barredBy(day, rule)).toBe('kharmas');
    for (const day of ['2027-03-14', '2026-12-15', '2027-01-15', '2027-04-15']) expect(barredBy(day, rule)).toBeNull();
  });

  it('a Sankranti at night takes the day before it: the Sun enters Meena at 01:08 on 15 March 2026', () => {
    expect(barredBy('2026-03-14', rule)).toBe('kharmas');
    expect(barredBy('2026-03-13', rule)).toBeNull();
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

  it('a solar month is the sidereal sign at sunrise or at the next one', () => {
    const rule: MuhurtaRule = { occasion: 'x', excludeSolarMonths: [3] };
    expect(barredBy('2027-07-15', rule)).toBeNull();
    expect(barredBy('2027-07-25', rule)).toBe('solar_month');
    expect(barredBy('2027-08-20', rule)).toBeNull();
  });
});

describe('excludePitruPaksha', () => {
  const rule: MuhurtaRule = { occasion: 'x', excludePitruPaksha: true };

  it('is the dark half of amanta Bhadrapada: 27 September to 10 October 2026', () => {
    for (const system of ['amanta', 'purnimanta'] as const) {
      const out = daysOf('2026-09-15', 40).filter((d) => barredBy(d, rule, system) === 'pitru_paksha');
      expect([out[0], out[out.length - 1], out.length]).toEqual(['2026-09-27', '2026-10-10', 14]);
    }
  });
});

describe('the window of a rule', () => {
  const DAY = '2026-11-25';
  const p = getDailyPanchang(noon(DAY), LUCKNOW, { timezone: IST })!;
  const windowsOf = (window: NonNullable<MuhurtaRule['window']>, date = DAY) => score(date, { occasion: 'x', window });
  const span = (w: { start: Date; end: Date }): [Date, Date] => [w.start, w.end];

  it('is the whole Hindu day when nothing is asked, and only then given', () => {
    expect(windowsOf({}).windows!.map(span)).toEqual([[p.sun.rise, p.sun.nextRise]]);
    expect(score(DAY, { occasion: 'x' })).not.toHaveProperty('windows');
  });

  it('daylightShare and latestStartHours', () => {
    expect(windowsOf({ daylightShare: 1 }).windows!.map(span)).toEqual([[p.sun.rise, p.sun.set]]);
    for (const share of [3, Infinity]) {
      expect(windowsOf({ daylightShare: share }).windows!.map(span)).toEqual([[p.sun.rise, p.sun.nextRise]]);
    }
    for (const share of [0, -1, NaN]) expect(windowsOf({ daylightShare: share }).windows).toEqual([]);
    const half = windowsOf({ daylightShare: 0.5 }).windows![0]!;
    expect(half.end.getTime()).toBe(p.sun.rise.getTime() + Math.floor((p.sun.set.getTime() - p.sun.rise.getTime()) / 2));
    const second = p.angas.tithis[1]!;
    const opensAfter = (second.startTime!.getTime() - p.sun.rise.getTime()) / 3_600_000;
    expect(windowsOf({ tithis: [second.index], latestStartHours: opensAfter + 0.1 }).passes).toBe(true);
    expect(windowsOf({ tithis: [second.index], latestStartHours: opensAfter - 0.1 }).passes).toBe(false);
  });

  it('a day without one scores zero, with an empty list and the reason', () => {
    const none = windowsOf({ tithis: [] });
    expect(none).toMatchObject({ score: 0, passes: false, windows: [], factors: [{ code: 'no_window' }] });
    expect(windowsOf({ varas: [0] })).toMatchObject({ score: 0, windows: [], factors: [{ code: 'weekday' }] });
  });

  it('two good tithis in a row are one window, and a cut inside it makes two', () => {
    const tithis = p.angas.tithis.map((t) => t.index);
    expect(tithis.length).toBeGreaterThan(1);
    expect(windowsOf({ tithis }).windows).toHaveLength(1);
    for (const { index, startTime, endTime } of p.angas.yogas.slice(1, 2)) {
      const around = windowsOf({ excludeYogas: [index] }).windows!;
      expect(around[0]!.end).toEqual(startTime);
      if (endTime! < p.sun.nextRise) expect(around[1]!.start).toEqual(endTime);
    }
  });

  it('an eclipse is cut out while it is up: the Moon rose eclipsed on 3 March 2026', () => {
    const { eclipse, sun } = getDailyPanchang(noon('2026-03-03'), LUCKNOW, { timezone: IST })!;
    expect(eclipse!.start < sun.set && sun.set < eclipse!.end).toBe(true);
    const [before, after] = windowsOf({}, '2026-03-03').windows!;
    expect([before!.end, after!.start]).toEqual([sun.set, eclipse!.end]);
  });

  it('an eclipse the Moon sets in is cut out too, though it peaks after sunrise: Kolkata, 12 January 2047', () => {
    const kolkata = { latitude: 22.5726, longitude: 88.3639 };
    const at = (date: string) => getDailyPanchang(noon(date), kolkata, { timezone: IST })!;
    const eclipse = at('2047-01-12').eclipse!;
    expect([at('2047-01-11').eclipse, eclipse.kind, eclipse.subtype]).toEqual([null, 'lunar', 'total']);
    expect(eclipse.start < at('2047-01-12').sun.rise && at('2047-01-12').sun.rise < eclipse.peak).toBe(true);
    const { windows } = scoreMuhurta(noon('2047-01-11'), kolkata, { occasion: 'x', window: {} }, { timezone: IST });
    expect(windows!.map(span)).toEqual([[at('2047-01-11').sun.rise, eclipse.start]]);
  });

  it('the score goes by the tithi and yoga inside the window, not by those that end as it opens', () => {
    // Bhadra and Shukla Chaturthi end together at 11:24 in Delhi, and the wedding window opens in Panchami.
    const day = scoreMuhurta(noon('2025-05-01'), DELHI, vivah, { timezone: IST });
    const tithis = getDailyPanchang(noon('2025-05-01'), DELHI, { timezone: IST })!.angas.tithis;
    expect([tithis[0]!.index, tithis[1]!.index]).toEqual([3, 4]);
    expect(day.windows![0]!.start).toEqual(tithis[0]!.endTime);
    expect(day.factors).toContainEqual({ code: 'auspicious_tithi', axis: 'tithi', index: 4, delta: 10 });
    const afterVyatipata = scoreMuhurta(noon('2026-03-13'), DELHI, {
      occasion: 'x', varaTithiYogas: false, inauspiciousYogas: [16], window: { excludeYogas: [16], daylightShare: 1 },
    }, { timezone: IST });
    expect(afterVyatipata.windows).toHaveLength(1);
    expect(afterVyatipata.factors.filter((f) => f.axis === 'yoga')).toEqual([]);
  });

  it('an options object that turns the end times off changes nothing', () => {
    const shared = { timezone: IST, computeEndTimes: false };
    const plain = { timezone: IST };
    for (const rule of [vivah, STOCK_MUHURTA_RULES.vahanKharidi!]) {
      for (const date of ['2027-01-21', '2027-02-22', '2026-02-05']) {
        expect(scoreMuhurta(noon(date), DELHI, rule, shared)).toEqual(scoreMuhurta(noon(date), DELHI, rule, plain));
      }
      const days = (options: typeof plain) => computeAuspiciousDatesInRange(
        rule, noon('2026-02-01'), noon('2026-02-28'), DELHI, options);
      expect(days(shared)).toEqual(days(plain));
    }
  });

  it('an eclipse of the Moon by day, and a penumbral one, take nothing', () => {
    for (const [date, subtype] of [['2025-03-14', 'total'], ['2023-05-05', 'penumbral']] as const) {
      const { eclipse, sun } = getDailyPanchang(noon(date), LUCKNOW, { timezone: IST })!;
      expect(eclipse!.subtype).toBe(subtype);
      expect(windowsOf({}, date).windows!.map(span)).toEqual([[sun.rise, sun.nextRise]]);
    }
  });

  it('an eclipse of the Sun by day: 25 October 2022, to sunset', () => {
    const { eclipse, sun } = getDailyPanchang(noon('2022-10-25'), LUCKNOW, { timezone: IST })!;
    expect(windowsOf({}, '2022-10-25').windows!.map(span)).toEqual(
      eclipse!.end < sun.set ? [[sun.rise, eclipse!.start], [eclipse!.end, sun.nextRise]]
        : [[sun.rise, eclipse!.start], [sun.set, sun.nextRise]]);
  });

  it('gandanta is a quarter of the time in Magha, Mula and Revati', () => {
    for (const date of daysOf('2026-11-01', 60)) {
      const day = getDailyPanchang(noon(date), LUCKNOW, { timezone: IST })!;
      const mula = day.angas.nakshatras.find((n) => n.index === 18);
      if (!mula || mula.endTime! >= day.sun.nextRise) continue;
      const free = windowsOf({ nakshatras: [18], excludeGandanta: true }, date).windows!;
      const opens = mula.startTime!.getTime() + Math.floor((mula.endTime!.getTime() - mula.startTime!.getTime()) / 4);
      expect(free[0]!.start.getTime(), date).toBe(Math.max(opens, day.sun.rise.getTime()));
    }
  });

  it('a passing day scores 50 at least, whatever its tithi and weekday', () => {
    const days = computeAuspiciousDatesInRange(
      vivah, noon('2025-01-01'), noon('2027-12-31'), LUCKNOW, { timezone: IST, includeFailures: true });
    for (const d of days) expect([d.passes, d.score >= 50], isoDay(d.date)).toEqual(Array(2).fill(d.windows!.length > 0));
  }, 60_000);
});

describe('the stock wedding and housewarming rules', () => {
  const bare = (rule: MuhurtaRule): MuhurtaRule => ({
    ...rule, excludeCombustion: false, excludeKharmas: false, excludeChaturmas: false, excludeAmavasya: false, excludeSolarMonths: [], excludeLunarMonths: [],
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
      for (const date of [...daysOf('2026-01-01', 365), ...daysOf('2027-01-01', 365)]) {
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
    // 2025 has no Adhika month; Jupiter's asta, 12 June to 9 July, takes Mithuna.
    const CHENNAI = { latitude: 13.0827, longitude: 80.2707 };
    const days = computeAuspiciousDatesInRange(
      tamil, noon('2025-01-01'), noon('2025-12-31'), CHENNAI, { timezone: IST, masaSystem: 'amanta' });
    const months = new Set(days.map((d) => d.panchang.calendar.masa.index));
    expect([...months].sort((a, b) => a - b)).toEqual([0, 1, 4, 6, 7, 9, 10, 11]);
  }, 60_000);
});
