/**
 * @tier 1  Spica's Hipparcos place and proper motion (van Leeuwen 2007), reduced by astronomy-engine
 *
 * True Chitrapaksha holds Spica at 180° sidereal, so the ayanamsa is the star's mean longitude of date minus 180°.
 */
import { describe, it, expect } from 'vitest';
import * as Astronomy from 'astronomy-engine';
import { computeAyanamsa } from '../../src/astronomy/ayanamsa';

const DEG = Math.PI / 180;
const RA = (13 + 25 / 60 + 11.57937 / 3600) * 15;
const DEC = -(11 + 9 / 60 + 40.7501 / 3600);
const PM_RA_COS_DEC = -42.35;
const PM_DEC = -30.67;
const J2000_MS = Date.UTC(2000, 0, 1, 12);

function spicaMeanLongitude(date: Date): number {
  const years = (date.getTime() - J2000_MS) / (365.25 * 86_400_000);
  const dec = (DEC + (PM_DEC * years) / 3.6e6) * DEG;
  const ra = (RA + (PM_RA_COS_DEC * years) / 3.6e6 / Math.cos(DEC * DEG)) * DEG;
  const time = Astronomy.MakeTime(date);
  const j2000 = new Astronomy.Vector(
    Math.cos(dec) * Math.cos(ra), Math.cos(dec) * Math.sin(ra), Math.sin(dec), time,
  );
  const ofDate = Astronomy.RotateVector(Astronomy.Rotation_EQJ_ECT(time), j2000);
  const nutation = Astronomy.e_tilt(time).dpsi / 3600;
  return ((Math.atan2(ofDate.y, ofDate.x) / DEG + 360) % 360) - nutation;
}

describe('True Chitrapaksha follows the star', () => {
  it('keeps Spica at 180° sidereal within 0.01″, 1900 to 2100', () => {
    let worst = 0;
    for (let year = 1900; year <= 2100; year += 5) {
      const date = new Date(Date.UTC(year, 5, 15));
      const sidereal = spicaMeanLongitude(date) - computeAyanamsa(date, 'true-chitra');
      worst = Math.max(worst, Math.abs(sidereal - 180) * 3600);
    }
    expect(worst).toBeLessThan(0.01);
  });
});
