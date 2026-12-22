package io.github.ishankgupta95.panchang.internal.jsnum;

import java.math.BigInteger;

/**
 * The shortest decimal that reads back as a double, the closest one when several do, and the even one when two are
 * equally close. That is JavaScript's choice. {@code Double.toString} did not make it before JDK 19, and since then it
 * always wants two digits: 5e-324 is "4.9E-324".
 *
 * <p>The method is Raffaele Giulietti's "The Schubfach way to render doubles" (2021), sections 9 and 10, and the names
 * are its own. It works on whole numbers only, so nothing here rounds.
 */
final class ShortestDecimal {
    /** The value is {@code digits * 10^exponent}. */
    final long digits;
    final int exponent;

    private static final int K_MIN = -324;
    private static final int K_MAX = 292;
    private static final long MASK_63 = Long.MAX_VALUE;
    private static final long C_MIN = 1L << 52;
    private static final int Q_MIN = -1074;

    /** 10^-k as a 126-bit whole number rounded up, high and low 63 bits, from {@code K_MIN} on. */
    private static final long[] G = new long[2 * (K_MAX - K_MIN + 1)];

    static {
        for (int k = K_MIN; k <= K_MAX; k++) {
            int shift = floorLog2Pow10(-k) - 125;
            BigInteger numerator = BigInteger.TEN.pow(Math.max(-k, 0)).shiftLeft(Math.max(-shift, 0));
            BigInteger denominator = BigInteger.TEN.pow(Math.max(k, 0)).shiftLeft(Math.max(shift, 0));
            BigInteger g = numerator.divide(denominator).add(BigInteger.ONE);
            G[2 * (k - K_MIN)] = g.shiftRight(63).longValueExact();
            G[2 * (k - K_MIN) + 1] = g.longValue() & MASK_63;
        }
    }

    private ShortestDecimal(long digits, int exponent) {
        this.digits = digits;
        this.exponent = exponent;
    }

    /** For a finite {@code x} above zero. */
    static ShortestDecimal of(double x) {
        long bits = Double.doubleToRawLongBits(x);
        int biased = (int) (bits >>> 52);
        long fraction = bits & (C_MIN - 1);
        long c = biased == 0 ? fraction : C_MIN | fraction;
        int q = biased == 0 ? Q_MIN : biased - 1075;

        long out = c & 1;
        long cb = c << 2;
        long cbr = cb + 2;
        long cbl;
        int k;
        if (c != C_MIN || q == Q_MIN) {
            cbl = cb - 2;
            k = floorLog10Pow2(q);
        } else {
            // A power of two: the double below is half as far away as the one above.
            cbl = cb - 1;
            k = floorLog10ThreeQuartersPow2(q);
        }
        int h = q + floorLog2Pow10(-k) + 2;
        long g1 = G[2 * (k - K_MIN)];
        long g0 = G[2 * (k - K_MIN) + 1];
        long vb = roundToOdd(g1, g0, cb << h);
        long vbl = roundToOdd(g1, g0, cbl << h);
        long vbr = roundToOdd(g1, g0, cbr << h);

        long s = vb >> 2;
        if (s >= 10) {
            long lower = s / 10 * 10;
            long upper = lower + 10;
            boolean lowerIn = vbl + out <= lower << 2;
            boolean upperIn = (upper << 2) + out <= vbr;
            if (lowerIn != upperIn) {
                return trimmed(lowerIn ? lower : upper, k);
            }
        }
        long t = s + 1;
        boolean sIn = vbl + out <= s << 2;
        boolean tIn = (t << 2) + out <= vbr;
        if (sIn != tIn) {
            return trimmed(sIn ? s : t, k);
        }
        long middle = vb - ((s + t) << 1);
        return trimmed(middle < 0 || middle == 0 && (s & 1) == 0 ? s : t, k);
    }

    private static ShortestDecimal trimmed(long digits, int exponent) {
        while (digits % 10 == 0) {
            digits /= 10;
            exponent++;
        }
        return new ShortestDecimal(digits, exponent);
    }

    /** {@code g * cp / 2^127}, with the last bit set when that is not whole. */
    private static long roundToOdd(long g1, long g0, long cp) {
        long x1 = Math.multiplyHigh(g0, cp);
        long y0 = g1 * cp;
        long y1 = Math.multiplyHigh(g1, cp);
        long z = (y0 >>> 1) + x1;
        long w = y1 + (z >>> 63);
        return w | (z & MASK_63) + MASK_63 >>> 63;
    }

    private static int floorLog10Pow2(int e) {
        return (int) (e * 661_971_961_083L >> 41);
    }

    /** Of {@code 3/4 * 2^e}. */
    private static int floorLog10ThreeQuartersPow2(int e) {
        return (int) (e * 661_971_961_083L - 274_743_187_321L >> 41);
    }

    private static int floorLog2Pow10(int e) {
        return (int) (e * 913_124_641_741L >> 38);
    }
}
