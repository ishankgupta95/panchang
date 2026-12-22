package io.github.ishankgupta95.panchang.internal.utils;

import java.util.ArrayList;
import java.util.List;

public final class Slots {
    private Slots() {
    }

    /** Makes one slot from its place in the row and its two ends. */
    @FunctionalInterface
    public interface MakeSlot<T> {
        T make(int index, long startMs, long endMs);
    }

    /** The final slot's end anchors to {@code referenceMs + durationMs}, leaving no float gap. */
    public static <T> List<T> buildEqualSlots(long referenceMs, double durationMs, int count, MakeSlot<T> make) {
        double slotMs = durationMs / count;
        List<T> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double startMs = referenceMs + i * slotMs;
            double endMs = i == count - 1 ? referenceMs + durationMs : referenceMs + (i + 1) * slotMs;
            // `new Date` cuts a fraction off.
            out.add(make.make(i, (long) startMs, (long) endMs));
        }
        return out;
    }

    /** First daytime Choghadiya/Hora slot by weekday: the weekday's lord, in Chaldean order. */
    public static final List<Integer> VARA_CHALDEAN_START = List.of(0, 3, 6, 2, 5, 1, 4);
}
