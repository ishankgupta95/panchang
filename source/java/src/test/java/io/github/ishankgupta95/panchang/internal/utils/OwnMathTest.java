package io.github.ishankgupta95.panchang.internal.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.testing.Uniform;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;
import org.junit.jupiter.api.Test;

class OwnMathTest {
    private static final Map<String, DoubleBinaryOperator> FUNCTIONS = Map.ofEntries(
        Map.entry("sin:7", (a, b) -> OwnMath.sin(a)),
        Map.entry("sin:1e6", (a, b) -> OwnMath.sin(a)),
        Map.entry("cos:7", (a, b) -> OwnMath.cos(a)),
        Map.entry("cos:1e6", (a, b) -> OwnMath.cos(a)),
        Map.entry("tan:7", (a, b) -> OwnMath.tan(a)),
        Map.entry("tan:1e6", (a, b) -> OwnMath.tan(a)),
        Map.entry("asin:1", (a, b) -> OwnMath.asin(a)),
        Map.entry("acos:1", (a, b) -> OwnMath.acos(a)),
        Map.entry("atan2:1", OwnMath::atan2),
        Map.entry("atan2:4e5", OwnMath::atan2),
        Map.entry("hypot:4e5", (a, b) -> OwnMath.hypot(a, b, a - b)));

    /** Accuracy is the TypeScript side's to prove (tests/unit/math.test.ts): equal bits, equal accuracy. */
    @Test
    void bitIdenticalToTypeScript() {
        Golden golden = Golden.read("utils/utils-golden.json");
        int samples = (int) golden.get("mathSamples").num();
        assertEquals(FUNCTIONS.size(), golden.get("math").keys().size());
        for (String name : golden.get("math").keys()) {
            DoubleBinaryOperator f = FUNCTIONS.get(name);
            assertNotNull(f, name);
            Golden sweep = golden.get("math").get(name);
            Uniform uniform = new Uniform(sweep.get("seed").num(), sweep.get("range").num());
            Digest digest = new Digest();
            double previous = 0.5;
            for (int i = 0; i < samples; i++) {
                double x = uniform.next();
                digest.push(f.applyAsDouble(x, previous));
                previous = x;
            }
            assertEquals(sweep.get("sha256").str(), digest.hex(), name);
        }
    }

    /** {@code assertEquals} compares doubles by their bits, so these see the sign of zero. */
    @Test
    void edgeCasesFollowEcmaScript() {
        assertEquals(-0.0, OwnMath.sin(-0.0));
        assertEquals(-0.0, OwnMath.tan(-0.0));
        assertEquals(-0.0, OwnMath.asin(-0.0));
        assertEquals(1.0, OwnMath.cos(0));
        assertEquals(Math.PI / 2, OwnMath.asin(1));
        assertEquals(-Math.PI / 2, OwnMath.asin(-1));
        assertEquals(0.0, OwnMath.acos(1));
        assertEquals(Math.PI, OwnMath.acos(-1));
        assertEquals(0.0, OwnMath.atan2(0.0, 1));
        assertEquals(-0.0, OwnMath.atan2(-0.0, 1));
        assertEquals(Math.PI, OwnMath.atan2(0.0, -1));
        assertEquals(-Math.PI, OwnMath.atan2(-0.0, -1));
        assertEquals(Math.PI, OwnMath.atan2(0.0, -0.0));
        assertEquals(Math.PI / 2, OwnMath.atan2(1, 0.0));
        assertEquals(-Math.PI / 2, OwnMath.atan2(-1, -0.0));

        assertEquals(Double.NaN, OwnMath.sin(Double.NaN));
        assertEquals(Double.NaN, OwnMath.cos(Double.NaN));
        assertEquals(Double.NaN, OwnMath.tan(Double.NaN));
        assertEquals(Double.NaN, OwnMath.asin(Double.NaN));
        assertEquals(Double.NaN, OwnMath.acos(Double.NaN));
        assertEquals(Double.NaN, OwnMath.atan2(Double.NaN, 1));
        assertEquals(Double.NaN, OwnMath.atan2(1, Double.NaN));
        assertEquals(Double.NaN, OwnMath.asin(1.0000001));
        assertEquals(Double.NaN, OwnMath.acos(-2));
        assertEquals(Double.NaN, OwnMath.sin(Double.POSITIVE_INFINITY));
    }
}
