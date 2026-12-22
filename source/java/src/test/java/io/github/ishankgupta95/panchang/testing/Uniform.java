package io.github.ishankgupta95.panchang.testing;

/** {@code uniform} of {@code parity/goldens.src.ts}: Numerical Recipes' {@code ranqd1} over {@code [-range, range)}. */
public final class Uniform {
    private int state;
    private final double range;

    public Uniform(double seed, double range) {
        this.state = (int) (long) seed;
        this.range = range;
    }

    /** The next whole number, before it is scaled. */
    public long draw() {
        state = state * 1664525 + 1013904223;
        return Integer.toUnsignedLong(state);
    }

    public double next() {
        return (draw() / 4294967296.0 * 2 - 1) * range;
    }
}
