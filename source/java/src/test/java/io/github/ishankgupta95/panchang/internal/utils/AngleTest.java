package io.github.ishankgupta95.panchang.internal.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.testing.Uniform;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class AngleTest {
    private static final Map<String, DoubleUnaryOperator> FUNCTIONS =
        Map.of("normalize360", Angle::normalize360, "degToRad", Angle::degToRad, "radToDeg", Angle::radToDeg);

    /** {@code assertEquals} compares doubles by their bits, with one NaN for all. */
    @Test
    void anglesAreTheBitsOfTheTypeScript() {
        Golden golden = Golden.read("utils/edges-golden.json");
        int samples = (int) golden.get("angleSamples").whole();
        FUNCTIONS.forEach((name, f) -> {
            for (Golden c : golden.get("angles").items()) {
                double x = c.get("x").bits();
                assertEquals(c.get(name).bits(), f.applyAsDouble(x), () -> name + " of " + x);
            }
            Golden sweep = golden.get("angleSweeps").get(name);
            Uniform uniform = new Uniform(sweep.get("seed").num(), sweep.get("range").num());
            Digest digest = new Digest();
            for (int i = 0; i < samples; i++) {
                digest.push(f.applyAsDouble(uniform.next()));
            }
            assertEquals(sweep.get("sha256").str(), digest.hex(), name);
        });
    }
}
