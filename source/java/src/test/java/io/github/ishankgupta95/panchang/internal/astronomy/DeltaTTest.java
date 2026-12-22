package io.github.ishankgupta95.panchang.internal.astronomy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.testing.Accessors;
import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class DeltaTTest {
    private static final Golden GOLDEN = Golden.read("astronomy/deltat-golden.json");

    @Test
    void bitIdenticalToTypeScript() {
        Map<String, DoubleUnaryOperator> functions = Map.of(
            "deltaTSeconds", ms -> DeltaT.deltaTSeconds((long) ms),
            "ttDaysSinceJ2000", ms -> DeltaT.ttDaysSinceJ2000((long) ms),
            "terrestrialTimeJd", ms -> DeltaT.terrestrialTimeJd((long) ms),
            "julianCenturiesTt", ms -> DeltaT.julianCenturiesTt((long) ms));
        assertEquals(new TreeSet<>(GOLDEN.get("digests").keys()), new TreeSet<>(functions.keySet()));
        long seed = GOLDEN.get("seed").whole() ^ GOLDEN.get("measuredSeedXor").whole();
        double[] measured = Accessors.instants(seed, (int) GOLDEN.get("samples").whole(),
            GOLDEN.get("measuredMsLo").num(), GOLDEN.get("measuredMsHi").num());
        functions.forEach((name, f) -> {
            Digest digest = new Digest();
            for (double ms : measured) {
                digest.push(f.applyAsDouble(ms));
            }
            assertEquals(GOLDEN.get("digests").get(name).str(), digest.hex(), name);
        });
        same("caseInstants", "caseInstantValues", functions.get("deltaTSeconds"));
        same("caseInstants", "caseTtDays", functions.get("ttDaysSinceJ2000"));
        same("caseInstants", "caseTtJd", functions.get("terrestrialTimeJd"));
        same("caseInstants", "caseCenturies", functions.get("julianCenturiesTt"));
        same("boundInstants", "boundInstantValues", functions.get("deltaTSeconds"));
        same("boundYears", "boundYearValues", DeltaT::deltaTSecondsForYear);
        same("caseYears", "caseYearValues", DeltaT::deltaTSecondsForYear);
    }

    private static void same(String inputs, String values, DoubleUnaryOperator f) {
        double[] in = GOLDEN.get(inputs).nums();
        double[] want = GOLDEN.get(values).nums();
        assertTrue(in.length > 20 && in.length == want.length);
        for (int i = 0; i < in.length; i++) {
            assertEquals(want[i], f.applyAsDouble(in[i]), values + " " + i);
        }
    }

    /** The digests would not see an epoch that is a few seconds off. */
    @Test
    void stepsByOneAtEveryLeapSecond() {
        int steps = 0;
        for (int year = 1972; year <= 2026; year++) {
            for (int month : new int[] {0, 6}) {
                long ms = JsDate.utcMs(year, month, 1);
                double before = ms == JsDate.utcMs(1972, 0, 1) ? 32.184 + 9 : DeltaT.deltaTSeconds(ms - 1);
                double step = DeltaT.deltaTSeconds(ms) - before;
                assertTrue(step == 0 || Math.abs(step - 1) < 1e-9, year + " " + month);
                steps += step == 0 ? 0 : 1;
            }
        }
        assertEquals(28, steps);
        assertEquals(JsDate.utcMs(2000, 0, 1) + 43_200_000, DeltaT.J2000_MS);
    }
}
