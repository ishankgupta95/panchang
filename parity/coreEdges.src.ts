/** Corners of the day and the instant: what no other golden of `core/` has. */

import { createHash } from 'node:crypto';

import { getDailyLabels, getDailyPanchang, getInstantPanchang } from '../source/ts/src/core/panchang';
import type { GeoLocation } from '../source/ts/src/types/location';
import type { InstantPanchangOptions, PanchangOptions } from '../source/ts/src/types/options';

const DAY = 86_400_000;

const PUNE: GeoLocation = { latitude: 18.52, longitude: 73.86, elevation: 560 };
const KATHMANDU: GeoLocation = { latitude: 27.7172, longitude: 85.324 };
const NEW_YORK: GeoLocation = { latitude: 40.7128, longitude: -74.006 };
const TROMSO: GeoLocation = { latitude: 69.6492, longitude: 18.9553 };

/** The value, or the code and text of the error. A plain error has its name for a code. */
function outcome(call: () => unknown): object {
  try {
    return { value: call() };
  } catch (e) {
    return { refused: [(e as { code?: string }).code ?? (e as Error).name, (e as Error).message] };
  }
}

/** Festival names, months and years of every day of a run, over one line of JSON a day. */
function labels(): object[] {
  const runs: [GeoLocation, PanchangOptions, number, number][] = [
    // From the first supported day, and to the last. 1963 and 1983 each lose a lunar month.
    [PUNE, { timezone: 'Asia/Kolkata' }, Date.UTC(1900, 0, 1), 400],
    [PUNE, { timezone: 330, language: 'hi', region: 'maharashtra' }, Date.UTC(1963, 8, 1), 400],
    [PUNE, { timezone: 330, masaSystem: 'amanta', region: 'gujarat' }, Date.UTC(1982, 8, 1), 400],
    [KATHMANDU, { timezone: 'Asia/Kathmandu', region: 'nepal' }, Date.UTC(1985, 6, 1), 400],
    [KATHMANDU, { timezone: 345, region: 'nepal', language: 'hi' }, Date.UTC(2026, 0, 1), 365],
    [{ latitude: 13.0827, longitude: 80.2707 }, { timezone: 330, region: 'tamil-nadu', language: 'hi' }, Date.UTC(2024, 10, 1), 400],
    [{ latitude: 10.8505, longitude: 76.2711 }, { timezone: 330, region: 'kerala', ayanamsa: 'raman' }, Date.UTC(2031, 0, 1), 365],
    [{ latitude: 22.5726, longitude: 88.3639 }, { timezone: 330, region: 'west-bengal', language: 'hi' }, Date.UTC(2055, 0, 1), 365],
    [NEW_YORK, { timezone: 'America/New_York', region: 'punjab' }, Date.UTC(2023, 9, 1), 400],
    [TROMSO, { timezone: 'Europe/Oslo', language: 'hi' }, Date.UTC(2025, 0, 1), 365],
    [PUNE, { timezone: 'Asia/Kolkata', sections: ['eclipse'] }, Date.UTC(2100, 0, 1), 365],
  ];
  return runs.map(([location, options, from, days]) => {
    const digest = createHash('sha256');
    let none = 0;
    for (let day = 0; day < days; day++) {
      const value = getDailyLabels(new Date(from + day * DAY), location, options);
      if (value === null) none++;
      digest.update(`${JSON.stringify(value)}\n`);
    }
    return { location, options, from, days, none, digest: digest.digest('hex') };
  });
}

const FIRST = Date.UTC(1900, 0, 1);
const LAST = Date.UTC(2101, 0, 1) - 1;

function days(): object[] {
  const plain: PanchangOptions = { timezone: 330 };
  const cases: [GeoLocation, PanchangOptions, number][] = [
    [PUNE, plain, FIRST], [PUNE, { timezone: 0, language: 'hi' }, LAST],
    [PUNE, plain, FIRST - 1], [PUNE, plain, LAST + 1],
    // Before 1970 a fraction of a millisecond is cut towards zero, not down.
    [KATHMANDU, { timezone: 'Asia/Kathmandu', region: 'nepal', janmaRashi: 11, janmaNakshatra: 26 }, Date.UTC(1969, 11, 31, 23, 59, 59, 999)],
    [PUNE, { timezone: 'Mars/Olympus' }, 0], [PUNE, { timezone: 841 }, 0], [PUNE, { timezone: -721 }, 0],
    [{ latitude: 90.5, longitude: 0 }, plain, 0], [{ latitude: 0, longitude: 181 }, plain, 0],
    [PUNE, { ...plain, janmaRashi: 12 }, 0], [PUNE, { ...plain, janmaRashi: -1 }, 0],
    [PUNE, { ...plain, janmaNakshatra: 27, sections: [], computeEndTimes: false }, 0],
    // The clock of a place far from its own Sun: its calendar day has no sunrise in it, or a late one.
    [NEW_YORK, { timezone: 840 }, Date.UTC(2025, 5, 1)], [KATHMANDU, { timezone: -720 }, Date.UTC(2025, 5, 1)],
    // No sunrise, but a bad option is not looked at.
    [TROMSO, { timezone: 60, janmaRashi: 12 }, Date.UTC(2025, 5, 21)],
  ];
  return cases.map(([location, options, at]) => ({
    location, options, at, ...outcome(() => getDailyPanchang(new Date(at), location, options)),
  }));
}

function instants(): object[] {
  const full: InstantPanchangOptions = {
    ayanamsa: 'krishnamurti', language: 'hi', masaSystem: 'amanta', region: 'nepal', janmaRashi: 0, janmaNakshatra: 0,
  };
  const cases: [GeoLocation, InstantPanchangOptions, number][] = [
    [PUNE, {}, FIRST], [PUNE, {}, LAST], [PUNE, {}, FIRST - 1], [PUNE, {}, LAST + 1],
    [KATHMANDU, full, Date.UTC(1969, 11, 31, 23, 59, 59, 999)], [KATHMANDU, full, Date.UTC(2026, 3, 14, 6)],
    // A Monday of Nepal's solar Shrawan, while the lunar month is still Ashadha.
    [KATHMANDU, { region: 'nepal' }, Date.UTC(2026, 6, 20, 6)],
    // In the winter of 1983 that lost a lunar month.
    [PUNE, { computeEndTimes: false }, Date.UTC(1983, 1, 20, 12)],
    [NEW_YORK, { region: 'punjab' }, Date.UTC(2025, 9, 20, 23)],
    [TROMSO, {}, Date.UTC(2025, 5, 21)], [TROMSO, {}, Date.UTC(2025, 11, 21)],
    [{ latitude: -91, longitude: 0 }, {}, 0], [PUNE, { janmaRashi: 12 }, 0], [PUNE, { janmaNakshatra: -1 }, 0],
  ];
  return cases.map(([location, options, at]) => ({
    location, options, at, ...outcome(() => getInstantPanchang(new Date(at), location, options)),
  }));
}

export function coreEdgesGolden(): object {
  return { labels: labels(), days: days(), instants: instants() };
}
