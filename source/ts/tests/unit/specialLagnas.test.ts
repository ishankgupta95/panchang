import { describe, it, expect } from 'vitest';
import {
  computeLagna, computeHoraLagna, computeGhatiLagna,
  computeBhavaLagna, computeSripatiLagna,
  _findSunriseBeforeForTest,
} from '../../src/jyotish/lagna';
import { computeBhava } from '../../src/jyotish/bhava';
import { computeSunrise } from '../../src/astronomy/sunrise';
import { getSiderealSunLongitude } from '../../src/astronomy/sun';
import type { SripatiLagnaInfo } from '../../src/types/jyotish';

const DELHI = { latitude: 28.6139, longitude: 77.2090 };

describe('Special lagnas at sunrise: all collapse to the Sun at sunrise', () => {
  it('Hora / Ghati / Bhava at exact sunrise == Sun longitude at sunrise (within sub-arcsec)', () => {
    const seed = new Date('2025-01-14T00:00:00Z');
    const sunrise = computeSunrise(seed, DELHI);

    const sunAtSunrise = getSiderealSunLongitude(sunrise, 'lahiri');
    const hl = computeHoraLagna(sunrise, DELHI).siderealLongitude;
    const gl = computeGhatiLagna(sunrise, DELHI).siderealLongitude;
    const bl = computeBhavaLagna(sunrise, DELHI).siderealLongitude;

    expect(Math.abs(hl - sunAtSunrise)).toBeLessThan(0.005);
    expect(Math.abs(gl - sunAtSunrise)).toBeLessThan(0.005);
    expect(Math.abs(bl - sunAtSunrise)).toBeLessThan(0.005);
  });
});

describe('Special lagnas: 1-hour advance rates', () => {
  it('Hora Lagna advances 30° in 1 hour (1 sign per hour, BPHS Ch. 4)', () => {
    const sunrise = computeSunrise(new Date('2025-01-14T00:00:00Z'), DELHI);
    const oneHourLater = new Date(sunrise.getTime() + 3600_000);

    const sunAtSunrise = getSiderealSunLongitude(sunrise, 'lahiri');
    const hl1h = computeHoraLagna(oneHourLater, DELHI).siderealLongitude;
    let delta = hl1h - sunAtSunrise;
    delta = ((delta + 540) % 360) - 180;
    expect(Math.abs(delta - 30)).toBeLessThan(0.01);
  });

  it('Ghati Lagna advances 75° in 1 hour', () => {
    const sunrise = computeSunrise(new Date('2025-01-14T00:00:00Z'), DELHI);
    const oneHourLater = new Date(sunrise.getTime() + 3600_000);

    const sunAtSunrise = getSiderealSunLongitude(sunrise, 'lahiri');
    const gl1h = computeGhatiLagna(oneHourLater, DELHI).siderealLongitude;
    let delta = gl1h - sunAtSunrise;
    delta = ((delta + 540) % 360) - 180;
    expect(Math.abs(delta - 75)).toBeLessThan(0.01);
  });

  it('Bhava Lagna advances 15° in 1 hour', () => {
    const sunrise = computeSunrise(new Date('2025-01-14T00:00:00Z'), DELHI);
    const oneHourLater = new Date(sunrise.getTime() + 3600_000);

    const sunAtSunrise = getSiderealSunLongitude(sunrise, 'lahiri');
    const bl1h = computeBhavaLagna(oneHourLater, DELHI).siderealLongitude;
    let delta = bl1h - sunAtSunrise;
    delta = ((delta + 540) % 360) - 180;
    expect(Math.abs(delta - 15)).toBeLessThan(0.01);
  });

  it('Ghati Lagna advances 30° in 1 ghatika (24 minutes)', () => {
    const sunrise = computeSunrise(new Date('2025-01-14T00:00:00Z'), DELHI);
    const oneGhatika = new Date(sunrise.getTime() + 24 * 60 * 1000);

    const sunAtSunrise = getSiderealSunLongitude(sunrise, 'lahiri');
    const gl = computeGhatiLagna(oneGhatika, DELHI).siderealLongitude;
    let delta = gl - sunAtSunrise;
    delta = ((delta + 540) % 360) - 180;
    expect(Math.abs(delta - 30)).toBeLessThan(0.01);
  });
});

