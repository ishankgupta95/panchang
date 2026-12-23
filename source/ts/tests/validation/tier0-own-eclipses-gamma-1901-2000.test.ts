/**
 * @tier 0  NASA/Espenak: Five Millennium Canon, the solar eclipses of 1901-2000
 */
import { describe, it } from 'vitest';
import { expectSolarGammaOf } from '../reference/eclipse-canon';

describe('Tier 0: solar eclipses, geocentric', () => {
  it('all 228 eclipses of 1901-2000: gamma and the instant of greatest eclipse', () => {
    expectSolarGammaOf('1901', '2001', 228);
  }, 300_000);
});
