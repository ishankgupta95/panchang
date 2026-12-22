/*
 * sin, cos, tan, asin, acos, atanPos and atan2 are ported from fdlibm (FreeBSD's revision):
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
package io.github.ishankgupta95.panchang.internal.utils;

/**
 * The library's own transcendental functions, bit-identical to {@code source/ts/src/utils/math.ts}: built from
 * {@code + - * /}, {@code Math.sqrt} and {@code Math.floor}, which IEEE 754 defines to the last bit. {@code Math.sin}
 * and the rest are not, {@code StrictMath} rounds differently, and a test bans both. Accurate to about one unit in the
 * last place. Angles must stay below 2^20 * pi/2 (1.6 million radians).
 *
 * <p>{@code astronomy.Trig} is a separate, faster and less exact pair for summing series. This class is not called
 * {@code Math} because it would hide {@code java.lang.Math} from its package.
 */
public final class OwnMath {
    private static final double INV_PIO2 = 6.36619772367581382433e-1;
    private static final double PIO2_1 = 1.57079632673412561417;
    private static final double PIO2_1T = 6.07710050650619224932e-11;
    private static final double PIO2_2 = 6.07710050630396597660e-11;
    private static final double PIO2_2T = 2.02226624879595063154e-21;
    private static final double PIO2_3 = 2.02226624871116645580e-21;
    private static final double PIO2_3T = 8.47842766036889956997e-32;
    private static final double PIO4 = 7.85398163397448278999e-1;
    private static final double PIO4_LO = 3.06161699786838301793e-17;
    private static final double PIO2_HI = 1.57079632679489655800;
    private static final double PIO2_LO = 6.12323399573676603587e-17;
    private static final double PI = 3.14159265358979311600;
    private static final double PI_LO = 1.2246467991473531772e-16;

    private OwnMath() {
    }

    /** The leading 26 bits, so that the square of the result is exact. */
    private static double head(double x) {
        double c = x * 134217729;
        return c - (c - x);
    }

    private static double kSin(double x, double y) {
        double z = x * x;
        double w = z * z;
        double r = 8.33333333332248946124e-3 + z * (-1.98412698298579493134e-4 + z * 2.75573137070700676789e-6)
            + z * w * (-2.50507602534068634195e-8 + z * 1.58969099521155010221e-10);
        double v = z * x;
        return x - ((z * (0.5 * y - v * r) - y) - v * -1.66666666666666324348e-1);
    }

    private static double kCos(double x, double y) {
        double z = x * x;
        double w = z * z;
        double r = z * (4.16666666666666019037e-2
                + z * (-1.38888888888741095749e-3 + z * 2.48015872894767294178e-5))
            + w * w * (-2.75573143513906633035e-7
                + z * (2.08757232129817482790e-9 + z * -1.13596475577881948265e-11));
        double hz = 0.5 * z;
        double u = 1 - hz;
        return u + (((1 - u) - hz) + (z * r - x * y));
    }

    private static double kTan(double x, double y, boolean odd) {
        boolean big = x >= 0.67434 || x <= -0.67434;
        boolean neg = x < 0;
        if (big) {
            if (neg) {
                x = -x;
                y = -y;
            }
            x = (PIO4 - x) + (PIO4_LO - y);
            y = 0;
        }
        double z = x * x;
        double w = z * z;
        double r0 = 1.33333333333201242699e-1 + w * (2.18694882948595424599e-2 + w * (3.59207910759131235356e-3
            + w * (5.88041240820264096874e-4 + w * (7.81794442939557092300e-5 + w * -1.85586374855275456654e-5))));
        double v0 = z * (5.39682539762260521377e-2 + w * (8.86323982359930005737e-3 + w * (1.45620945432529025516e-3
            + w * (2.46463134818469906812e-4 + w * (7.14072491382608190305e-5 + w * 2.59073051863633712884e-5)))));
        double s = z * x;
        double r = y + z * (s * (r0 + v0) + y) + 3.33333333333334091986e-1 * s;
        double u = x + r;
        if (big) {
            double v = odd ? -1 : 1;
            double t = v - 2 * (x - (u * u / (u + v) - r));
            return neg ? -t : t;
        }
        if (!odd) {
            return u;
        }
        double h = head(u);
        double v = r - (h - x);
        double a = -1 / u;
        double t = head(a);
        return t + a * ((1 + t * h) + t * v);
    }