describe('Special lagnas: periodicity', () => {
  it('Ghati Lagna returns to its starting value every 4.8 hours', () => {
    const sunrise = computeSunrise(new Date('2025-01-14T00:00:00Z'), DELHI);
    const start = sunrise;
    const after = new Date(sunrise.getTime() + 4.8 * 3600_000);

    const glStart = computeGhatiLagna(start, DELHI).siderealLongitude;
    const glAfter = computeGhatiLagna(after, DELHI).siderealLongitude;
    let delta = glAfter - glStart;
    delta = ((delta + 540) % 360) - 180;
    expect(Math.abs(delta)).toBeLessThan(0.5);
  });

  it('Hora Lagna returns to its starting value every 12 hours', () => {
    const sunrise = computeSunrise(new Date('2025-01-14T00:00:00Z'), DELHI);
    const after = new Date(sunrise.getTime() + 12 * 3600_000);

    const hlStart = computeHoraLagna(sunrise, DELHI).siderealLongitude;
    const hlAfter = computeHoraLagna(after, DELHI).siderealLongitude;
    let delta = hlAfter - hlStart;
    delta = ((delta + 540) % 360) - 180;
    expect(Math.abs(delta)).toBeLessThan(1.0);
  });

  it('Bhava Lagna returns to its starting value every 24 hours', () => {
    const sunrise = computeSunrise(new Date('2025-01-14T00:00:00Z'), DELHI);
    const after = new Date(sunrise.getTime() + 24 * 3600_000);

    const blStart = computeBhavaLagna(sunrise, DELHI).siderealLongitude;
    const blAfter = computeBhavaLagna(after, DELHI).siderealLongitude;
    let delta = blAfter - blStart;
    delta = ((delta + 540) % 360) - 180;
    expect(Math.abs(delta)).toBeLessThan(1.5);
  });
});

describe('Hora Lagna and Bhava Lagna: distinct rates', () => {
  it('Hora (30°/hr) and Bhava (15°/hr) diverge after t > 0', () => {
    const sunrise = computeSunrise(new Date('2025-01-14T00:00:00Z'), DELHI);
    for (const hours of [1, 2.5, 6]) {
      const t = new Date(sunrise.getTime() + hours * 3600_000);
      const hl = computeHoraLagna(t, DELHI).siderealLongitude;
      const bl = computeBhavaLagna(t, DELHI).siderealLongitude;
      let delta = hl - bl;
      delta = ((delta + 540) % 360) - 180;
      const expected = 15 * hours;
      const expectedMod = ((expected + 540) % 360) - 180;
      expect(Math.abs(delta - expectedMod)).toBeLessThan(0.05);
    }
  });
});

describe('Sripati Lagna: equals natal lagna', () => {
  it('matches computeLagna at the same instant', () => {
    const date = new Date('1995-08-15T05:30:00Z');
    const natal = computeLagna(date, DELHI);
    const sripati = computeSripatiLagna(date, DELHI);
    expect(sripati.siderealLongitude).toBeCloseTo(natal.siderealLongitude, 6);
    expect(sripati.rashi.index).toBe(natal.rashi.index);
    expect(sripati.nakshatra.index).toBe(natal.nakshatra.index);
  });
});

describe('Special lagnas: output structural shape', () => {
  const date = new Date('2025-01-14T08:00:00Z');

  it('every special lagna returns a well-formed LagnaInfo', () => {
    for (const fn of [computeHoraLagna, computeGhatiLagna, computeBhavaLagna, computeSripatiLagna]) {
      const r = fn(date, DELHI);
      expect(r.siderealLongitude).toBeGreaterThanOrEqual(0);
      expect(r.siderealLongitude).toBeLessThan(360);
      expect(r.rashi.index).toBeGreaterThanOrEqual(0);
      expect(r.rashi.index).toBeLessThan(12);
      expect(r.degreeInRashi).toBeGreaterThanOrEqual(0);
      expect(r.degreeInRashi).toBeLessThan(30);
      expect(r.nakshatra.index).toBeGreaterThanOrEqual(0);
      expect(r.nakshatra.index).toBeLessThan(27);
      expect(r.pada).toBeGreaterThanOrEqual(1);
      expect(r.pada).toBeLessThanOrEqual(4);
      expect(typeof r.rashi.name).toBe('string');
      expect(typeof r.nakshatra.name).toBe('string');
    }
  });

  it("respects 'hi' locale for rashi/nakshatra names", () => {
    const r = computeHoraLagna(date, DELHI, 'lahiri', 'hi');
    expect(r.rashi.name.length).toBeGreaterThan(0);
    const firstChar = r.rashi.name.charCodeAt(0);
    expect(firstChar).toBeGreaterThan(127);
  });
});

