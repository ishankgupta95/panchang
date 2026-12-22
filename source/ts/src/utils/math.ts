/*
 * sin, cos, tan, asin, acos, atan and atan2 are ported from fdlibm (FreeBSD's revision):
 *
 * ====================================================
 * Copyright (C) 1993 by Sun Microsystems, Inc. All rights reserved.
 *
 * Developed at SunSoft, a Sun Microsystems, Inc. business.
 * Permission to use, copy, modify, and distribute this
 * software is freely granted, provided that this notice
 * is preserved.
 * ====================================================
 */
/**
 * The library's own transcendental functions, built from `+ - * /`, `Math.sqrt` and `Math.floor`,
 * which IEEE 754 defines to the last bit. `Math.sin` and the rest are not, and differ between V8,
 * JavaScriptCore, Hermes and other languages; the linter bans them in `src/`. Accurate to about one
 * unit in the last place, as V8's are. Angles must stay below 2^20 * pi/2 (1.6 million radians).
 *
 * `astronomy/trig.ts` is a separate, faster and less exact pair for summing series.
 */
const INV_PIO2 = 6.36619772367581382433e-1;
const PIO2_1 = 1.57079632673412561417, PIO2_1T = 6.07710050650619224932e-11;
const PIO2_2 = 6.07710050630396597660e-11, PIO2_2T = 2.02226624879595063154e-21;
const PIO2_3 = 2.02226624871116645580e-21, PIO2_3T = 8.47842766036889956997e-32;
const PIO4 = 7.85398163397448278999e-1, PIO4_LO = 3.06161699786838301793e-17;
const PIO2_HI = 1.57079632679489655800, PIO2_LO = 6.12323399573676603587e-17;
const PI = 3.14159265358979311600, PI_LO = 1.2246467991473531772e-16;

/** The leading 26 bits, so that the square of the result is exact. */
function head(x: number): number {
  const c = x * 134217729;
  return c - (c - x);
}
function kSin(x: number, y: number): number {
  const z = x * x, w = z * z;
  const r = 8.33333333332248946124e-3 + z * (-1.98412698298579493134e-4 + z * 2.75573137070700676789e-6)
    + z * w * (-2.50507602534068634195e-8 + z * 1.58969099521155010221e-10);
  const v = z * x;
  return x - ((z * (0.5 * y - v * r) - y) - v * -1.66666666666666324348e-1);
}
function kCos(x: number, y: number): number {
  const z = x * x, w = z * z;
  const r = z * (4.16666666666666019037e-2 + z * (-1.38888888888741095749e-3 + z * 2.48015872894767294178e-5))
    + w * w * (-2.75573143513906633035e-7 + z * (2.08757232129817482790e-9 + z * -1.13596475577881948265e-11));
  const hz = 0.5 * z, u = 1 - hz;
  return u + (((1 - u) - hz) + (z * r - x * y));
}
function kTan(x: number, y: number, odd: boolean): number {
  const big = x >= 0.67434 || x <= -0.67434;
  const neg = x < 0;
  if (big) {
    if (neg) { x = -x; y = -y; }
    x = (PIO4 - x) + (PIO4_LO - y);
    y = 0;
  }
  const z = x * x, w = z * z;
  const r0 = 1.33333333333201242699e-1 + w * (2.18694882948595424599e-2 + w * (3.59207910759131235356e-3
    + w * (5.88041240820264096874e-4 + w * (7.81794442939557092300e-5 + w * -1.85586374855275456654e-5))));
  const v0 = z * (5.39682539762260521377e-2 + w * (8.86323982359930005737e-3 + w * (1.45620945432529025516e-3
    + w * (2.46463134818469906812e-4 + w * (7.14072491382608190305e-5 + w * 2.59073051863633712884e-5)))));
  const s = z * x;
  const r = y + z * (s * (r0 + v0) + y) + 3.33333333333334091986e-1 * s;
  const u = x + r;
  if (big) {
    const v = odd ? -1 : 1;
    const t = v - 2 * (x - (u * u / (u + v) - r));
    return neg ? -t : t;
  }
  if (!odd) return u;
  const h = head(u), v = r - (h - x), a = -1 / u, t = head(a);
  return t + a * ((1 + t * h) + t * v);
}

