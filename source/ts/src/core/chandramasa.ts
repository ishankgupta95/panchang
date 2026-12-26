import type { ChandraMasaInfo } from '../types/elements';
import type { MasaSystem } from '../types/options';
import { boundingNewMoons, type NewMoonBounds } from '../astronomy/newMoon';

/**
 * The Amavasya initiating an Amanta month falls one rashi behind the month's name
 * (Sun in Meena → Chaitra). Mean-motion new moons overshoot the Sankranti boundary
 * near aphelion, where Adhika Jyeshtha/Ashadha occur, so the TRUE ones are required.
 */
export function computeChandraMasa(
  siderealSun: number,
  siderealMoon: number,
  nameFn: (index: number, isAdhika: boolean) => string,
  system: MasaSystem = 'purnimanta',
  refDate: Date,
  getSiderealSun: (d: Date) => number,
  getBounds: (ref: Date) => NewMoonBounds = boundingNewMoons,
): ChandraMasaInfo {
  const elongation = ((siderealMoon - siderealSun) + 360) % 360;

  const { prev, next } = getBounds(refDate);
  const sunAtPrevNewMoon = ((getSiderealSun(prev) % 360) + 360) % 360;
  const sunAtNextNewMoon = ((getSiderealSun(next) % 360) + 360) % 360;
  const solarMonthAtPrev = Math.floor(sunAtPrevNewMoon / 30);
  const solarMonthAtNext = Math.floor(sunAtNextNewMoon / 30);

  const isAdhika = solarMonthAtPrev === solarMonthAtNext;

  const amantaIndex = (solarMonthAtPrev + 1) % 12;
  const amantaName = nameFn(amantaIndex, isAdhika);

  const isKrishnaPaksha = elongation >= 180;
  const purnimantaIndex =
    isKrishnaPaksha && !isAdhika ? (amantaIndex + 1) % 12 : amantaIndex;
  const purnimantaName = nameFn(purnimantaIndex, isAdhika);

  const index = system === 'amanta' ? amantaIndex : purnimantaIndex;
  const name = system === 'amanta' ? amantaName : purnimantaName;

  return { index, name, isAdhika, system, amantaIndex, amantaName, purnimantaIndex, purnimantaName };
}

/**
 * Whether the lunation after today's is adhika. Bathukamma opens on the last Amavasya before Navaratri, so an
 * Adhika Ashwin (2020) moves it on a month.
 */
export function isNextMasaAdhika(
  refDate: Date,
  getSiderealSun: (d: Date) => number,
  getBounds: (ref: Date) => NewMoonBounds = boundingNewMoons,
): boolean {
  const { next } = getBounds(refDate);
  const following = getBounds(new Date(next.getTime() + 15 * 86_400_000));
  const rashiAt = (d: Date): number => Math.floor((((getSiderealSun(d) % 360) + 360) % 360) / 30);
  return rashiAt(next) === rashiAt(following.next);
}

/**
 * The amanta month a kshaya lunation swallows (its two Sankrantis name two months, and it keeps the
 * first), or `null`. 1983: Pausha held Magha too, and Adhika Phalguna followed.
 */
export function lostMasaIndex(
  refDate: Date,
  getSiderealSun: (d: Date) => number,
  getBounds: (ref: Date) => NewMoonBounds = boundingNewMoons,
): number | null {
  const { prev, next } = getBounds(refDate);
  const rashiAt = (d: Date): number => Math.floor((((getSiderealSun(d) % 360) + 360) % 360) / 30);
  const atPrev = rashiAt(prev);
  return (rashiAt(next) - atPrev + 12) % 12 === 2 ? (atPrev + 2) % 12 : null;
}
