/**
 * The shipped rise/set solver against its frozen reference. The Moon's epochs are slow, so each has a test file
 * of its own and they run side by side.
 */
import { expect } from 'vitest';
import { dayEvents, clearRiseSetTracks } from '../../src/astronomy/riseSet';
import { dayEventsReference } from './riseset-reference';

export const DAY_MS = 86_400_000;

export const LOCATIONS = [
  { name: 'Quito', latitude: -0.18, longitude: -78.47 },
  { name: 'Pune', latitude: 18.52, longitude: 73.86 },
  { name: 'London', latitude: 51.51, longitude: -0.13 },
  { name: 'Reykjavik', latitude: 64.15, longitude: -21.94 },
  { name: 'Alert', latitude: 82.5, longitude: -62.35 },
  { name: 'McMurdo', latitude: -77.85, longitude: 166.67 },
] as const;

export const EPOCHS = [Date.UTC(1950, 2, 3), Date.UTC(2025, 6, 9), Date.UTC(2088, 10, 21)];
const DAYS_PER_EPOCH = 12;

export function expectSameEvents(body: 'sun' | 'moon', epochs: readonly number[]): void {
  clearRiseSetTracks();
  let cases = 0;
  let countMismatches = 0;
  let worstMs = 0;
  let worstAt = '';
  let worstTemperateMs = 0;

  for (const location of LOCATIONS) {
    for (const epoch of epochs) {
      for (let d = 0; d < DAYS_PER_EPOCH; d++) {
        const dayIndex = Math.floor((epoch + d * DAY_MS) / DAY_MS);
        for (const direction of [1, -1] as const) {
          const mine = dayEvents(body, direction, location, dayIndex);
          const truth = dayEventsReference(body, direction, location, dayIndex);
          cases++;
          if (mine.length !== truth.length) {
            countMismatches++;
            continue;
          }
          for (let i = 0; i < mine.length; i++) {
            const delta = Math.abs((mine[i] as number) - (truth[i] as number));
            if (delta > worstMs) {
              worstMs = delta;
              worstAt = `${location.name} ${new Date(truth[i] as number).toISOString()} dir=${direction}`;
            }
            if (Math.abs(location.latitude) < 65 && delta > worstTemperateMs) {
              worstTemperateMs = delta;
            }
          }
        }
      }
    }
  }

  expect(cases).toBeGreaterThanOrEqual(LOCATIONS.length * epochs.length * DAYS_PER_EPOCH * 2);
  expect(
    countMismatches,
    'the interpolated scan found a different number of events than the exhaustive one',
  ).toBe(0);
  expect(
    worstTemperateMs,
    `worst |Δt| below 65° was ${worstTemperateMs.toFixed(3)} ms`,
  ).toBeLessThan(10);
  expect(worstMs, `worst |Δt| ${worstMs.toFixed(3)} ms at ${worstAt}`).toBeLessThan(60);
}
