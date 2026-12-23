/**
 * @tier 0  NASA/Espenak: Five Millennium Canon, the solar eclipses of 2001-2100
 */
import { describe, it } from 'vitest';
import { expectSolarGammaOf } from '../reference/eclipse-canon';

describe('Tier 0: solar eclipses, geocentric', () => {
  it('all 224 eclipses of 2001-2100: gamma and the instant of greatest eclipse', () => {
    expectSolarGammaOf('2001', '2101', 224);
  }, 300_000);
});
