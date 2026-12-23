import { configDefaults, defineConfig } from 'vitest/config';

/**
 * Long sweeps over instants that shorter tests cover too, and five times slower when lines are counted.
 * `test:run` runs them. Without them coverage can only come out lower, so the thresholds mean as much.
 */
const NOT_UNDER_COVERAGE = [
  'tests/integration/festival-completeness.test.ts',
  'tests/validation/differential-eclipse.test.ts',
  'tests/validation/differential-ephemeris.test.ts',
  'tests/validation/differential-riseset*.test.ts',
  'tests/validation/tier0-own-eclipses*.test.ts',
];

export default defineConfig({
  test: {
    globals: true,
    environment: 'node',
    include: ['tests/**/*.test.ts'],
    exclude: [...configDefaults.exclude, ...(process.env.COVERAGE ? NOT_UNDER_COVERAGE : [])],
    // Only the 8,655 tests that declare no timeout of their own inherit this, and the slowest
    // of those measures 15 s (~53 s under coverage). The 26 slower tests set their own.
    testTimeout: 120_000,
    coverage: {
      provider: 'v8',
      include: ['src/**/*.ts'],
      exclude: ['src/types/**', 'src/i18n/**', 'src/**/*.test.ts'],
      thresholds: {
        lines: 90,
        branches: 85,
        functions: 90,
      },
    },
    benchmark: {
      include: ['tests/perf/**/*.bench.ts'],
    },
  },
});
