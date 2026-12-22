/**
 * @tier 1  astronomy-engine 2.1.19, an independent implementation, and Meeus example 22.a
 *
 * The ascendant and midheaven use true obliquity, as apparent sidereal time requires. Mean obliquity
 * misses by up to 13″ at New York and 22″ at London.
 */
import { describe, it, expect } from 'vitest';
import * as A from 'astronomy-engine';
import { computeBhava } from '../../src/jyotish/bhava';
import { computeLagna, computeSripatiLagna } from '../../src/jyotish/lagna';
import { computeAyanamsa } from '../../src/astronomy/ayanamsa';
import { trueObliquityRadians } from '../../src/astronomy/topocentric';
import { readTestData } from '../testdata';

interface ReferenceCase {
  city: string; utc: string; latitude: number; longitude: number;
  ascendant: number; midheaven: number; toleranceArcsec: number;
}
const { cases } = readTestData<{ cases: ReferenceCase[] }>('charts', 'ascendant-reference.json');

const DEG = 180 / Math.PI;
const cross = (a: number[], b: number[]): number[] =>
  [a[1]! * b[2]! - a[2]! * b[1]!, a[2]! * b[0]! - a[0]! * b[2]!, a[0]! * b[1]! - a[1]! * b[0]!];
const dot = (a: number[], b: number[]): number => a[0]! * b[0]! + a[1]! * b[1]! + a[2]! * b[2]!;
const wrap = (d: number): number => ((d % 360) + 540) % 360 - 180;

/** The ecliptic of date cut by the eastern horizon and by the upper meridian, from the engine's rotations alone. */
function engineAngles(c: ReferenceCase): { ascendant: number; midheaven: number } {
  const time = A.MakeTime(new Date(c.utc));
  const rotation = A.CombineRotation(
    A.Rotation_HOR_EQD(time, new A.Observer(c.latitude, c.longitude, 0)), A.Rotation_EQD_ECT(time));
  const axis = (x: number, y: number, z: number): number[] => {
    const v = A.RotateVector(rotation, new A.Vector(x, y, z, time));
    return [v.x, v.y, v.z];
  };
  const west = axis(0, 1, 0);
  const zenith = axis(0, 0, 1);
  let rising = cross([0, 0, 1], zenith);
  if (dot(rising, west) > 0) rising = rising.map((x) => -x);
  let culminating = cross([0, 0, 1], west);
  // The midheaven is the crossing that precedes the ascendant along the ecliptic.
  if (dot(cross(culminating, rising), [0, 0, 1]) < 0) culminating = culminating.map((x) => -x);
  const longitude = (v: number[]): number => (Math.atan2(v[1]!, v[0]!) * DEG + 360) % 360;
  return { ascendant: longitude(rising), midheaven: longitude(culminating) };
}

describe('ascendant and midheaven against astronomy-engine', () => {
  it('the fixture still holds what the engine gives', () => {
    for (const c of cases) {
      const engine = engineAngles(c);
      expect(Math.abs(wrap(engine.ascendant - c.ascendant)), c.city).toBeLessThan(1e-6);
      expect(Math.abs(wrap(engine.midheaven - c.midheaven)), c.city).toBeLessThan(1e-6);
    }
  });

  for (const c of cases) {
    it(`${c.city} ${c.utc}: within ${c.toleranceArcsec}"`, () => {
      const date = new Date(c.utc);
      const location = { latitude: c.latitude, longitude: c.longitude };
      const ayanamsa = computeAyanamsa(date, 'lahiri');
      const off = (sidereal: number, tropical: number): number =>
        Math.abs(wrap(sidereal + ayanamsa - tropical)) * 3600;
      expect(off(computeLagna(date, location).siderealLongitude, c.ascendant)).toBeLessThan(c.toleranceArcsec);
      expect(off(computeBhava(date, location).mcLongitude, c.midheaven)).toBeLessThan(0.5);
      const { cusps } = computeSripatiLagna(date, location, 'lahiri', 'en', { includeCusps: true });
      expect(off(cusps[9]!, c.midheaven)).toBeLessThan(0.5);
    });
  }

  // Meeus, Astronomical Algorithms 2nd ed., example 22.a: true obliquity 23 deg 26' 36.850" at 1987-04-10 0h TD.
  // The mean obliquity there is 9.4" smaller.
  it('true obliquity matches the published worked example', () => {
    const published = 23 + 26 / 60 + 36.85 / 3600;
    const at = new Date(Date.UTC(1987, 3, 10) - 55_000);
    expect(Math.abs(trueObliquityRadians(at) * DEG - published) * 3600).toBeLessThan(0.1);
  });
});
