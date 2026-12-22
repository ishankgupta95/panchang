package io.github.ishankgupta95.panchang.internal.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.internal.utils.Validation.Years;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.PanchangException;
import java.util.List;
import org.junit.jupiter.api.Test;

class ValidationTest {
    private static void check(Golden want, Runnable validate) {
        List<String> got = null;
        try {
            validate.run();
        } catch (PanchangException e) {
            got = List.of(e.code().value(), e.getMessage());
        }
        List<String> refused = want.value() == null ? null : List.of(
            want.items().get(0).str().replace("RangeError", "INVALID_INPUT"), want.items().get(1).str());
        assertEquals(refused, got);
    }

    @Test
    void badInputIsRefusedAsInTheTypeScript() {
        Golden golden = Golden.read("utils/edges-golden.json");
        for (Golden c : golden.get("locations").items()) {
            List<Golden> place = c.get("place").items();
            Double elevation = place.get(2).value() == null ? null : (Double) place.get(2).bits();
            GeoLocation location = new GeoLocation(place.get(0).bits(), place.get(1).bits(), elevation);
            check(c.get("refused"), () -> Validation.validateLocation(location));
        }
        for (Golden c : golden.get("dates").items()) {
            long ms = (long) c.get("ms").num();
            check(c.get("supported"), () -> Validation.validateDate(ms, Years.SUPPORTED));
            check(c.get("any"), () -> Validation.validateDate(ms, Years.ANY));
        }
        for (Golden c : golden.get("yearWindows").items()) {
            check(c.get("refused"), () -> Validation.validateLocalYearWindow(
                (int) c.get("year").whole(), c.get("start").whole(), c.get("end").whole()));
        }
        for (Golden c : golden.get("indices").items()) {
            int value = (int) c.get("value").whole();
            check(c.get("nakshatra"), () -> Validation.assertNakshatraIndex(value, "nakshatra index"));
            check(c.get("vara"), () -> Validation.assertVaraIndex(value, "vara index"));
            check(c.get("tithi"), () -> Validation.assertTithiIndex(value, "the tithi"));
        }
    }
}
