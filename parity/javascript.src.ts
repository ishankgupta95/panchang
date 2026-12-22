/**
 * What the language itself does with numbers and JSON, for the ports that have to do it by hand:
 * `testdata/goldens/utils/javascript-golden.json`. Nothing here comes from `source/ts/src/`.
 *
 * A double is written as its 64 bits, because JSON has no -0, NaN or Infinity.
 */
import { createHash } from 'node:crypto';

const view = new DataView(new ArrayBuffer(8));

/** One NaN for all: which one an operation gives depends on the processor. */
function bitsOf(x: number): string {
  if (Number.isNaN(x)) return '7ff8000000000000';
  view.setFloat64(0, x);
  return view.getBigUint64(0).toString(16).padStart(16, '0');
}
function fromBits(bits: bigint): number {
  view.setBigUint64(0, bits);
  return view.getFloat64(0);
}

/** Numerical Recipes' `ranqd1`, as in `goldens.src.ts`. */
function* draws(seed: number): Generator<number> {
  let s = seed >>> 0;
  for (;;) {
    s = (Math.imul(s, 1664525) + 1013904223) >>> 0;
    yield s;
  }
}
function* uniform(seed: number, range: number): Generator<number> {
  for (const s of draws(seed)) yield ((s / 4294967296) * 2 - 1) * range;
}

function* anyBits(seed: number): Generator<number> {
  const next = draws(seed);
  for (;;) {
    const high = BigInt(next.next().value as number);
    const x = fromBits((high << 32n) | BigInt(next.next().value as number));
    if (Number.isFinite(x)) yield x;
  }
}
function* powersOfTwo(): Generator<number> {
  for (let e = -1074; e <= 1023; e++) {
    const bits = e < -1022 ? 1n << BigInt(e + 1074) : BigInt(e + 1023) << 52n;
    yield fromBits(bits - 1n);
    yield fromBits(bits);
    yield fromBits(bits + 1n);
  }
}
function* mapped(values: Iterable<number>, f: (x: number) => number): Generator<number> {
  for (const x of values) yield f(x);
}
function take(values: Iterable<number>, count: number): number[] {
  const out: number[] = [];
  for (const x of values) {
    if (out.length === count) break;
    out.push(x);
  }
  return out;
}

const SAMPLES = 200_000;
/** `toFixed` in a port may work out every decimal a double has, which is slow. */
const FIXED_SAMPLES = 20_000;

const INPUTS: Record<string, () => number[]> = {
  /** Two draws, high word first, skipping what is not finite. */
  bits: () => take(anyBits(0x7e01), SAMPLES),
  degrees: () => take(uniform(0x7e02, 360), SAMPLES),
  /** Few decimals, so many of them sit near a decimal tie. */
  thousandths: () => take(mapped(uniform(0x7e03, 1e7), (x) => Math.round(x) / 1000), SAMPLES),
  /** Exact ties, for `round` and for `toFixed` with up to three digits. */
  sixteenths: () => take(mapped(uniform(0x7e04, 1e5), (x) => Math.round(x) / 16), SAMPLES),
  /** Whole numbers on both sides of 2^53 and of 1e21. */
  large: () => take(mapped(uniform(0x7e05, 1), (x) => Math.floor(x * x * x * x * x * 1e23)), SAMPLES),
  /** 2^e and its two neighbours, for every e from -1074 to 1023: the spacing changes there. */
  powersOfTwo: () => [...powersOfTwo()],
};

function digest(chunks: Iterable<string | Buffer>): string {
  const h = createHash('sha256');
  for (const c of chunks) h.update(c);
  return h.digest('hex');
}
const lines = (texts: string[]): string => digest([texts.join('\n') + '\n']);
const doubles = (values: number[]): string =>
  digest(values.map((v) => { const b = Buffer.allocUnsafe(8); b.writeDoubleLE(v); return b; }));

