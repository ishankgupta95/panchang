/** The NASA/Espenak catalogs, and what the tests that compare with them share. */
import { expect } from 'vitest';
import { ttDaysSinceJ2000 } from '../../src/astronomy/deltaT';
import { shadowAxisGamma, scanMinimum } from './eclipse-reference';
import { readTestData, readTestDataText } from '../testdata';

export interface LunarRow {
  date: string; jdGreatestTt: number; kind: string; type: string;
  penumbralMagnitude: number; umbralMagnitude: number;
  penumbralDurationMin: number; partialDurationMin: number; totalDurationMin: number;
}
export interface SolarRow {
  date: string; jdGreatestTt: number; kind: string; type: string;
  gamma: number; magnitude: number;
  greatestLatitude: number; greatestLongitude: number; greatestSunAltitude: number;
}
export interface LocalRow {
  date: string; globalType: string; localType: string;
  begins: string; beginsFlag: string;
  maximum: string; maximumFlag: string;
  ends: string; endsFlag: string;
  sunAltitudeDeg: number; sunAzimuthDeg: number;
  magnitude: number; obscuration: number;
}
export interface LocalSite {
  name: string; latitude: number; longitude: number; utcOffsetHours: number;
  eclipses: LocalRow[];
}

export const canon = readTestData('reference', 'nasa-eclipses.json') as {
  lunar: LunarRow[]; solar: SolarRow[];
};
export const localCanon = JSON.parse(
  readTestDataText('reference', 'nasa-eclipse-local.json'),
) as { sites: LocalSite[] };

export const DAY_MS = 86_400_000;
export const JD_J2000 = 2451545.0;

export function ttJulianDateToUtc(jdTt: number): Date {
  const ttDays = jdTt - JD_J2000;
  let ms = Date.UTC(2000, 0, 1, 12) + ttDays * DAY_MS;
  for (let i = 0; i < 3; i++) {
    ms += (ttDays - ttDaysSinceJ2000(new Date(ms))) * DAY_MS;
  }
  return new Date(ms);
}

export const utcToTtJulianDate = (date: Date): number => ttDaysSinceJ2000(date) + JD_J2000;

export class Worst {
  value = 0;
  where = '';
  sum = 0;
  count = 0;
  add(delta: number, where: string): void {
    this.sum += delta;
    this.count++;
    if (Math.abs(delta) > Math.abs(this.value)) { this.value = delta; this.where = where; }
  }
  get bias(): number { return this.count === 0 ? 0 : this.sum / this.count; }
  get label(): string {
    return `max ${this.value.toFixed(4)} at ${this.where} (n=${this.count}, bias ${this.bias.toFixed(4)})`;
  }
}

/**
 * Gamma and the instant of greatest eclipse. This is by far the slowest comparison, so each century has a
 * file of its own and they run side by side.
 */
export function expectSolarGammaOf(from: string, to: string, count: number): void {
  const rows = canon.solar.filter((row) => row.date >= from && row.date < to);
  const gamma = new Worst();
  const peak = new Worst();

  for (const row of rows) {
    const approximate = ttJulianDateToUtc(row.jdGreatestTt).getTime();
    const peakMs = scanMinimum(
      (ms) => Math.abs(shadowAxisGamma(ms)),
      approximate - 1800_000, approximate + 1800_000, 60_000,
    );
    gamma.add(Math.abs(shadowAxisGamma(peakMs)) - Math.abs(row.gamma), row.date);
    peak.add((utcToTtJulianDate(new Date(peakMs)) - row.jdGreatestTt) * 86400, row.date);
  }

  expect(rows.length).toBe(count);
  expect(Math.abs(gamma.value), `gamma (Earth radii): ${gamma.label}`).toBeLessThan(0.0002);
  expect(Math.abs(peak.value), `greatest eclipse (s TT): ${peak.label}`).toBeLessThan(3.0);
}