describe('_findSunriseBeforeForTest', () => {
  it('returns sunrise on the same calendar day for noon birth', () => {
    const noon = new Date('2025-01-14T08:00:00Z');
    const sunrise = _findSunriseBeforeForTest(noon, DELHI);
    expect(sunrise.getTime()).toBeLessThan(noon.getTime());
    expect(noon.getTime() - sunrise.getTime()).toBeLessThan(24 * 3600_000);
  });

  it('returns prior-day sunrise for pre-sunrise birth', () => {
    const earlyMorning = new Date('2025-01-14T01:00:00Z');
    const sunrise = _findSunriseBeforeForTest(earlyMorning, DELHI);
    expect(sunrise.getTime()).toBeLessThan(earlyMorning.getTime());
  });

  it('idempotent: sunrise(t) where t is itself a sunrise', () => {
    const seed = new Date('2025-01-14T00:00:00Z');
    const sunrise = computeSunrise(seed, DELHI);
    const result = _findSunriseBeforeForTest(sunrise, DELHI);
    expect(Math.abs(result.getTime() - sunrise.getTime())).toBeLessThan(60_000);
  });
});

describe('Special lagnas: 2-hour cross-check', () => {
  it('Hora at +2h = sunrise asc + 60° (2 rashis)', () => {
    const sunrise = computeSunrise(new Date('2025-01-14T00:00:00Z'), DELHI);
    const t = new Date(sunrise.getTime() + 2 * 3600_000);

    const sunAtSunrise = getSiderealSunLongitude(sunrise, 'lahiri');
    const hl = computeHoraLagna(t, DELHI).siderealLongitude;
    const expected = (sunAtSunrise + 60) % 360;
    let delta = hl - expected;
    delta = ((delta + 540) % 360) - 180;
    expect(Math.abs(delta)).toBeLessThan(0.05);
  });

  it('Ghati at +2h = sunrise asc + 150° (5 rashis)', () => {
    const sunrise = computeSunrise(new Date('2025-01-14T00:00:00Z'), DELHI);
    const t = new Date(sunrise.getTime() + 2 * 3600_000);

    const sunAtSunrise = getSiderealSunLongitude(sunrise, 'lahiri');
    const gl = computeGhatiLagna(t, DELHI).siderealLongitude;
    const expected = (sunAtSunrise + 150) % 360;
    let delta = gl - expected;
    delta = ((delta + 540) % 360) - 180;
    expect(Math.abs(delta)).toBeLessThan(0.05);
  });
});

function mod360(x: number): number { return ((x % 360) + 360) % 360; }
function angularDelta(a: number, b: number): number {
  return mod360(a - b + 540) - 180;
}

describe('Sripati Lagna: includeCusps option', () => {
  it('default call (no options) still returns a plain LagnaInfo, no cusps field', () => {
    const date = new Date('1995-08-15T05:30:00Z');
    const result = computeSripatiLagna(date, DELHI);
    expect(result.siderealLongitude).toBeCloseTo(
      computeLagna(date, DELHI).siderealLongitude, 6,
    );
    expect((result as Partial<SripatiLagnaInfo>).cusps).toBeUndefined();
  });

  it('explicit { includeCusps: false } is identical to the default', () => {
    const date = new Date('1995-08-15T05:30:00Z');
    const a = computeSripatiLagna(date, DELHI);
    const b = computeSripatiLagna(date, DELHI, 'lahiri', 'en',
                                  { includeCusps: false });
    expect(a).toEqual(b);
    expect((b as Partial<SripatiLagnaInfo>).cusps).toBeUndefined();
  });

  it('{ includeCusps: true } returns 12 finite cusps in [0, 360)', () => {
    const date = new Date('1995-08-15T05:30:00Z');
    const r = computeSripatiLagna(date, DELHI, 'lahiri', 'en',
                                  { includeCusps: true });
    expect(r.cusps).toHaveLength(12);
    for (const c of r.cusps) {
      expect(Number.isFinite(c)).toBe(true);
      expect(c).toBeGreaterThanOrEqual(0);
      expect(c).toBeLessThan(360);
    }
    expect(r.cusps[0]!).toBeCloseTo(r.siderealLongitude, 8);
  });
});

