package io.github.ishankgupta95.panchang.internal.astronomy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris.Memo;
import io.github.ishankgupta95.panchang.internal.astronomy.Ephemeris.Store;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class EphemerisTest {
    @Test
    void aMemoAnswersOnlyForTheExactKeyAndForgetsTheOldest() {
        Memo<Double> memo = new Memo<>(4);
        int[] calls = {0};
        DoubleUnaryOperator get = key -> memo.get(key, x -> {
            calls[0]++;
            return x * 2;
        });
        for (double key : new double[] {1, Math.nextUp(1.0), 3, 4, 1, 4}) {
            assertEquals(key * 2, get.applyAsDouble(key));
        }
        assertEquals(4, calls[0]);
        get.applyAsDouble(5);
        get.applyAsDouble(4);
        assertEquals(5, calls[0]);
        get.applyAsDouble(1);
        assertEquals(6, calls[0]);
        assertTrue(Double.isNaN(get.applyAsDouble(Double.NaN)) && Double.isNaN(get.applyAsDouble(Double.NaN)));
        assertEquals(8, calls[0]);
    }

    @Test
    void aStoreAnswersOnlyForTheExactKeyAndStaysWithinItsLimit() {
        Store<Long, Long> store = new Store<>(3);
        for (long key : new long[] {1, 2, 3, 2}) {
            assertEquals(key * 2, store.get(key, () -> key * 2));
        }
        assertEquals(4, store.get(2L, () -> fail("it is kept")));
        assertEquals(3, store.size());
        assertEquals(8, store.get(4L, () -> 8L));
        assertEquals(1, store.size());
        assertEquals(40, store.get(2L, () -> 40L));
    }
}
