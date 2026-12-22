package io.github.ishankgupta95.panchang.internal.astronomy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.testing.Uniform;
import java.util.List;
import org.junit.jupiter.api.Test;

class TrigTest {
    @Test
    void bitIdenticalToTypeScript() {
        List<Golden> ranges = Golden.read("astronomy/trig-golden.json").get("ranges").items();
        assertEquals(5, ranges.size());
        for (Golden sweep : ranges) {
            assertEquals(2_000_000, sweep.get("samples").num());
            Uniform uniform = new Uniform(sweep.get("seed").num(), sweep.get("range").num());
            Digest digest = new Digest();
            for (int i = 0; i < 2_000_000; i++) {
                double x = uniform.next();
                digest.push(Trig.sin(x));
                digest.push(Trig.cos(x));
            }
            assertEquals(sweep.get("sha256").str(), digest.hex(), sweep.get("name").str());
        }
    }

    @Test
    void goldenCases() {
        List<Golden> cases = Golden.read("astronomy/trig-golden.json").get("cases").items();
        assertTrue(cases.size() > 200);
        for (Golden c : cases) {
            double x = c.get("x").num();
            assertEquals(c.get("sin").num(), Trig.sin(x), "sin " + x);
            assertEquals(c.get("cos").num(), Trig.cos(x), "cos " + x);
        }
    }

    @Test
    void specialArguments() {
        for (double x : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertEquals(Double.NaN, Trig.sin(x));
            assertEquals(Double.NaN, Trig.cos(x));
        }
        // Math.sin(-0) is -0, but this function gives +0, in the TypeScript too.
        assertEquals(0.0, Trig.sin(-0.0));
        assertEquals(1.0, Trig.cos(-0.0));
    }
}
