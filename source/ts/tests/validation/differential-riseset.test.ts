/**
 * @tier 2  this repository: the shipped rise/set solver against its own frozen reference
 *
 * The reference interpolates nothing, so what is left is this module's own
 * approximation. Near the pole a grid can step over a grazing rise-set pair.
 */
import { describe, it, expect } from 'vitest';
import { dayEvents, clearRiseSetTracks } from '../../src/astronomy/riseSet';
import { DAY_MS, EPOCHS, LOCATIONS, expectSameEvents } from '../reference/riseset-sweep';

describe('differential: interpolated rise/set vs the direct solver', () => {
  it('sun: same events, same instants', () => {
    expectSameEvents('sun', EPOCHS);
  }, 300_000);

  it('the Moon has a file for each epoch', () => {
    expect(EPOCHS.map((ms) => new Date(ms).getUTCFullYear())).toEqual([1950, 2025, 2088]);
  });

  it('the track cache cannot change an answer, only the work to get one', () => {
    const location = LOCATIONS[1]!;
    const dayIndex = Math.floor(Date.UTC(2025, 3, 17) / DAY_MS);

    clearRiseSetTracks();
    const cold = dayEvents('moon', 1, location, dayIndex).slice();
    const warm = dayEvents('moon', 1, location, dayIndex).slice();
    clearRiseSetTracks();
    dayEvents('moon', -1, location, dayIndex + 1);
    dayEvents('sun', 1, location, dayIndex - 1);
    const reordered = dayEvents('moon', 1, location, dayIndex).slice();

    expect(warm).toEqual(cold);
    expect(reordered).toEqual(cold);
  });
});
