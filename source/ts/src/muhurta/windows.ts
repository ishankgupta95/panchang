import { getNakshatraIndexAtTime } from '../core/nakshatra';
import { isVishtiKarana } from '../core/bhadra';
import { getEclipseDuringDay } from '../astronomy/eclipse';
import { getSiderealMoonLongitude } from '../astronomy/moon';
import { findTransitionTime, STANDARD_PRECISION } from '../utils/search';
import { formatInZone } from '../utils/timezone';
import { NAKSHATRA_SPAN } from '../utils/constants';
import type { MuhurtaWindowRule } from './engine';
import type { AyanamsaType } from '../types/options';
import type { DailyPanchangResult } from '../types/panchang';
import type { TimePeriod } from '../types/elements';

type Span = readonly [startMs: number, endMs: number];

const HOUR_MS = 3_600_000;
const MIN_WINDOW_MS = 5 * 60_000;
/** The day's tithis and nakshatras are listed as starting this long after the one before ends. */
const SEAM_MS = 1;
const MAGHA = 9;
const MULA = 18;
const REVATI = 26;
const PURNIMA = 14;

/** Sorted, disjoint spans in, sorted, disjoint spans out. */
function overlap(a: readonly Span[], b: readonly Span[]): Span[] {
  const out: Span[] = [];
  for (const [aStart, aEnd] of a) {
    for (const [bStart, bEnd] of b) {
      const start = Math.max(aStart, bStart);
      const end = Math.min(aEnd, bEnd);
      if (end > start) out.push([start, end]);
    }
  }
  return out;
}

function without(spans: readonly Span[], [cutStart, cutEnd]: Span): Span[] {
  const out: Span[] = [];
  for (const [start, end] of spans) {
    if (Math.min(end, cutStart) > start) out.push([start, Math.min(end, cutStart)]);
    if (end > Math.max(start, cutEnd)) out.push([Math.max(start, cutEnd), end]);
  }
  return out;
}

function joined(spans: readonly Span[]): Span[] {
  const out: Span[] = [];
  for (const [start, end] of spans) {
    const last = out[out.length - 1];
    if (last !== undefined && start - last[1] <= SEAM_MS) out[out.length - 1] = [last[0], Math.max(last[1], end)];
    else out.push([start, end]);
  }
  return out;
}

/** The first quarter of Magha and Mula and the last of Revati, as quarters of the time the Moon spends in the nakshatra. */
function gandantaSpans(p: DailyPanchangResult, ayanamsa: AyanamsaType): Span[] {
  const out: Span[] = [];
  const dayEnd = p.sun.nextRise.getTime();
  for (const { index, startTime, endTime } of p.angas.nakshatras) {
    if (index !== MAGHA && index !== MULA && index !== REVATI) continue;
    const start = startTime!.getTime();
    let end = endTime!.getTime();
    if (end >= dayEnd) {
      const getMoon = (d: Date): number => getSiderealMoonLongitude(d, ayanamsa);
      const indexAt = (d: Date): number => getNakshatraIndexAtTime(d, getMoon);
      if (indexAt(p.sun.nextRise) === index) {
        end = findTransitionTime(
          p.sun.nextRise, new Date(dayEnd + 36 * HOUR_MS), index, indexAt,
          STANDARD_PRECISION.maxIterations, STANDARD_PRECISION.toleranceMs,
          { angleAt: getMoon, spanDeg: NAKSHATRA_SPAN },
        ).getTime();
      }
    }
    const quarter = Math.floor((end - start) / 4);
    out.push(index === REVATI ? [end - quarter, end] : [start, start + quarter]);
  }
  return out;
}

/** The stretches of the Hindu day that `window` allows, in time order; needs a day built with its end times. */
export function muhurtaWindows(
  p: DailyPanchangResult, window: MuhurtaWindowRule, ayanamsa: AyanamsaType,
): TimePeriod[] {
  const rise = p.sun.rise.getTime();
  const set = p.sun.set.getTime();
  const dayEnd = p.sun.nextRise.getTime();
  const spansOf = (
    list: readonly { index: number; startTime: Date | null; endTime: Date | null }[],
    wanted: (index: number) => boolean,
  ): Span[] => list.filter((e) => wanted(e.index)).map(
    (e): Span => [Math.max(rise, e.startTime!.getTime()), Math.min(dayEnd, e.endTime!.getTime())],
  );

  const close = window.daylightShare === undefined
    ? dayEnd : Math.min(dayEnd, rise + Math.floor((set - rise) * window.daylightShare));
  let spans: Span[] = [[rise, close]];
  if (window.nakshatras) spans = overlap(spans, spansOf(p.angas.nakshatras, (i) => window.nakshatras!.includes(i)));
  if (window.tithis) spans = overlap(spans, spansOf(p.angas.tithis, (i) => window.tithis!.includes(i)));

  const cuts: Span[] = [];
  if (window.excludeYogas) cuts.push(...spansOf(p.angas.yogas, (i) => window.excludeYogas!.includes(i)));
  if (window.excludeVishti) cuts.push(...spansOf(p.angas.karanas, isVishtiKarana));
  if (window.excludeFixedKaranas) cuts.push(...spansOf(p.angas.karanas, (i) => i === 0 || i > 56));
  if (window.excludeGandanta) cuts.push(...gandantaSpans(p, ayanamsa));
  // One that peaks after the Moon has set is the next day's eclipse, though the Moon sets in it.
  const eclipse = p.eclipse ?? (p.angas.tithis.some((t) => t.index === PURNIMA)
    ? getEclipseDuringDay(p.sun.nextRise, new Date(dayEnd + 6 * HOUR_MS), p.location) : null);
  if (eclipse !== null && eclipse.subtype !== 'penumbral') {
    // The Sun is up by day and the full Moon by night: the rest of the eclipse is not seen here.
    const up: Span = eclipse.kind === 'solar' ? [rise, set] : [set, dayEnd];
    cuts.push(...overlap([[eclipse.start.getTime(), eclipse.end.getTime()]], [up]));
  }
  for (const cut of cuts) spans = without(spans, cut);

  const latestStart = window.latestStartHours === undefined
    ? dayEnd : rise + Math.floor(window.latestStartHours * HOUR_MS);
  const { offsetMinutes } = p.timezone;
  return joined(spans)
    .filter(([start, end]) => end - start >= MIN_WINDOW_MS && start <= latestStart)
    .map(([startMs, endMs]) => {
      const start = new Date(startMs);
      const end = new Date(endMs);
      return { start, end, startLocal: formatInZone(start, offsetMinutes), endLocal: formatInZone(end, offsetMinutes) };
    });
}