    // The reduction is written out in each of the three, as in the TypeScript: it has three results.

    public static double sin(double x) {
        if (x < PIO4 && x > -PIO4) {
            return x < 1e-8 && x > -1e-8 ? x : kSin(x, 0);
        }
        double n = Math.floor(x * INV_PIO2 + 0.5);
        double ax = Math.abs(x);
        double r = x - n * PIO2_1;
        double w = n * PIO2_1T;
        double y0 = r - w;
        if (Math.abs(y0) * 65536 < ax) {
            double t = r;
            w = n * PIO2_2;
            r = t - w;
            w = n * PIO2_2T - ((t - r) - w);
            y0 = r - w;
            if (Math.abs(y0) * 562949953421312.0 < ax) {
                t = r;
                w = n * PIO2_3;
                r = t - w;
                w = n * PIO2_3T - ((t - r) - w);
                y0 = r - w;
            }
        }
        double y1 = (r - y0) - w;
        long q = (long) n & 3;
        double v = (q & 1) == 0 ? kSin(y0, y1) : kCos(y0, y1);
        return (q & 2) == 0 ? v : -v;
    }

    public static double cos(double x) {
        if (x < PIO4 && x > -PIO4) {
            return kCos(x, 0);
        }
        double n = Math.floor(x * INV_PIO2 + 0.5);
        double ax = Math.abs(x);
        double r = x - n * PIO2_1;
        double w = n * PIO2_1T;
        double y0 = r - w;
        if (Math.abs(y0) * 65536 < ax) {
            double t = r;
            w = n * PIO2_2;
            r = t - w;
            w = n * PIO2_2T - ((t - r) - w);
            y0 = r - w;
            if (Math.abs(y0) * 562949953421312.0 < ax) {
                t = r;
                w = n * PIO2_3;
                r = t - w;
                w = n * PIO2_3T - ((t - r) - w);
                y0 = r - w;
            }
        }
        double y1 = (r - y0) - w;
        long q = (long) n & 3;
        double v = (q & 1) == 0 ? kCos(y0, y1) : kSin(y0, y1);
        return q == 1 || q == 2 ? -v : v;
    }

    public static double tan(double x) {
        if (x < PIO4 && x > -PIO4) {
            return x < 1e-8 && x > -1e-8 ? x : kTan(x, 0, false);
        }
        double n = Math.floor(x * INV_PIO2 + 0.5);
        double ax = Math.abs(x);
        double r = x - n * PIO2_1;
        double w = n * PIO2_1T;
        double y0 = r - w;
        if (Math.abs(y0) * 65536 < ax) {
            double t = r;
            w = n * PIO2_2;
            r = t - w;
            w = n * PIO2_2T - ((t - r) - w);
            y0 = r - w;
            if (Math.abs(y0) * 562949953421312.0 < ax) {
                t = r;
                w = n * PIO2_3;
                r = t - w;
                w = n * PIO2_3T - ((t - r) - w);
                y0 = r - w;
            }
        }
        double y1 = (r - y0) - w;
        long q = (long) n & 3;
        return kTan(y0, y1, (q & 1) == 1);
    }

    private static double ratio(double z) {
        double p = z * (1.66666666666666657415e-1 + z * (-3.25565818622400915405e-1 + z * (2.01212532134862925881e-1
            + z * (-4.00555345006794114027e-2 + z * (7.91534994289814532176e-4 + z * 3.47933107596021167570e-5)))));
        double q = 1 + z * (-2.40339491173441421878 + z * (2.02094576023350569471 + z * (-6.88283971605453293030e-1
            + z * 7.70381505559019352791e-2)));
        return p / q;
    }

