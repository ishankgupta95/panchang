package io.github.ishankgupta95.panchang.internal.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.testing.Golden;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleToIntFunction;
import org.junit.jupiter.api.Test;

class ConstantsTest {
    private static List<Integer> numbers(Golden list) {
        return list.items().stream().map(n -> (int) n.whole()).toList();
    }

    @Test
    void everyConstantIsThatOfTheTypeScript() {
        Golden golden = Golden.read("utils/utils-golden.json");
        Map.of(
            "TITHI_SPAN", Constants.TITHI_SPAN,
            "NAKSHATRA_SPAN", Constants.NAKSHATRA_SPAN,
            "NAKSHATRA_PADA_SPAN", Constants.NAKSHATRA_PADA_SPAN,
            "YOGA_SPAN", Constants.YOGA_SPAN,
            "KARANA_SPAN", Constants.KARANA_SPAN,
            "RASHI_SPAN", Constants.RASHI_SPAN)
            .forEach((name, got) -> assertEquals(golden.get("constants").get(name).num(), got.doubleValue(), name));
        Map<String, DoubleToIntFunction> indexOf =
            Map.of("nakshatraOf", Constants::nakshatraOf, "rashiOf", Constants::rashiOf);
        indexOf.forEach((name, f) -> {
            for (Golden c : golden.get(name).items()) {
                double x = c.items().get(0).num();
                assertEquals(c.items().get(1).whole(), f.applyAsInt(x), () -> name + " of " + x);
            }
        });
        Map.of(
            "varjyamOffsets", Constants.VARJYAM_OFFSET_GHATIKAS,
            "rahuKalamSlots", Constants.RAHU_KALAM_SLOTS,
            "yamagandaSlots", Constants.YAMAGANDA_SLOTS,
            "gulikaSlots", Constants.GULIKA_SLOTS)
            .forEach((name, got) -> assertEquals(numbers(golden.get(name)), got, name));
        assertEquals(golden.get("anandadiTable").items().stream().map(ConstantsTest::numbers).toList(),
            Constants.ANANDADI_TABLE);
        assertEquals(golden.get("anandadiQuality").items().stream().map(Golden::str).toList(),
            Constants.ANANDADI_QUALITY.stream().map(q -> q.value()).toList());
        assertEquals(Map.of(18, 20), Constants.VARJYAM_SECOND_OFFSET_GHATIKAS);
    }
}
