import { getDailyPanchang } from '../core/panchang';
import { getSiderealSunLongitude } from '../astronomy/sun';
import { isAstaDay } from '../astronomy/asta';
import { computeVaraTithiYogas } from './varaTithiYogas';
import { muhurtaWindows } from './windows';
import { validateLocation, validateDate, validateLocalYearWindow } from '../utils/validation';
import { localYearWindow, civilDayStepper, clampToSupported } from '../utils/timezone';
import type { MuhurtaFactor } from './muhurtaTableTypes';
import type { GeoLocation } from '../types/location';
import type { Language, AyanamsaType, MasaSystem, PanchangSection } from '../types/options';
import type { DailyPanchangResult } from '../types/panchang';
import type { TimePeriod } from '../types/elements';

/**
 * Rule indices: tithi 0..29 (0 = Shukla Pratipada, 29 = Amavasya), nakshatra 0..26
 * (Ashwini = 0), vara 0..6 (Sunday = 0), yoga 0..26 (Vishkambha = 0).
 */
export type { MuhurtaFactor } from './muhurtaTableTypes';

/**
 * When within the Hindu day, sunrise to next sunrise, an occasion may be held: while a good nakshatra and a good tithi
 * run together, less the times left out. Windows under five minutes are dropped, and so is the time of an eclipse while
 * it is above the horizon, unless it is penumbral.
 */
export interface MuhurtaWindowRule {
  /** Any nakshatra when unset. */
  readonly nakshatras?: readonly number[];
  /** Any tithi when unset. */
  readonly tithis?: readonly number[];
  /** Weekdays of the Hindu day; any when unset. */
  readonly varas?: readonly number[];
  readonly excludeYogas?: readonly number[];
  /** Vishti karana, which is Bhadra. */
  readonly excludeVishti?: boolean;
  /** Shakuni, Chatushpada, Naga and Kimstughna, from the second half of Krishna Chaturdashi to the first of Shukla Pratipada. */
  readonly excludeFixedKaranas?: boolean;
  /** The first quarter of Magha and of Mula, and the last of Revati. */
  readonly excludeGandanta?: boolean;
  /** Only this share of the daylight, from sunrise: 1 is until sunset. The whole Hindu day when unset. */
  readonly daylightShare?: number;
  /** A window must open within this many hours of sunrise. */
  readonly latestStartHours?: number;
}

export interface MuhurtaRule {
  occasion: string;
  name?: string;
  auspiciousTithis?: readonly number[];
  inauspiciousTithis?: readonly number[];
  auspiciousNakshatras?: readonly number[];
  inauspiciousNakshatras?: readonly number[];
  auspiciousVaras?: readonly number[];
  inauspiciousVaras?: readonly number[];
  auspiciousYogas?: readonly number[];
  inauspiciousYogas?: readonly number[];
  /** `'ignore'` (the default), `'penalize'` (−15) or `'exclude'`, which vetoes seven whole tithis. */
  bhadra?: 'ignore' | 'penalize' | 'exclude';
  /** @deprecated Use {@link MuhurtaRule.bhadra}; when both are set, `bhadra` wins. */
  excludeBhadra?: boolean;
  /** Tithi 10 / 25 at sunrise. */
  excludeEkadashi?: boolean;
  requirePaksha?: 'shukla' | 'krishna';
  /** An adhika month at sunrise. */
  excludeAdhikaMasa?: boolean;
  /** The whole of a day with an eclipse, seen from the location or not. */
  excludeEclipse?: boolean;
  excludeGandaMula?: boolean;
  /** Only a Panchaka carrying a dosha vetoes; a Wednesday or Thursday spell ("Samanya") has none. */
  excludePanchaka?: boolean;
  /** Kharmas: the Sun in sidereal Dhanu or Meena at sunrise or at the next one, so the Hindu day of the Sankranti counts. */
  excludeKharmas?: boolean;
  /**
   * Chaturmas by the tithi at sunrise: from the first sunrise in Ashadha Shukla Ekadashi or later, up to but not
   * including the first in Kartika Shukla Ekadashi or later. An adhika month inside it counts; Adhika Ashadha does not.
   */
  excludeChaturmas?: boolean;
  /** Amavasya at sunrise. */
  excludeAmavasya?: boolean;
  /** The Sun's sidereal sign at sunrise or at the next one, 0 = Mesha … 11 = Meena. */
  excludeSolarMonths?: readonly number[];
  /** Amanta lunar month at sunrise whatever `masaSystem` says, 0 = Chaitra … 11 = Phalguna. */
  excludeLunarMonths?: readonly number[];
  /** Pitru Paksha: the dark half of amanta Bhadrapada, by the tithi at sunrise. */
  excludePitruPaksha?: boolean;
  /**
   * The asta (combustion) of Venus or Jupiter as the location sees it, from last sight to first, with three days before
   * and three after.
   */
  excludeCombustion?: boolean;
  /**
   * With this set a day that has a window passes, and one that has none does not. The score then ranks the days, from
   * 50 up, by the tithi, nakshatra and yoga that open the longest window instead of those at sunrise. The special yogas
   * and `bhadra` still speak of the whole day.
   */
  window?: MuhurtaWindowRule;
  /** Score the classical Vara x Tithi yogas at +10 / −15. Defaults to `true`. */
  varaTithiYogas?: boolean;
}

