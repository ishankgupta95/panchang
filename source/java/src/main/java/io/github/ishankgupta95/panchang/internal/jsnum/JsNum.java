package io.github.ishankgupta95.panchang.internal.jsnum;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * JavaScript's number semantics, where Java's own differ. No TypeScript counterpart: there these are the language.
 *
 * <p>{@code x % y} is not here: on {@code double} it is JavaScript's, sign of zero included, and the test holds it to
 * that.
 */
public final class JsNum {
    /** What {@link #timeClip} gives for an invalid date. */
    public static final long INVALID_DATE = Long.MIN_VALUE;

    private JsNum() {
    }

    /**
     * {@code Math.round} of JavaScript: a tie goes towards positive infinity, also below zero. The sign is the
     * argument's, so -0.2 gives -0, where Java's {@code Math.round} returns a {@code long} and has no -0.
     */
    public static double round(double x) {
        double f = Math.floor(x);
        return x - f < 0.5 ? f : Math.copySign(f + 1, x);
    }

    /**
     * {@code String(x)}: the shortest digits that read back as {@code x}, as a plain decimal from 1e-6 up to 1e21 and
     * with an exponent outside.
     */
    public static String toText(double x) {
        if (Double.isNaN(x)) {
            return "NaN";
        }
        if (x == 0) {
            return "0";
        }
        StringBuilder out = new StringBuilder(25);
        if (x < 0) {
            out.append('-');
        }
        if (Double.isInfinite(x)) {
            return out.append("Infinity").toString();
        }
        ShortestDecimal shortest = ShortestDecimal.of(Math.abs(x));
        String digits = Long.toString(shortest.digits);
        int count = digits.length();
        // The value is 0.digits * 10^point.
        int point = count + shortest.exponent;
        if (count <= point && point <= 21) {
            out.append(digits).append("0".repeat(point - count));
        } else if (0 < point && point <= 21) {
            out.append(digits, 0, point).append('.').append(digits, point, count);
        } else if (-6 < point && point <= 0) {
            out.append("0.").append("0".repeat(-point)).append(digits);
        } else {
            out.append(digits.charAt(0));
            if (count > 1) {
                out.append('.').append(digits, 1, count);
            }
            out.append(point > 0 ? "e+" : "e").append(point - 1);
        }
        return out.toString();
    }

    /**
     * {@code x.toFixed(digits)}: the exact value of {@code x} rounded to {@code digits} places, an exact tie going to
     * the larger magnitude. From 1e21 up it is {@code String(x)}.
     */
    public static String toFixed(double x, int digits) {
        if (Double.isNaN(x) || Math.abs(x) >= 1e21) {
            return toText(x);
        }
        // The constructor is exact; BigDecimal.valueOf goes through Double.toString.
        String text = new BigDecimal(Math.abs(x)).setScale(digits, RoundingMode.HALF_UP).toPlainString();
        return x < 0 ? "-" + text : text;
    }

    /**
     * {@code new Date(t).getTime()}: a fraction is cut off towards zero. NaN and anything past 8.64e15 ms from 1970 is
     * {@link #INVALID_DATE}, where {@code (long) t} would be a valid instant.
     */
    public static long timeClip(double t) {
        return Math.abs(t) <= 8.64e15 ? (long) t : INVALID_DATE;
    }

    /** Whether a {@code Date} holds the instant. In the TypeScript arithmetic on one it does not hold is NaN. */
    public static boolean isDate(long ms) {
        return timeClip(ms) != INVALID_DATE;
    }

    /**
     * {@code new Date(ms).toISOString()}, for a valid instant. A year outside 0 to 9999 has a sign and six digits.
     */
    public static String isoString(long ms) {
        JsDate.Fields t = JsDate.fields(ms);
        long year = t.fullYear();
        StringBuilder out = new StringBuilder(27);
        if (0 <= year && year <= 9999) {
            padded(out, year, 4);
        } else {
            padded(out.append(year < 0 ? '-' : '+'), Math.abs(year), 6);
        }
        padded(out.append('-'), t.month() + 1, 2);
        padded(out.append('-'), t.date(), 2);
        padded(out.append('T'), t.hours(), 2);
        padded(out.append(':'), t.minutes(), 2);
        padded(out.append(':'), t.seconds(), 2);
        padded(out.append('.'), t.milliseconds(), 3);
        return out.append('Z').toString();
    }

    private static void padded(StringBuilder out, long value, int width) {
        String digits = Long.toString(value);
        out.append("0".repeat(width - digits.length())).append(digits);
    }
}