describe('Sripati cusps: antipodal + quadrant-sum invariants', () => {
  const CHARTS: Array<[string, Date, { latitude: number; longitude: number }]> = [
    ['Modi-natal',         new Date('1950-09-17T05:30:00Z'), { latitude:  23.78,  longitude:  72.63   }],
    ['Sachin-natal',       new Date('1973-04-24T08:55:00Z'), { latitude:  18.966, longitude:  72.833  }],
    ['Zuckerberg-natal',   new Date('1984-05-14T05:00:00Z'), { latitude:  40.70,  longitude: -74.00   }],
    ['Gates-natal',        new Date('1955-10-29T04:58:00Z'), { latitude:  47.60,  longitude: -122.333 }],
    ['SriSriRaviShankar',  new Date('1956-05-12T18:30:00Z'), { latitude:   8.767, longitude:  77.383  }],
  ];

  for (const [name, date, loc] of CHARTS) {
    it(`${name}: opposite cusps differ by exactly 180°`, () => {
      const { cusps } = computeSripatiLagna(date, loc, 'lahiri', 'en',
                                            { includeCusps: true });
      for (let i = 0; i < 6; i++) {
        const delta = angularDelta(cusps[i + 6]!, cusps[i]!);
        expect(Math.abs(Math.abs(delta) - 180)).toBeLessThan(1e-9);
      }
    });

    it(`${name}: quadrant arcs sum to 360°`, () => {
      const { cusps } = computeSripatiLagna(date, loc, 'lahiri', 'en',
                                            { includeCusps: true });
      const arcQ1 = mod360(cusps[3]!  - cusps[0]!);
      const arcQ2 = mod360(cusps[6]!  - cusps[3]!);
      const arcQ3 = mod360(cusps[9]!  - cusps[6]!);
      const arcQ4 = mod360(cusps[0]!  + 360 - cusps[9]!);
      expect(arcQ1 + arcQ2 + arcQ3 + arcQ4).toBeCloseTo(360, 9);
      expect(angularDelta(arcQ1, arcQ3)).toBeCloseTo(0, 9);
      expect(angularDelta(arcQ2, arcQ4)).toBeCloseTo(0, 9);
    });

    it(`${name}: each non-angular cusp lies at the predicted trisection point`, () => {
      const { cusps } = computeSripatiLagna(date, loc, 'lahiri', 'en',
                                            { includeCusps: true });
      const arcQ1 = mod360(cusps[3]!  - cusps[0]!);
      const arcQ2 = mod360(cusps[6]!  - cusps[3]!);
      const arcQ3 = mod360(cusps[9]!  - cusps[6]!);
      const arcQ4 = mod360(cusps[0]!  + 360 - cusps[9]!);
      expect(angularDelta(cusps[1]!,  mod360(cusps[0]! + arcQ1 / 3))).toBeCloseTo(0, 9);
      expect(angularDelta(cusps[2]!,  mod360(cusps[0]! + 2 * arcQ1 / 3))).toBeCloseTo(0, 9);
      expect(angularDelta(cusps[4]!,  mod360(cusps[3]! + arcQ2 / 3))).toBeCloseTo(0, 9);
      expect(angularDelta(cusps[5]!,  mod360(cusps[3]! + 2 * arcQ2 / 3))).toBeCloseTo(0, 9);
      expect(angularDelta(cusps[7]!,  mod360(cusps[6]! + arcQ3 / 3))).toBeCloseTo(0, 9);
      expect(angularDelta(cusps[8]!,  mod360(cusps[6]! + 2 * arcQ3 / 3))).toBeCloseTo(0, 9);
      expect(angularDelta(cusps[10]!, mod360(cusps[9]! + arcQ4 / 3))).toBeCloseTo(0, 9);
      expect(angularDelta(cusps[11]!, mod360(cusps[9]! + 2 * arcQ4 / 3))).toBeCloseTo(0, 9);
    });
  }
});

