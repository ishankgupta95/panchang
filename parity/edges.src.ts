/** Angles, input checks and corners of the slots and the searches: what no other golden of `utils/` has. */

import { createHash } from 'node:crypto';

import { degToRad, normalize360, radToDeg } from '../source/ts/src/utils/angle';
import { findTransitionTime, solveAngleCrossing } from '../source/ts/src/utils/search';
import { buildEqualSlots } from '../source/ts/src/utils/slots';
import {
  assertNakshatraIndex, assertTithiIndex, assertVaraIndex, validateDate, validateLocalYearWindow, validateLocation,
} from '../source/ts/src/utils/validation';

const bits = (x: number): string => {
  const view = new DataView(new ArrayBuffer(8));
  view.setFloat64(0, x);
  return view.getBigUint64(0).toString(16).padStart(16, '0');
};

/** `null` when it passes. A `RangeError` has no code. */
function refusal(check: () => void): [string, string] | null {
  try {
    check();
    return null;
  } catch (e) {
    return [(e as { code?: string }).code ?? (e as Error).name, (e as Error).message];
  }
}

/** Seven slots whose last end is a millisecond short unless it is counted from the whole. */
const anchoredSlots = (): object[] => [61, 115, 122].map((durationMs) => ({
  refMs: 0,
  durationMs,
  count: 7,
  ends: buildEqualSlots(new Date(0), durationMs, 7, (_, __, end) => end.getTime()),
}));

/** An index that changes some hours after the end of the search, which looks up to 24 hours further. */
function lateTransition(hoursAfter: number): number | string {
  const [start, end] = [0, 36 * 3600_000];
  try {
    return findTransitionTime(new Date(start), new Date(end), 0,
      (d) => (d.getTime() < end + hoursAfter * 3600_000 ? 0 : 1)).getTime();
  } catch (e) {
    return (e as { code: string }).code;
  }
}

const DAY = 86_400_000;
const FIRST = Date.UTC(1900, 0, 1);
const LAST = Date.UTC(2101, 0, 1) - 1;
const SLACK = 14 * 3600_000;

export function edgesGolden(uniform: (seed: number, count: number, range: number) => Iterable<number>): object {
  const angles = [
    0, -0, 360, -360, 720, -720, 359.99999999999994, -1e-20, 1e-20, -5e-324, 360.00000000000006, -359.99999999999994,
    1e17, -1e17, 1.7e308, NaN, Infinity, -Infinity, 180, 90.5, -90.5,
  ];
  const samples = 100_000;
  const digest = (seed: number, range: number, f: (x: number) => number): string => {
    const values = Float64Array.from([...uniform(seed, samples, range)], f);
    return createHash('sha256').update(new Uint8Array(values.buffer)).digest('hex');
  };
  const place = (latitude: number, longitude: number, elevation?: number) => ({
    place: [bits(latitude), bits(longitude), elevation === undefined ? null : bits(elevation)],
    refused: refusal(() => validateLocation({ latitude, longitude, elevation })),
  });
  const instants = [FIRST - 1, FIRST, 0, LAST, LAST + 1, 8.64e15, -8.64e15];
  const crossing = 1000.3;
  return {
    angles: angles.map((x) => ({
      x: bits(x), normalize360: bits(normalize360(x)), degToRad: bits(degToRad(x)), radToDeg: bits(radToDeg(x)),
    })),
    angleSamples: samples,
    angleSweeps: {
      normalize360: { seed: 0x6101, range: 1000, sha256: digest(0x6101, 1000, normalize360) },
      degToRad: { seed: 0x6102, range: 720, sha256: digest(0x6102, 720, degToRad) },
      radToDeg: { seed: 0x6103, range: 7, sha256: digest(0x6103, 7, radToDeg) },
    },
    locations: [
      place(18.5, 73.8), place(90, 180), place(-90, -180, -500), place(90.00000000000001, 0), place(-91, 0),
      place(NaN, 0), place(Infinity, 0), place(0, 180.5), place(0, -1e21), place(0, NaN), place(0, -Infinity),
      place(0, 0, 0), place(0, 0, 1e7), place(0, 0, -500.5), place(0, 0, NaN), place(0, 0, Infinity), place(91, 181, -501),
    ],
    dates: [...instants, 8.64e15 + 1].map((ms) => ({
      ms,
      supported: refusal(() => validateDate(new Date(ms))),
      any: refusal(() => validateDate(new Date(ms), 'any')),
    })),
    yearWindows: ([
      [1900, FIRST - SLACK, FIRST + 365 * DAY], [1900, FIRST - SLACK - 1, FIRST + 365 * DAY],
      [2100, LAST - 365 * DAY, LAST + SLACK], [2100, LAST - 365 * DAY, LAST + SLACK + 1],
      [1899, FIRST - 365 * DAY, FIRST - 1], [1899, FIRST, FIRST], [2101, LAST, LAST + 1], [2025, 0, DAY],
    ] as const).map(([year, start, end]) => ({
      year, start, end, refused: refusal(() => validateLocalYearWindow(year, start, end)),
    })),
    indices: [-1, 0, 6, 7, 26, 27, 29, 30].map((value) => ({
      value,
      nakshatra: refusal(() => assertNakshatraIndex(value)),
      vara: refusal(() => assertVaraIndex(value)),
      tithi: refusal(() => assertTithiIndex(value, 'the tithi')),
    })),
    anchoredSlots: anchoredSlots(),
    lateTransitions: [-1, 5, 11, 17, 23, 25].map((hoursAfter) => ({ hoursAfter, value: lateTransition(hoursAfter) })),
    // The low bracket is evaluated at 1000, and the second secant step rounds to 1000, below it.
    fractionalBracket: solveAngleCrossing(1000.5, 64_000.5, 10,
      (d) => 10 + (d.getTime() - crossing) * 1e-6, (ms) => ms < crossing),
  };
}