    public static double asin(double x) {
        double ax = Math.abs(x);
        if (ax < 0.5) {
            return ax < 1e-8 ? x : x + x * ratio(x * x);
        }
        if (ax >= 1) {
            return ax == 1 ? x * PIO2_HI : Double.NaN;
        }
        double t = (1 - ax) * 0.5;
        double r = ratio(t);
        double s = Math.sqrt(t);
        double v;
        if (ax >= 0.975) {
            v = PIO2_HI - (2 * (s + s * r) - PIO2_LO);
        } else {
            double w = head(s);
            double c = (t - w * w) / (s + w);
            v = PIO4 - ((2 * s * r - (PIO2_LO - 2 * c)) - (PIO4 - 2 * w));
        }
        return x > 0 ? v : -v;
    }

    public static double acos(double x) {
        if (x < 0.5 && x > -0.5) {
            return PIO2_HI - (x - (PIO2_LO - x * ratio(x * x)));
        }
        if (x <= -0.5) {
            if (x <= -1) {
                return x == -1 ? PI : Double.NaN;
            }
            double z = (1 + x) * 0.5;
            double s = Math.sqrt(z);
            return PI - 2 * (s + (ratio(z) * s - PIO2_LO));
        }
        if (x >= 1) {
            return x == 1 ? 0 : Double.NaN;
        }
        double z = (1 - x) * 0.5;
        double s = Math.sqrt(z);
        double d = head(s);
        double c = (z - d * d) / (s + d);
        return 2 * (d + (ratio(z) * s + c));
    }

    /** For x >= 0. */
    private static double atanPos(double x) {
        double hi = 0;
        double lo = 0;
        boolean direct = false;
        if (x < 0.4375) {
            if (x < 1e-8) {
                return x;
            }
            direct = true;
        } else if (x < 0.6875) {
            hi = 4.63647609000806093515e-1;
            lo = 2.26987774529616870924e-17;
            x = (2 * x - 1) / (2 + x);
        } else if (x < 1.1875) {
            hi = PIO4;
            lo = PIO4_LO;
            x = (x - 1) / (x + 1);
        } else if (x < 2.4375) {
            hi = 9.82793723247329054082e-1;
            lo = 1.39033110312309984516e-17;
            x = (x - 1.5) / (1 + 1.5 * x);
        } else if (x < 73786976294838206464.0) {
            hi = PIO2_HI;
            lo = PIO2_LO;
            x = -1 / x;
        } else {
            return PIO2_HI;
        }
        double z = x * x;
        double w = z * z;
        double s1 = z * (3.33333333333329318027e-1 + w * (1.42857142725034663711e-1 + w * (9.09088713343650656196e-2
            + w * (6.66107313738753120669e-2 + w * (4.97687799461593236017e-2 + w * 1.62858201153657823623e-2)))));
        double s2 = w * (-1.99999999998764832476e-1 + w * (-1.11111104054623557880e-1 + w * (-7.69187620504482999495e-2
            + w * (-5.83357013379057348645e-2 + w * -3.65315727442169155270e-2))));
        return direct ? x - x * (s1 + s2) : hi - ((x * (s1 + s2) - lo) - x);
    }

    public static double atan2(double y, double x) {
        if (Double.isNaN(x) || Double.isNaN(y)) {
            return Double.NaN;
        }
        boolean left = x < 0 || (x == 0 && 1 / x < 0);
        if (y == 0) {
            return left ? (1 / y < 0 ? -PI : PI) : y;
        }
        double ay = Math.abs(y);
        double ax = Math.abs(x);
        double z = ax == 0 ? PIO2_HI : atanPos(ay / ax);
        double v = left && ax != 0 ? PI - (z - PI_LO) : z;
        return y < 0 ? -v : v;
    }

    /**
     * No overflow guard: lengths here are astronomical units or kilometres. Pass {@code z = 0} for two sides.
     */
    public static double hypot(double x, double y, double z) {
        return Math.sqrt(x * x + y * y + z * z);
    }
}