export interface MuhurtaScore {
  date: Date;
  /** 0..100. */
  score: number;
  /** Clears every hard exclusion and scores ≥ 50. */
  passes: boolean;
  /** English diagnostics: unlocalized, not a stable format, branch on `factors`. */
  reasons: string[];
  factors: MuhurtaFactor[];
  /** Only when the rule has a `window`: the times that suit, in order. Empty when the day does not pass. */
  windows?: TimePeriod[];
}

export interface MuhurtaDay extends MuhurtaScore {
  panchang: DailyPanchangResult;
}

export interface MuhurtaScoreOptions {
  /** UTC offset in minutes, or an IANA zone name. */
  timezone: number | string;
  /** Defaults to `'lahiri'`. */
  ayanamsa?: AyanamsaType;
  language?: Language;
  /** Defaults to `'purnimanta'`. */
  masaSystem?: MasaSystem;
}

/** Everything {@link scoreFromPanchang} reads beyond the sections every day computes: the
 * eclipse, and the Bhadra that `lunarWindows` brings. No value depends on which sections were
 * asked for (INTERPOLATE_ALWAYS in `core/panchang.ts`), so these score a day as a full one does. */
const SCORED_SECTIONS: readonly PanchangSection[] = ['eclipse', 'lunarWindows'];

/**
 * Score one day against a muhurta rule; baseline 50, exclusions zero it outright.
 * @param date Any `Date` within the local calendar day to evaluate.
 */
export function scoreMuhurta(
  date: Date,
  location: GeoLocation,
  rule: MuhurtaRule,
  options: MuhurtaScoreOptions,
): MuhurtaScore {
  validateDate(date);
  validateLocation(location);
  const panchang = getDailyPanchang(date, location, {
    ...options,
    sections: SCORED_SECTIONS,
    // A window needs the end times, also when a caller's own options object turns them off.
    ...(rule.window && { computeEndTimes: true }),
  });
  if (panchang === null) {
    return {
      date,
      score: 0,
      passes: false,
      reasons: ['polar location with no sunrise, Hindu day undefined'],
      factors: [{ code: 'no_sunrise', axis: 'exclusion', delta: 0 }],
      ...(rule.window && { windows: [] }),
    };
  }
  return scoreFromPanchang(panchang, rule, options.ayanamsa);
}

/**
 * Every civil day of `options.timezone` from `start` to `end` inclusive, each at start's local
 * time of day, best score first; failures omitted unless asked for.
 */
export function computeAuspiciousDatesInRange(
  rule: MuhurtaRule,
  start: Date,
  end: Date,
  location: GeoLocation,
  options: MuhurtaScoreOptions & { includeFailures?: boolean },
): MuhurtaDay[] {
  validateDate(start);
  validateDate(end);
  validateLocation(location);
  if (start.getTime() > end.getTime()) {
    throw new RangeError(`start (${start.toISOString()}) must be ≤ end (${end.toISOString()})`);
  }
  return scoreCivilDays(rule, start.getTime(), end.getTime(), location, options);
}

export function scoreCivilDays(
  rule: MuhurtaRule,
  startMs: number,
  endMs: number,
  location: GeoLocation,
  options: MuhurtaScoreOptions & { includeFailures?: boolean },
): MuhurtaDay[] {
  const out: MuhurtaDay[] = [];
  const dayOptions = rule.window ? { ...options, computeEndTimes: true } : options;
  const next = civilDayStepper(startMs, options.timezone);
  for (let t = next(); t <= endMs; t = next()) {
    const panchang = getDailyPanchang(new Date(clampToSupported(t)), location, dayOptions);
    if (panchang === null) continue;
    const result = scoreFromPanchang(panchang, rule, options.ayanamsa);
    if (result.passes || options.includeFailures) {
      out.push({ ...result, panchang });
    }
  }

  out.sort((a, b) => b.score - a.score);
  return out;
}

