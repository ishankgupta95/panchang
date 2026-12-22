import { describe, it, expect } from 'vitest';
import * as math from '../../src/utils/math';

/*
 * The reference is worked out here from power series in 240-bit integers, so neither the platform's
 * functions nor the library's own output has any say in what is right.
 */
const BITS = 240n;
const ONE = 1n << BITS;
const view = new DataView(new ArrayBuffer(8));

function toFixed(x: number): bigint {
  view.setFloat64(0, x);
  const bits = view.getBigUint64(0);
  const exponent = Number((bits >> 52n) & 2047n);
  const mantissa = (bits & ((1n << 52n) - 1n)) | (exponent ? 1n << 52n : 0n);
  const shift = BITS + BigInt((exponent || 1) - 1075);
  const v = shift >= 0n ? mantissa << shift : mantissa >> -shift;
  return x < 0 ? -v : v;
}
function ulpOf(x: number): bigint {
  view.setFloat64(0, Math.abs(x));
  return 1n << BigInt(Math.max(Number(view.getBigUint64(0) >> 52n), 1) - 1075 + Number(BITS));
}
const mul = (a: bigint, b: bigint): bigint => (a * b) >> BITS;
const div = (a: bigint, b: bigint): bigint => (a << BITS) / b;
function sqrt(a: bigint): bigint {
  const n = a << BITS;
  if (n === 0n) return 0n;
  let x = 1n << BigInt((n.toString(2).length + 1) >> 1);
  for (;;) {
    const y = (x + n / x) >> 1n;
    if (y >= x) return x;
    x = y;
  }
}
function atanSeries(x: bigint): bigint {
  const z = mul(x, x);
  let term = x;
  let sum = x;
  for (let k = 3n; ; k += 2n) {
    term = -mul(term, z);
    const d = term / k;
    if (d === 0n) return sum;
    sum += d;
  }
}
/** For x >= 0. */
function atan(x: bigint): bigint {
  let halvings = 0n;
  while (x > ONE >> 6n) {
    x = div(x, ONE + sqrt(ONE + mul(x, x)));
    halvings++;
  }
  return atanSeries(x) << halvings;
}
const PI = 4n * (4n * atanSeries(ONE / 5n) - atanSeries(ONE / 239n));
const abs = (x: bigint): bigint => (x < 0n ? -x : x);
function atan2(y: bigint, x: bigint): bigint {
  const a = x === 0n ? PI / 2n : atan(div(abs(y), abs(x)));
  const v = x < 0n ? PI - a : a;
  return y < 0n ? -v : v;
}
function sinCos(x: bigint): { s: bigint; c: bigint } {
  const r = x % (2n * PI);
  const sums = [0n, 0n, 0n, 0n];
  let term = ONE;
  for (let k = 0; abs(term) > 1n; k++) {
    sums[k & 3]! += term;
    term = mul(term, r) / BigInt(k + 1);
  }
  return { s: sums[1]! - sums[3]!, c: sums[0]! - sums[2]! };
}

type Exact = (a: bigint, b: bigint) => bigint;
const EXACT: Record<keyof typeof math, Exact> = {
  sin: (a) => sinCos(a).s,
  cos: (a) => sinCos(a).c,
  tan: (a) => { const { s, c } = sinCos(a); return div(s, c); },
  asin: (a) => atan2(a, sqrt(ONE - mul(a, a))),
  acos: (a) => atan2(sqrt(ONE - mul(a, a)), a),
  atan2,
  hypot: (a, b) => sqrt(mul(a, a) + mul(b, b)),
};

function* uniform(seed: number): Generator<number> {
  let s = seed >>> 0;
  for (;;) {
    s = (Math.imul(s, 1664525) + 1013904223) >>> 0;
    yield s / 4294967296;
  }
}
const SAMPLES = 6000;
const next = uniform(20261222);
const draw = (): number => next.next().value as number;
/** Ordinary angles, large ones, and the doubles nearest a multiple of a quarter turn. */
const angle = (i: number): number => {
  if (i % 4 === 0) return (draw() - 0.5) * 2e5;
  if (i % 4 === 1) return Math.round(draw() * 400 + 1) * (Math.PI / 2);
  return (draw() - 0.5) * 14;
};
const sine = (i: number): number =>
  (i % 4 === 0 ? (draw() < 0.5 ? -1 : 1) * (1 - draw() * 1e-4) : 2 * draw() - 1);
const coordinate = (i: number): number => (2 * draw() - 1) * (i % 5 === 0 ? 1e-6 : 1);

describe('own math functions against a 240-bit reference', () => {
  const cases: [keyof typeof math, (i: number) => number, number][] = [
    ['sin', angle, 1], ['cos', angle, 1], ['tan', angle, 1], ['asin', sine, 1], ['acos', sine, 1],
    ['atan2', coordinate, 1.5], ['hypot', coordinate, 1.5],
  ];
  for (const [name, input, bound] of cases) {
    it(`${name}: within ${bound} units in the last place`, () => {
      let worst = 0;
      let at = '';
      for (let i = 0; i < SAMPLES; i++) {
        const a = input(i);
        const b = input(i + 1);
        const got = (math[name] as (x: number, y: number) => number)(a, b);
        const off = abs(toFixed(got) - EXACT[name](toFixed(a), toFixed(b)));
        const ulps = Number((off << 20n) / ulpOf(got)) / 2 ** 20;
        if (ulps > worst) { worst = ulps; at = `${name}(${a}, ${b})`; }
      }
      expect(worst, at).toBeLessThan(bound);
    });
  }

  it('signed zeros, the ends of the domain and NaN follow ECMAScript', () => {
    const { sin, cos, tan, asin, acos } = math;
    for (const f of [sin, tan, asin]) {
      expect(f(0)).toBe(0);
      expect(f(-0)).toBe(-0);
    }
    expect(cos(0)).toBe(1);
    expect(asin(1)).toBe(Math.PI / 2);
    expect(asin(-1)).toBe(-Math.PI / 2);
    expect(acos(1)).toBe(0);
    expect(acos(-1)).toBe(Math.PI);
    for (const f of [sin, cos, tan, asin, acos]) expect(f(NaN)).toBeNaN();
    for (const x of [1.0000001, -2, Infinity]) {
      expect(asin(x)).toBeNaN();
      expect(acos(x)).toBeNaN();
    }
    expect(math.atan2(0, 1)).toBe(0);
    expect(math.atan2(-0, 1)).toBe(-0);
    expect(math.atan2(0, -1)).toBe(Math.PI);
    expect(math.atan2(-0, -1)).toBe(-Math.PI);
    expect(math.atan2(0, -0)).toBe(Math.PI);
    expect(math.atan2(1, 0)).toBe(Math.PI / 2);
    expect(math.atan2(-1, -0)).toBe(-Math.PI / 2);
    expect(math.atan2(NaN, 1)).toBeNaN();
  });
});
