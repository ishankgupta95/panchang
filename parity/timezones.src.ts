/**
 * The time zone functions of `utils/timezone.ts`, in every IANA zone, and the offsets they were given.
 *
 * A port runs them on these offsets instead of its platform's, so its results do not depend on which
 * version of the zone data a machine has. `ci/timezones.sh` compares the platforms' own data.
 */

import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import {
  civilDayStepper, civilDayValue, clampToSupported, formatInZone, getLocalMidnightUtc, instantInCivilDay,
  localYearWindow, paddedYearWindow, resolveUtcOffset, utcDateMs, utcToLocalDisplay, wallClockToUtc,
} from '../source/ts/src/utils/timezone';

const DAY = 86_400_000;
const MINUTE = 60_000;

/** Every name in the IANA data, links included, without `Factory`. */
export const zoneNames = (repo: string): string[] =>
  readFileSync(join(repo, 'parity/zones.txt'), 'utf8').trimEnd().split('\n');

/** The offset at the start, then `[ms, offset]` for each change. */
export type Rule = readonly [number, ...(readonly [number, number])[]];

/** Looks once a day: no zone has ever changed twice in one. */
export function ruleOf(zone: string, fromMs: number, toMs: number): Rule {
  const at = (ms: number): number => resolveUtcOffset(zone, new Date(ms));
  const changes: [number, number][] = [];
  const first = at(fromMs);
  let current = first;
  for (let day = fromMs + DAY; day <= toMs; day += DAY) {
    const next = at(day);
    if (next === current) continue;
    let [lo, hi] = [day - DAY, day];
    while (hi - lo > 1) {
      const mid = Math.floor((lo + hi) / 2);
      if (at(mid) === current) lo = mid;
      else hi = mid;
    }
    changes.push([hi, next]);
    current = next;
  }
  return [first, ...changes];
}

/** What the rule of a year must cover: the functions look a day to each side of it. */
export const yearSpan = (year: number): [number, number] =>
  [Date.UTC(year - 1, 11, 1), Date.UTC(year + 1, 1, 1)];

/** Minutes from the change on the clock that is about to change. */
const AROUND = [-90, -60, -30, -1, 0, 1, 29, 30, 31, 59, 60, 61, 90, 119, 120, 1440];

/** Every function in one zone and year, one line a call. */
function lines(zone: string, year: number, [first, ...changes]: Rule): Record<string, string[]> {
  const wall: string[] = [];
  const edges: string[] = [];
  let before = first;
  for (const [ms, after] of changes) {
    edges.push(`${ms} ${formatInZone(new Date(ms - 1), before)} ${formatInZone(new Date(ms), after)}`);
    for (const minutes of AROUND) {
      const wallMs = ms + (before + minutes) * MINUTE;
      for (const hint of [undefined, before, after, 0]) {
        const [utc, offset] = wallClockToUtc(wallMs, zone, hint);
        wall.push(`${wallMs} ${hint ?? 'none'} ${utc} ${offset}`);
      }
    }
    before = after;
  }
  const days: string[] = [];
  for (let day = Date.UTC(year, 0, 1); day < Date.UTC(year + 1, 0, 1); day += DAY) {
    const midnight = getLocalMidnightUtc(new Date(day), resolveUtcOffset(zone, new Date(day))).getTime();
    days.push(`${day} ${instantInCivilDay(day, zone)} ${civilDayValue(day, zone)} ${midnight}`);
  }
  const steps: string[] = [];
  const [start, end] = localYearWindow(year, zone);
  for (const minutes of [0, 30, 150, 720, 1439]) {
    const next = civilDayStepper(start + minutes * MINUTE, zone);
    for (let i = 0; i < 366; i++) steps.push(String(next()));
  }
  return { edges, wall, days, steps, window: [`${start} ${end}`] };
}

const sha256 = (rows: readonly string[]): string =>
  createHash('sha256').update(rows.map((row) => `${row}\n`).join('')).digest('hex');

/** Settled history with something unusual in it, and two rules carried far ahead. */
const UNUSUAL: readonly (readonly [string, number])[] = [
  ['Pacific/Apia', 2011], // skips a date
  ['Pacific/Kwajalein', 1993], // the same
  ['Africa/Monrovia', 1972], // an offset with seconds
  ['America/Caracas', 2007],
  ['Asia/Pyongyang', 2015],
  ['Asia/Kolkata', 1945],
  ['Europe/London', 1968],
  ['America/New_York', 2090],
  ['Australia/Lord_Howe', 2090], // half an hour of daylight saving
];

/**
 * Which names there are, in any case, and which offsets a name can spell. Not the old names, such as
 * `US/Eastern`: some systems have them in a package of their own. `ci/timezones.sh` has every one.
 */
