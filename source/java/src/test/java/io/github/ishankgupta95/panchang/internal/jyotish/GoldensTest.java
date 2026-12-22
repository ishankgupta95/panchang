package io.github.ishankgupta95.panchang.internal.jyotish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Options.Language;
import io.github.ishankgupta95.panchang.types.PanchangException;
import java.util.List;
import org.junit.jupiter.api.Test;

class GoldensTest {
    private interface Balam {
        Object of(int janma, int transit, Language lang);
    }

    private static void check(String name, int count, Balam balam) {
        List<Golden> cases = Golden.read("jyotish/jyotish-golden.json").get(name).items();
        assertEquals(count, cases.size());
        for (Golden c : cases) {
            int janma = (int) c.get("janma").whole();
            int transit = (int) c.get("transit").whole();
            Language lang = c.get("lang").str().equals("hi") ? Language.HI : Language.EN;
            c.get("info").check(balam.of(janma, transit, lang), name + ": " + janma + ", " + transit);
        }
    }

    @Test
    void balamsAreThoseOfTheTypescriptForEveryInput() {
        check("chandraBalam", 288, ChandraBalam::computeChandraBalam);
        check("tarabala", 1458, Tarabala::computeTarabala);
    }

    @Test
    void anIndexOutOfRangeIsAnError() {
        for (int[] pair : new int[][] {{12, 0}, {-1, 0}, {0, 12}}) {
            assertThrows(PanchangException.class,
                () -> ChandraBalam.computeChandraBalam(pair[0], pair[1], Language.EN));
        }
        for (int[] pair : new int[][] {{27, 0}, {-1, 0}, {0, 27}}) {
            assertThrows(PanchangException.class, () -> Tarabala.computeTarabala(pair[0], pair[1], Language.EN));
        }
    }
}
