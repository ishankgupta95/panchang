/**
 * @tier 2  this repository: the shipped rise/set solver against its own frozen reference
 */
import { describe, it } from 'vitest';
import { EPOCHS, expectSameEvents } from '../reference/riseset-sweep';

describe('differential: interpolated rise/set vs the direct solver', () => {
  it('moon, 2088: same events, same instants', () => {
    expectSameEvents('moon', [EPOCHS[2]!]);
  }, 300_000);
});