export function sin(x: number): number {
  if (x < PIO4 && x > -PIO4) return x < 1e-8 && x > -1e-8 ? x : kSin(x, 0);
  const n = Math.floor(x * INV_PIO2 + 0.5);
  const ax = x < 0 ? -x : x;
  let r = x - n * PIO2_1, w = n * PIO2_1T;
  let y0 = r - w;
  if ((y0 < 0 ? -y0 : y0) * 65536 < ax) {
    let t = r;
    w = n * PIO2_2; r = t - w; w = n * PIO2_2T - ((t - r) - w); y0 = r - w;
    if ((y0 < 0 ? -y0 : y0) * 562949953421312 < ax) {
      t = r; w = n * PIO2_3; r = t - w; w = n * PIO2_3T - ((t - r) - w); y0 = r - w;
    }
  }
  const y1 = (r - y0) - w, q = n & 3;
  const v = (q & 1) === 0 ? kSin(y0, y1) : kCos(y0, y1);
  return (q & 2) === 0 ? v : -v;
}
export function cos(x: number): number {
  if (x < PIO4 && x > -PIO4) return kCos(x, 0);
  const n = Math.floor(x * INV_PIO2 + 0.5);
  const ax = x < 0 ? -x : x;
  let r = x - n * PIO2_1, w = n * PIO2_1T;
  let y0 = r - w;
  if ((y0 < 0 ? -y0 : y0) * 65536 < ax) {
    let t = r;
    w = n * PIO2_2; r = t - w; w = n * PIO2_2T - ((t - r) - w); y0 = r - w;
    if ((y0 < 0 ? -y0 : y0) * 562949953421312 < ax) {
      t = r; w = n * PIO2_3; r = t - w; w = n * PIO2_3T - ((t - r) - w); y0 = r - w;
    }
  }
  const y1 = (r - y0) - w, q = n & 3;
  const v = (q & 1) === 0 ? kCos(y0, y1) : kSin(y0, y1);
  return q === 1 || q === 2 ? -v : v;
}
export function tan(x: number): number {
  if (x < PIO4 && x > -PIO4) return x < 1e-8 && x > -1e-8 ? x : kTan(x, 0, false);
  const n = Math.floor(x * INV_PIO2 + 0.5);
  const ax = x < 0 ? -x : x;
  let r = x - n * PIO2_1, w = n * PIO2_1T;
  let y0 = r - w;
  if ((y0 < 0 ? -y0 : y0) * 65536 < ax) {
    let t = r;
    w = n * PIO2_2; r = t - w; w = n * PIO2_2T - ((t - r) - w); y0 = r - w;
    if ((y0 < 0 ? -y0 : y0) * 562949953421312 < ax) {
      t = r; w = n * PIO2_3; r = t - w; w = n * PIO2_3T - ((t - r) - w); y0 = r - w;
    }
  }
  const y1 = (r - y0) - w, q = n & 3;
  return kTan(y0, y1, (q & 1) === 1);
}

function ratio(z: number): number {
  const p = z * (1.66666666666666657415e-1 + z * (-3.25565818622400915405e-1 + z * (2.01212532134862925881e-1
    + z * (-4.00555345006794114027e-2 + z * (7.91534994289814532176e-4 + z * 3.47933107596021167570e-5)))));
  const q = 1 + z * (-2.40339491173441421878 + z * (2.02094576023350569471 + z * (-6.88283971605453293030e-1
    + z * 7.70381505559019352791e-2)));
  return p / q;
}
export function asin(x: number): number {
  const ax = x < 0 ? -x : x;
  if (ax < 0.5) return ax < 1e-8 ? x : x + x * ratio(x * x);
  if (ax >= 1) return ax === 1 ? x * PIO2_HI : NaN;
  const t = (1 - ax) * 0.5, r = ratio(t), s = Math.sqrt(t);
  let v: number;
  if (ax >= 0.975) v = PIO2_HI - (2 * (s + s * r) - PIO2_LO);
  else {
    const w = head(s), c = (t - w * w) / (s + w);
    v = PIO4 - ((2 * s * r - (PIO2_LO - 2 * c)) - (PIO4 - 2 * w));
  }
  return x > 0 ? v : -v;
}
export function acos(x: number): number {
  if (x < 0.5 && x > -0.5) return PIO2_HI - (x - (PIO2_LO - x * ratio(x * x)));
  if (x <= -0.5) {
    if (x <= -1) return x === -1 ? PI : NaN;
    const z = (1 + x) * 0.5, s = Math.sqrt(z);
    return PI - 2 * (s + (ratio(z) * s - PIO2_LO));
  }
  if (x >= 1) return x === 1 ? 0 : NaN;
  const z = (1 - x) * 0.5, s = Math.sqrt(z), d = head(s), c = (z - d * d) / (s + d);
  return 2 * (d + (ratio(z) * s + c));
}

/** For x >= 0. */
function atanPos(x: number): number {
  let hi = 0, lo = 0, direct = false;
  if (x < 0.4375) { if (x < 1e-8) return x; direct = true; }
  else if (x < 0.6875) { hi = 4.63647609000806093515e-1; lo = 2.26987774529616870924e-17; x = (2 * x - 1) / (2 + x); }
  else if (x < 1.1875) { hi = PIO4; lo = PIO4_LO; x = (x - 1) / (x + 1); }
  else if (x < 2.4375) { hi = 9.82793723247329054082e-1; lo = 1.39033110312309984516e-17; x = (x - 1.5) / (1 + 1.5 * x); }
  else if (x < 73786976294838206464) { hi = PIO2_HI; lo = PIO2_LO; x = -1 / x; }
  else return PIO2_HI;
  const z = x * x, w = z * z;
  const s1 = z * (3.33333333333329318027e-1 + w * (1.42857142725034663711e-1 + w * (9.09088713343650656196e-2
    + w * (6.66107313738753120669e-2 + w * (4.97687799461593236017e-2 + w * 1.62858201153657823623e-2)))));
  const s2 = w * (-1.99999999998764832476e-1 + w * (-1.11111104054623557880e-1 + w * (-7.69187620504482999495e-2
    + w * (-5.83357013379057348645e-2 + w * -3.65315727442169155270e-2))));
  return direct ? x - x * (s1 + s2) : hi - ((x * (s1 + s2) - lo) - x);
}
export function atan2(y: number, x: number): number {
  if (x !== x || y !== y) return NaN;
  const left = x < 0 || (x === 0 && 1 / x < 0);
  if (y === 0) return left ? (1 / y < 0 ? -PI : PI) : y;
  const ay = y < 0 ? -y : y, ax = x < 0 ? -x : x;
  const z = ax === 0 ? PIO2_HI : atanPos(ay / ax);
  const v = left && ax !== 0 ? PI - (z - PI_LO) : z;
  return y < 0 ? -v : v;
}
/** No overflow guard: lengths here are astronomical units or kilometres. */
export function hypot(x: number, y: number, z = 0): number {
  return Math.sqrt(x * x + y * y + z * z);
}
