/**
 * An Adhika (intercalary) month is one where the two Amavasyas bounding the
 * reference instant fall in the same solar month, which is what a constant
 * `getSiderealSun` stub forces.
 */

import { describe, it, expect } from 'vitest';
import { computeChandraMasa, isNextMasaAdhika, lostMasaIndex } from '../../src/core/chandramasa';
import { boundingNewMoons } from '../../src/astronomy/newMoon';
import { getSiderealSunLongitude } from '../../src/astronomy/sun';

const MASA_NAMES = [
  'Chaitra', 'Vaishakha', 'Jyeshtha', 'Ashadha',
  'Shravana', 'Bhadrapada', 'Ashwin', 'Kartika',
  'Margashirsha', 'Pausha', 'Magha', 'Phalguna',
];

const nameResolver = (idx: number, isAdhika: boolean) =>
  (isAdhika ? 'Adhika ' : '') + MASA_NAMES[idx]!;

const REF = new Date('2026-01-15T12:00:00Z');

const sunStub = (lon: number) => () => lon;

const sunStubNormal = (lon: number) => {
  let call = 0;
  return () => lon + (call++ === 0 ? 0 : 30);
};

describe('computeChandraMasa', () => {
  it('defaults to purnimanta system', () => {
    const result = computeChandraMasa(270, 100, nameResolver, undefined, REF, sunStub(270));
    expect(result.system).toBe('purnimanta');
  });

  it('returns a valid masa index (0-11)', () => {
    const result = computeChandraMasa(270, 100, nameResolver, undefined, REF, sunStub(270));
    expect(result.index).toBeGreaterThanOrEqual(0);
    expect(result.index).toBeLessThanOrEqual(11);
  });

  it('name includes the correct month name', () => {
    const result = computeChandraMasa(270, 100, nameResolver, undefined, REF, sunStub(270));
    expect(MASA_NAMES).toContain(result.name.replace('Adhika ', ''));
  });

  it('isAdhika is a boolean', () => {
    const result = computeChandraMasa(270, 100, nameResolver, undefined, REF, sunStub(270));
    expect(typeof result.isAdhika).toBe('boolean');
  });

  it('provides both amanta and purnimanta fields', () => {
    const result = computeChandraMasa(270, 100, nameResolver, undefined, REF, sunStub(270));
    expect(result.amantaIndex).toBeGreaterThanOrEqual(0);
    expect(result.amantaIndex).toBeLessThanOrEqual(11);
    expect(result.purnimantaIndex).toBeGreaterThanOrEqual(0);
    expect(result.purnimantaIndex).toBeLessThanOrEqual(11);
    expect(MASA_NAMES).toContain(result.amantaName.replace('Adhika ', ''));
    expect(MASA_NAMES).toContain(result.purnimantaName.replace('Adhika ', ''));
  });

  describe('purnimanta vs amanta system', () => {
    it('in Shukla Paksha, both systems agree', () => {
      const sunLon = 15;
      const moonLon = sunLon + 60;
      const purnimanta = computeChandraMasa(sunLon, moonLon, nameResolver, 'purnimanta', REF, sunStubNormal(sunLon));
      const amanta = computeChandraMasa(sunLon, moonLon, nameResolver, 'amanta', REF, sunStubNormal(sunLon));
      expect(purnimanta.index).toBe(amanta.index);
      expect(purnimanta.name).toBe(amanta.name);
    });

    it('in a normal Krishna Paksha, purnimanta is one month ahead of amanta', () => {
      const sunLon = 15;
      const moonLon = (sunLon + 200) % 360;
      const purnimanta = computeChandraMasa(sunLon, moonLon, nameResolver, 'purnimanta', REF, sunStubNormal(sunLon));
      const amanta = computeChandraMasa(sunLon, moonLon, nameResolver, 'amanta', REF, sunStubNormal(sunLon));
      expect(purnimanta.index).toBe((amanta.index + 1) % 12);
      expect(purnimanta.amantaIndex).toBe(amanta.index);
      expect(amanta.purnimantaIndex).toBe(purnimanta.index);
    });

    it('in an Adhika Krishna Paksha, purnimanta does NOT advance and carries the Adhika prefix', () => {
      const sunLon = 15;
      const moonLon = (sunLon + 200) % 360;
      const purnimanta = computeChandraMasa(sunLon, moonLon, nameResolver, 'purnimanta', REF, sunStub(sunLon));
      const amanta = computeChandraMasa(sunLon, moonLon, nameResolver, 'amanta', REF, sunStub(sunLon));
      expect(purnimanta.isAdhika).toBe(true);
      expect(purnimanta.purnimantaIndex).toBe(purnimanta.amantaIndex);
      expect(purnimanta.purnimantaName).toBe(purnimanta.amantaName);
      expect(purnimanta.purnimantaName.startsWith('Adhika ')).toBe(true);
      expect(amanta.isAdhika).toBe(true);
      expect(amanta.name).toBe(purnimanta.name);
    });

    it('amanta system sets index/name to amanta values', () => {
      const result = computeChandraMasa(270, 100, nameResolver, 'amanta', REF, sunStub(270));
      expect(result.system).toBe('amanta');
      expect(result.index).toBe(result.amantaIndex);
      expect(result.name).toBe(result.amantaName);
    });

    it('purnimanta system sets index/name to purnimanta values', () => {
      const result = computeChandraMasa(270, 100, nameResolver, 'purnimanta', REF, sunStub(270));
      expect(result.system).toBe('purnimanta');
      expect(result.index).toBe(result.purnimantaIndex);
      expect(result.name).toBe(result.purnimantaName);
    });
  });

  describe('month varies with the new-moon Sun position', () => {
    const sunPositions = [15, 45, 75, 105, 135, 165, 195, 225, 255, 285, 315, 345];
    const moonLon = 100;

    it('different new-moon sun positions produce different masa indices', () => {
      const indices = new Set<number>();
      for (const sunLon of sunPositions) {
        const result = computeChandraMasa(sunLon, moonLon, nameResolver, undefined, REF, sunStub(sunLon));
        indices.add(result.amantaIndex);
      }
      expect(indices.size).toBeGreaterThan(1);
    });
  });

  describe('all 12 months can be produced', () => {
    it('sweeping the new-moon Sun through 12 rashis yields distinct months', () => {
      const indices = new Set<number>();
      for (let sunRashi = 0; sunRashi < 12; sunRashi++) {
        const sunLon = sunRashi * 30 + 15;
        const moonLon = sunLon + 60;
        const result = computeChandraMasa(sunLon, moonLon, nameResolver, undefined, REF, sunStub(sunLon));
        indices.add(result.index);
      }
      expect(indices.size).toBe(12);
    });
  });
});