/**
 * @internal {@link scoreCivilDays} for a caller that keeps only the scores, as `buildMuhurtaTable`
 * does: each day is built with {@link SCORED_SECTIONS}, and with anga end times only for a rule with a
 * `window` (the special yogas are found from the tithi and nakshatra spans either way), which scores it
 * exactly as the full day does, and no panchang is kept. The same days in the same order.
 */
export function scoreOnlyCivilDays(
  rule: MuhurtaRule,
  startMs: number,
  endMs: number,
  location: GeoLocation,
  options: MuhurtaScoreOptions & { includeFailures?: boolean },
): MuhurtaScore[] {
  const out: MuhurtaScore[] = [];
  const dayOptions = { ...options, sections: SCORED_SECTIONS, computeEndTimes: rule.window !== undefined };
  const next = civilDayStepper(startMs, options.timezone);
  for (let t = next(); t <= endMs; t = next()) {
    const panchang = getDailyPanchang(new Date(clampToSupported(t)), location, dayOptions);
    if (panchang === null) continue;
    const result = scoreFromPanchang(panchang, rule, options.ayanamsa);
    if (result.passes || options.includeFailures) out.push(result);
  }

  out.sort((a, b) => b.score - a.score);
  return out;
}

const DHANU = 8;
const MEENA = 11;
const ASHADHA = 3;
const KARTIKA = 7;

function isChaturmas(amantaMasa: number, isAdhika: boolean, tithi: number): boolean {
  if (amantaMasa === ASHADHA) return !isAdhika && tithi >= 10;
  if (amantaMasa === KARTIKA) return isAdhika || tithi < 10;
  return amantaMasa > ASHADHA && amantaMasa < KARTIKA;
}

/** The Sun's signs at sunrise and at the next one: two on the Hindu day of a Sankranti. */
function solarMonthsOf(p: DailyPanchangResult, ayanamsa: AyanamsaType): readonly number[] {
  return [p.calendar.masa.index, Math.floor(getSiderealSunLongitude(p.sun.nextRise, ayanamsa) / 30) % 12];
}

const BHADRAPADA = 5;
/** Further into a window than the search for the end of a tithi can be out, and well inside the shortest one. */
const INSIDE_MS = 60_000;

/** The last of these to have begun by `ms`. */
function runningAt<T extends { startTime: Date | null }>(list: readonly T[], ms: number): T {
  let found = list[0]!;
  for (const element of list) if (element.startTime !== null && element.startTime.getTime() <= ms) found = element;
  return found;
}

function longest(windows: readonly TimePeriod[]): TimePeriod {
  const length = (w: TimePeriod): number => w.end.getTime() - w.start.getTime();
  let best = windows[0]!;
  for (const w of windows) if (length(w) > length(best)) best = w;
  return best;
}