describe('Sripati cusps: angular cusps match computeBhava ASC / MC', () => {
  it('cusps[0]! equals BhavaChart.ascendantLongitude and cusps[9]! equals BhavaChart.mcLongitude', () => {
    const date = new Date('1984-05-14T05:00:00Z'); // Zuckerberg natal, mid latitude.
    const loc = { latitude: 40.70, longitude: -74.00 };
    const bhava = computeBhava(date, loc, { houseSystem: 'whole-sign' });
    const { cusps } = computeSripatiLagna(date, loc, 'lahiri', 'en',
                                          { includeCusps: true });
    expect(angularDelta(cusps[0]!, bhava.ascendantLongitude)).toBeCloseTo(0, 8);
    expect(angularDelta(cusps[9]!, bhava.mcLongitude)).toBeCloseTo(0, 8);
    expect(angularDelta(cusps[3]!, mod360(bhava.mcLongitude + 180))).toBeCloseTo(0, 8);
    expect(angularDelta(cusps[6]!, mod360(bhava.ascendantLongitude + 180))).toBeCloseTo(0, 8);
  });
});

describe('Sripati cusps: fixture pin sweep (independent predictions)', () => {
  const TOL = 1e-4;

  // Ascendant and midheaven from astronomy-engine's rotation matrices, less the Lahiri ayanamsa, trisected.
  type Pin = { name: string; utc: string; lat: number; lon: number; cusps: number[] };
  const PINS: Pin[] = [
    {
      name: 'Narendra Modi',
      utc: '1950-09-17T05:30:00.000Z',
      lat: 23.78, lon: 72.63,
      cusps: [
        211.238637, 242.621113, 274.003589, 305.386064,
        334.003589,   2.621113,  31.238637,  62.621113,
         94.003589, 125.386064, 154.003589, 182.621113,
      ],
    },
    {
      name: 'Sachin Tendulkar',
      utc: '1973-04-24T08:55:00.000Z',
      lat: 18.966, lon: 72.833,
      cusps: [
        127.194023, 157.289496, 187.384969, 217.480442,
        247.384969, 277.289496, 307.194023, 337.289496,
          7.384969,  37.480442,  67.384969,  97.289496,
      ],
    },
    {
      name: 'Mark Zuckerberg',
      utc: '1984-05-14T05:00:00.000Z',
      lat: 40.70, lon: -74.00,
      cusps: [
        279.488431, 316.930733, 354.373034,  31.815336,
         54.373034,  76.930733,  99.488431, 136.930733,
        174.373034, 211.815336, 234.373034, 256.930733,
      ],
    },
    {
      name: 'Bill Gates',
      utc: '1955-10-29T04:58:00.000Z',
      lat: 47.60, lon: -122.333,
      cusps: [
         81.561630, 102.610092, 123.658553, 144.707015,
        183.658553, 222.610092, 261.561630, 282.610092,
        303.658553, 324.707015,   3.658553,  42.610092,
      ],
    },
    {
      name: 'Sri Sri Ravi Shankar',
      utc: '1956-05-12T18:30:00.000Z',
      lat: 8.767, lon: 77.383,
      cusps: [
        286.855960, 319.434118, 352.012277,  24.590435,
         52.012277,  79.434118, 106.855960, 139.434118,
        172.012277, 204.590435, 232.012277, 259.434118,
      ],
    },
  ];

  for (const pin of PINS) {
    it(`${pin.name}: 12 cusps match independent predictions to within ${TOL}°`, () => {
      const date = new Date(pin.utc);
      const loc = { latitude: pin.lat, longitude: pin.lon };
      const { cusps } = computeSripatiLagna(date, loc, 'lahiri', 'en',
                                            { includeCusps: true });
      for (let i = 0; i < 12; i++) {
        const delta = Math.abs(angularDelta(cusps[i]!, pin.cusps[i]!));
        expect(delta).toBeLessThan(TOL);
      }
    });
  }
});

describe('Sripati cusps: equator (φ=0) regression', () => {
  it('returns 12 well-formed cusps at the equator (no special-case path)', () => {
    const date = new Date('2025-03-21T12:00:00Z');
    const loc = { latitude: 0, longitude: 0 };
    const { cusps } = computeSripatiLagna(date, loc, 'lahiri', 'en',
                                          { includeCusps: true });
    expect(cusps).toHaveLength(12);
    for (const c of cusps) {
      expect(Number.isFinite(c)).toBe(true);
      expect(c).toBeGreaterThanOrEqual(0);
      expect(c).toBeLessThan(360);
    }
    for (let i = 0; i < 6; i++) {
      const delta = angularDelta(cusps[i + 6]!, cusps[i]!);
      expect(Math.abs(Math.abs(delta) - 180)).toBeLessThan(1e-9);
    }
  });
});