/**
 * External: the Kanchi Kamakoti Peetham article "Hindu Calendars" names the kshaya months of this era:
 * Nov 16 to Dec 15 1963 (Kartika, losing Margashirsha) and Jan 15 to Feb 12 1983 (Pausha, losing Magha),
 * 19 years apart, with 141 years to the next.
 */
describe('lostMasaIndex', () => {
  const sun = (d: Date): number => getSiderealSunLongitude(d, 'lahiri');
  it('finds the two kshaya months of 1900 to 2100, and no other', () => {
    const lost: Array<[string, number]> = [];
    let ref = new Date(Date.UTC(1900, 1, 15));
    while (ref.getTime() < Date.UTC(2100, 11, 1)) {
      const { next } = boundingNewMoons(ref);
      const masa = lostMasaIndex(ref, sun);
      if (masa !== null) lost.push([next.toISOString().slice(0, 7), masa]);
      ref = new Date(next.getTime() + 5 * 86_400_000);
    }
    expect(lost).toEqual([['1963-12', 8], ['1983-02', 10]]);
  });
  it('is null in an adhika month and in the ordinary month after it', () => {
    expect(lostMasaIndex(new Date(Date.UTC(1983, 1, 25)), sun)).toBeNull();
    expect(lostMasaIndex(new Date(Date.UTC(1983, 2, 25)), sun)).toBeNull();
  });
});

describe('isNextMasaAdhika', () => {
  const sun = (d: Date): number => getSiderealSunLongitude(d, 'lahiri');
  it('is true only in the month before the Adhika Ashwin of 2020', () => {
    const during = (month: number, day: number): boolean =>
      isNextMasaAdhika(new Date(Date.UTC(2020, month, day)), sun);
    expect(during(7, 10)).toBe(false);
    expect(during(8, 10)).toBe(true);
    expect(during(9, 10)).toBe(false);
    expect(during(9, 25)).toBe(false);
  });
});
