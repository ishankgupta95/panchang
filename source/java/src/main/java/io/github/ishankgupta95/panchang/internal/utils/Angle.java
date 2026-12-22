package io.github.ishankgupta95.panchang.internal.utils;

public final class Angle {
    private Angle() {
    }

    public static double normalize360(double degrees) {
        double r = degrees % 360;
        if (r < 0) {
            r += 360;
        }
        if (r >= 360) {
            r -= 360;
        }
        // -0 becomes 0, and NaN stays.
        return r == 0 ? 0 : r;
    }

    public static double degToRad(double degrees) {
        return degrees * (Math.PI / 180);
    }

    public static double radToDeg(double radians) {
        return radians * (180 / Math.PI);
    }
}
