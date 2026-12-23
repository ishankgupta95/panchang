/**
 *   bash parity/bench-api.sh [ts|go|rust|java...]
 *
 * What a user waits for, through the public API. The same cases, in the same order, are in
 * `source/go/internal/cmd/benchapi/main.go`, `source/rust/replay/src/bin/bench.rs` and
 * `source/java/src/test/java/.../replay/ApiBench.java`. Each prints the median in microseconds. Every run of a
 * case asks for dates that no run before it has asked for, but `known_day`, which asks again.
 */
import {
  computeAuspiciousDatesInRange,
  computeEclipsesForYear,
  computeFestivalsForYear,
  computeMoonPhasesForYear,
  computeRashiChart,
  computeShadbala,
  getDailyPanchang,
  STOCK_MUHURTA_RULES,
} from '../source/ts/src/index';

const DAY = 86_400_000;
const place = { latitude: 18.5204, longitude: 73.8567 };
const options = { timezone: 330 };

function run(name: string, times: number, each: number, body: (i: number) => unknown): void {
  const took: number[] = [];
  for (let i = 0; i < times; i++) {
    const start = performance.now();
    body(i);
    took.push(((performance.now() - start) * 1000) / each);
  }
  took.sort((a, b) => a - b);
  console.log(name, took[times >> 1]!.toFixed(1));
}

run('festivals_year', 30, 1, (i) => computeFestivalsForYear(1950 + i, place, options));
run('eclipses_year', 30, 1, (i) => computeEclipsesForYear(1900 + i, place, options));
run('phases_year', 20, 1, (i) => computeMoonPhasesForYear(1930 + i, options));
run('muhurta_60', 20, 1, (i) => {
  const start = Date.UTC(1980 + i, 0, 1);
  return computeAuspiciousDatesInRange(
    STOCK_MUHURTA_RULES['vivah']!, new Date(start), new Date(start + 59 * DAY), place, options);
});
const month = (i: number): void => {
  for (let k = 0; k < 30; k++) getDailyPanchang(new Date(Date.UTC(2010, 0, 1) + (i * 30 + k) * DAY), place, options);
};
run('new_day', 40, 30, month);
run('known_day', 40, 30, (i) => month(39 - i));
const birth = (i: number): Date => new Date(Date.UTC(2021, 0, 1) + i * 1.37 * DAY);
run('rashi', 400, 1, (i) => computeRashiChart(birth(i), place));
run('shadbala', 400, 1, (i) => computeShadbala(birth(400 + i), place));