function scoreFromPanchang(p: DailyPanchangResult, rule: MuhurtaRule, ayanamsa: AyanamsaType = 'lahiri'): MuhurtaScore {
  const zero = (date: Date, reason: string, code: string): MuhurtaScore => {
    const score = excluded(date, reason, code);
    return rule.window ? { ...score, windows: [] } : score;
  };
  const reasons: string[] = [];
  const factors: MuhurtaFactor[] = [];
  let score = 50;
  let passes = true;

  const tithiAtSunrise = p.angas.tithis[0]!.index;
  const nakAtSunrise = p.angas.nakshatras[0]!.index;
  const yogaAtSunrise = p.angas.yogas[0]!.index;
  const varaIdx = p.angas.vara.index;

  const bhadraMode = rule.bhadra ?? (rule.excludeBhadra ? 'exclude' : 'ignore');

  if (bhadraMode === 'exclude' && p.inauspicious.bhadra !== null) {
    return zero(p.date, 'Bhadra Kala active on this day', 'bhadra');
  }
  if (rule.excludeEkadashi) {
    const isEkadashi = tithiAtSunrise === 10 || tithiAtSunrise === 25;
    if (isEkadashi) {
      return zero(p.date, 'Ekadashi tithi at sunrise', 'ekadashi');
    }
  }
  if (rule.excludeEclipse && p.eclipse !== null) {
    return zero(p.date, `Eclipse overlap (${p.eclipse.subtype})`, 'eclipse');
  }
  if (rule.excludeAdhikaMasa && p.calendar.chandramasa.isAdhika) {
    return zero(p.date, 'Adhika (intercalary) lunar month', 'adhika_masa');
  }
  if (rule.excludeGandaMula && p.inauspicious.gandaMula.active) {
    return zero(p.date, `Ganda Mula nakshatra (${p.inauspicious.gandaMula.severity})`, 'ganda_mula');
  }
  const pk = p.inauspicious.panchakaInfo;
  if (rule.excludePanchaka && pk.active && pk.isDosha) {
    return zero(p.date, `Panchaka active (${pk.type})`, 'panchaka');
  }
  if (rule.requirePaksha) {
    const paksha = tithiAtSunrise < 15 ? 'shukla' : 'krishna';
    if (paksha !== rule.requirePaksha) {
      return zero(p.date, `paksha is ${paksha}, rule requires ${rule.requirePaksha}`, 'paksha');
    }
  }

  const solarMonths = rule.excludeKharmas || rule.excludeSolarMonths?.length
    ? solarMonthsOf(p, ayanamsa) : [];
  const { chandramasa } = p.calendar;
  const kharmas = solarMonths.find((m) => m === DHANU || m === MEENA);
  if (rule.excludeKharmas && kharmas !== undefined) {
    return zero(p.date, `Kharmas (Sun in ${kharmas === DHANU ? 'Dhanu' : 'Meena'})`, 'kharmas');
  }
  if (rule.excludeChaturmas && isChaturmas(chandramasa.amantaIndex, chandramasa.isAdhika, tithiAtSunrise)) {
    return zero(p.date, 'Chaturmas', 'chaturmas');
  }
  const solarMonth = solarMonths.find((m) => rule.excludeSolarMonths?.includes(m));
  if (solarMonth !== undefined) {
    return zero(p.date, `excluded solar month (${solarMonth})`, 'solar_month');
  }
  if (rule.excludeLunarMonths?.includes(chandramasa.amantaIndex)) {
    return zero(p.date, `excluded lunar month (${chandramasa.amantaIndex})`, 'lunar_month');
  }
  if (rule.excludeAmavasya && tithiAtSunrise === 29) {
    return zero(p.date, 'Amavasya tithi at sunrise', 'amavasya');
  }
  if (rule.excludePitruPaksha && chandramasa.amantaIndex === BHADRAPADA && !chandramasa.isAdhika && tithiAtSunrise >= 15) {
    return zero(p.date, 'Pitru Paksha', 'pitru_paksha');
  }

  if (rule.excludeCombustion) {
    if (isAstaDay('venus', p.sun.set, p.sun.nextRise, p.location)) {
      return zero(p.date, 'Venus is combust, or was or will be within three days', 'venus_combust');
    }
    if (isAstaDay('jupiter', p.sun.set, p.sun.nextRise, p.location)) {
      return zero(p.date, 'Jupiter is combust, or was or will be within three days', 'jupiter_combust');
    }
  }

  let windows: TimePeriod[] | undefined;
  let tithi = tithiAtSunrise;
  let nakshatra = nakAtSunrise;
  let yoga = yogaAtSunrise;
  if (rule.window) {
    if (rule.window.varas && !rule.window.varas.includes(varaIdx)) {
      return zero(p.date, `weekday not allowed (${varaIdx})`, 'weekday');
    }
    windows = muhurtaWindows(p, rule.window, ayanamsa);
    if (windows.length === 0) {
      return zero(p.date, 'no time of the day suits', 'no_window');
    }
    const inside = longest(windows).start.getTime() + INSIDE_MS;
    tithi = runningAt(p.angas.tithis, inside).index;
    nakshatra = runningAt(p.angas.nakshatras, inside).index;
    yoga = runningAt(p.angas.yogas, inside).index;
  }

  if (rule.auspiciousTithis?.includes(tithi)) {
    score += 10;
    reasons.push(`auspicious tithi (${tithi})`);
    factors.push({ code: 'auspicious_tithi', axis: 'tithi', index: tithi, delta: 10 });
  } else if (rule.inauspiciousTithis?.includes(tithi)) {
    score -= 15;
    reasons.push(`inauspicious tithi (${tithi})`);
    factors.push({ code: 'inauspicious_tithi', axis: 'tithi', index: tithi, delta: -15 });
  }

  if (rule.auspiciousNakshatras?.includes(nakshatra)) {
    score += 10;
    reasons.push(`auspicious nakshatra (${nakshatra})`);
    factors.push({ code: 'auspicious_nakshatra', axis: 'nakshatra', index: nakshatra, delta: 10 });
  } else if (rule.inauspiciousNakshatras?.includes(nakshatra)) {
    score -= 15;
    reasons.push(`inauspicious nakshatra (${nakshatra})`);
    factors.push({ code: 'inauspicious_nakshatra', axis: 'nakshatra', index: nakshatra, delta: -15 });
  }

  if (rule.auspiciousVaras?.includes(varaIdx)) {
    score += 10;
    reasons.push(`auspicious vara (${varaIdx})`);
    factors.push({ code: 'auspicious_vara', axis: 'vara', index: varaIdx, delta: 10 });
  } else if (rule.inauspiciousVaras?.includes(varaIdx)) {
    score -= 15;
    reasons.push(`inauspicious vara (${varaIdx})`);
    factors.push({ code: 'inauspicious_vara', axis: 'vara', index: varaIdx, delta: -15 });
  }

  if (rule.auspiciousYogas?.includes(yoga)) {
    score += 10;
    reasons.push(`auspicious yoga (${yoga})`);
    factors.push({ code: 'auspicious_yoga', axis: 'yoga', index: yoga, delta: 10 });
  } else if (rule.inauspiciousYogas?.includes(yoga)) {
    score -= 15;
    reasons.push(`inauspicious yoga (${yoga})`);
    factors.push({ code: 'inauspicious_yoga', axis: 'yoga', index: yoga, delta: -15 });
  }

  if (rule.varaTithiYogas !== false) {
    for (const vty of computeVaraTithiYogas(varaIdx, tithi)) {
      const delta = vty.polarity === 'auspicious' ? 10 : -15;
      score += delta;
      reasons.push(`${vty.type} yoga (vara x tithi, ${vty.polarity})`);
      factors.push({ code: `vara_tithi_${vty.type}`, axis: 'varaTithiYoga', delta });
    }
  }

  if (bhadraMode === 'penalize' && p.inauspicious.bhadra !== null && !rule.window?.excludeVishti) {
    score -= 15;
    reasons.push('Bhadra Kala active during part of the day');
    factors.push({ code: 'bhadra', axis: 'karana', delta: -15 });
  }

  for (const sy of p.specialYogas) {
    if (sy.type === 'amrit_siddhi' || sy.type === 'sarvartha_siddhi'
      || sy.type === 'ravi_pushya' || sy.type === 'guru_pushya') {
      score += 5;
      reasons.push(`${sy.type} bonus`);
      factors.push({ code: sy.type, axis: 'specialYoga', delta: 5 });
    }
    if (sy.type === 'jwalamukhi') {
      score -= 10;
      reasons.push('Jwalamukhi yoga penalty');
      factors.push({ code: 'jwalamukhi', axis: 'specialYoga', delta: -10 });
    }
  }

  score = Math.max(windows === undefined ? 0 : 50, Math.min(100, score));
  passes = score >= 50;

  return {
    date: p.date,
    score,
    passes,
    reasons,
    factors,
    ...(windows && { windows }),
  };
}

function excluded(date: Date, reason: string, code: string): MuhurtaScore {
  return {
    date,
    score: 0,
    passes: false,
    reasons: [reason],
    factors: [{ code, axis: 'exclusion', delta: 0 }],
  };
}

/** Every scored day in the local calendar year `year`, each queried at its local midnight. */
export function computeAuspiciousDatesForYear(
  year: number,
  rule: MuhurtaRule,
  location: GeoLocation,
  options: MuhurtaScoreOptions & { includeFailures?: boolean },
): MuhurtaDay[] {
  if (!Number.isInteger(year)) throw new RangeError(`year must be integer, got ${year}`);
  const [start, end] = localYearWindow(year, options.timezone);
  validateLocalYearWindow(year, start, end);
  validateLocation(location);
  return scoreCivilDays(rule, start, end, location, options);
}

/** @deprecated Renamed to {@link computeAuspiciousDatesInRange} in v5. */
export const findAuspiciousDates = computeAuspiciousDatesInRange;