const NAMES = [
  'Asia/Kolkata', 'asia/kolkata', 'ASIA/KOLKATA', 'America/New_York', 'america/new_york', 'UTC', 'utc',
  'Etc/GMT+5', 'etc/gmt-14',
  '+05:30', '+0530', '+05', '-05', '-0330', '-00:30', '+23:59', '+00:00',
  '', ' ', 'Local', 'local', 'Z', 'UTC+5', 'GMT+5', '+5', '+5:30', '+24:00', '+05:60', '+05:30:00', '05:30', '\u221205:00',
  'Asia/Kolkata ', ' Asia/Kolkata', 'Asia//Kolkata', '/Asia/Kolkata', 'Asia/Kolkata/', 'Asia', 'Asia/', './UTC',
  '../zoneinfo/UTC', 'Asia/../UTC', 'posix/UTC', 'right/UTC', 'posixrules', 'localtime', 'Factory', 'Not/AZone',
  'zone.tab', 'tzdata.zi', 'Asia/K\u014dlkata', 'Asia/\u212aolkata', 'Etc/Unknown',
];

const codeOf = (f: () => number): number | string => {
  try {
    return f();
  } catch (e) {
    return (e as { code: string }).code;
  }
};

export function timezoneGolden(repo: string): object {
  const names = zoneNames(repo);
  const rules: Rule[] = [];
  const seen = new Map<string, number>();
  const zones: Record<string, number> = {};
  const results: object[] = [];
  for (const zone of names) {
    const rule = ruleOf(zone, ...yearSpan(2025));
    const key = JSON.stringify(rule);
    let index = seen.get(key);
    if (index === undefined) {
      index = rules.push(rule) - 1;
      seen.set(key, index);
      const { edges, ...rest } = lines(zone, 2025, rule);
      results.push({ edges, ...Object.fromEntries(Object.entries(rest).map(([k, v]) => [k, sha256(v)])) });
    }
    zones[zone] = index;
  }
  const summer = Date.UTC(2025, 6, 15);
  const formats: [number, number, string][] = [];
  for (const ms of [0, -1, 999, -999, Date.UTC(2025, 0, 14, 1, 39, 44, 172), utcDateMs(999, 11, 31), utcDateMs(1, 0, 1),
    utcDateMs(-5, 5, 1), utcDateMs(-12345, 5, 1), utcDateMs(12345, 5, 1)]) {
    for (const offset of [0, 330, 345, -300, -210, 840, -720, 1, -1, 59, -59, 3660, -3660, 5999, 6000, -6001]) {
      formats.push([ms, offset, formatInZone(new Date(ms), offset)]);
    }
  }
  return {
    zones: names.length,
    rules: rules.map((rule, i) => ({ rule, zones: names.filter((n) => zones[n] === i), ...results[i] })),
    unusual: UNUSUAL.map(([zone, year]) => {
      const rule = ruleOf(zone, ...yearSpan(year));
      const { steps, days, ...rest } = lines(zone, year, rule);
      return { zone, year, rule, ...rest, days: sha256(days!), steps: sha256(steps!) };
    }),
    names: NAMES.map((name) => [name, codeOf(() => resolveUtcOffset(name, new Date(summer)))]),
    offsets: [-721, -720, -1, 0, 330, 840, 841].map((o) => [o, codeOf(() => resolveUtcOffset(o, new Date(0)))]),
    fixed: [-720, -300, 0, 330, 840].map((offset) => {
      const next = civilDayStepper(1e12, offset);
      return {
        offset,
        wall: wallClockToUtc(1e12, offset),
        year: localYearWindow(2025, offset),
        steps: [next(), next(), next()],
        midnight: [1e12, -1, utcDateMs(50, 5, 1)].map((ms) => getLocalMidnightUtc(new Date(ms), offset).getTime()),
        display: utcToLocalDisplay(new Date(1e12), offset).getTime(),
        inDay: instantInCivilDay(19 * DAY, offset),
        value: civilDayValue(19 * DAY, offset),
      };
    }),
    formats,
    utcDates: [[2025, 0, 1], [2025, 12, 1], [2025, -1, 0], [50, 0, 1], [0, 0, 1], [-1, 5, 31], [2024, 1, 30]]
      .map(([y, m, d]) => [y, m, d, utcDateMs(y!, m!, d!)]),
    paddedYears: [[2025, 2025], [1900, 2100], [1899, 1900], [2100, 2101], [50, 60]]
      .map(([from, to]) => [from, to, ...paddedYearWindow(from!, to!).map((d) => d.getTime())]),
    clamped: [-1e13, -2208988800001, -2208988800000, 0, 4133980799999, 4133980800000, 1e13]
      .map((ms) => [ms, clampToSupported(ms)]),
  };
}