const EDGES = [
  0, -0, 1, -1, 0.5, -0.5, 1.5, -1.5, 2.5, -2.5, 0.2, -0.2, 0.49999999999999994, -0.49999999999999994,
  -0.5000000000000001, 4503599627370495.5, -4503599627370495.5, 4503599627370497, 9007199254740991, 9007199254740992,
  9007199254740993, -9007199254740993, 1e6, 123456789012345680000, 1e20, 999999999999999900000, 1e21, 1.5e21, -1e21,
  1e22, 1e-5, 1e-6, 1.4e-6, 9.999999999999999e-7, 1e-7, 1.5e-7, -1e-7, 1e-10, 0.1, 0.2 + 0.1, 1 / 3, 2 / 3, 1e23,
  5e-324, -5e-324, 1e-323, 2e-323, 2.225073858507201e-308, 2.2250738585072014e-308, 1.7976931348623157e308,
  5.684341886080802e-14, 9.5367431640625e-7, 66.625, -67.125, 70.125, 0.375, 0.145, 1.005, -0.001, 0.0005, 999.995,
  0.05, 0.95, 1.45, 8.345, 25.5, -25.5, 1000000000000000128, 8.64e15, -8.64e15, 8.640000000000001e15,
  -8.640000000000001e15, 8639999999999999.5, 1700000000000.75, -1700000000000.75, NaN, Infinity, -Infinity,
];
const FIXED_DIGITS = [0, 1, 2, 3, 6, 20];

const DIVISORS = [360, -360, 0.7, 27, 1e-3];

const STRINGS = [
  '', 'plain', Array.from({ length: 0x80 }, (_, i) => String.fromCharCode(i)).join(''), 'a/b', '"quoted" \\ back',
  '\u0080\u009f\u00a0\u00ad\u200b\u200d\u2028\u2029\ufeff\uffff', 'एकादशी', 'क्ष', '\ud83d\ude4f', '<b>&amp;</b>',
  '\ud800', '\udc00', '\ude4f\ud83d', 'x\ud83dy',
];

const DOCUMENTS: unknown[] = [
  null, true, false, 0, 1.25, 1e21, 'x', [], {}, [[]], [{}], { a: {} }, { a: [] }, [1, [2, [3, []]], {}],
  { z: 1, a: 2, m: { y: null, b: [true, false] }, '': 0, 'key "q"\n': '\t' },
  [{ name: 'एकादशी', at: '2025-01-14T00:00:00.000Z', list: [0.1, -3, 1e-7] }, null, 'last'],
];

export function javascriptGolden(): unknown {
  return {
    _meta: {
      generator: 'parity/goldens.src.ts (bash parity/goldens.sh)',
      baseline: 'master @ 02bfd9c, v5.5.0',
      source: 'the language: Math.round, %, String, toFixed, new Date and JSON.stringify. No src/ counterpart',
      claim: 'A port reproduces each of them exactly, -0 included.',
      sample: 'doubles as 64 bits in hexadecimal; the inputs of the sweeps are described in parity/javascript.src.ts',
    },
    fixedDigits: FIXED_DIGITS,
    divisors: DIVISORS,
    numbers: EDGES.map((x) => {
      const time = new Date(x).getTime();
      return {
        x: bitsOf(x),
        text: String(x),
        json: JSON.stringify(x),
        round: bitsOf(Math.round(x)),
        fixed: FIXED_DIGITS.map((d) => x.toFixed(d)),
        remainder: DIVISORS.map((d) => bitsOf(x % d)),
        time: Number.isNaN(time) ? null : time,
      };
    }),
    sweeps: Object.fromEntries(Object.entries(INPUTS).map(([name, make]) => {
      const values = make();
      return [name, {
        samples: values.length,
        input: doubles(values),
        text: lines(values.map(String)),
        round: doubles(values.map(Math.round)),
        remainder: doubles(values.map((x, i) => x % DIVISORS[i % DIVISORS.length]!)),
        fixedSamples: Math.min(values.length, FIXED_SAMPLES),
        fixed: lines(values.slice(0, FIXED_SAMPLES).map((x, i) => x.toFixed(FIXED_DIGITS[i % FIXED_DIGITS.length]))),
      }];
    })),
    strings: STRINGS.map((s) => ({
      units: Array.from({ length: s.length }, (_, i) => s.charCodeAt(i)),
      json: JSON.stringify(s),
    })),
    documents: DOCUMENTS.map((value) => ({
      value, compact: JSON.stringify(value), indented: JSON.stringify(value, null, 2),
    })),
  };
}
