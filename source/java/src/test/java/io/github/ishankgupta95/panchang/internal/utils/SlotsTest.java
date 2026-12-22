package io.github.ishankgupta95.panchang.internal.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.testing.Golden;
import java.util.List;
import org.junit.jupiter.api.Test;

class SlotsTest {
    @Test
    void slotsAreThoseOfTheTypeScript() {
        Golden golden = Golden.read("utils/utils-golden.json");
        List<Golden> cases = golden.get("slots").items();
        assertEquals(20, cases.size());
        for (Golden c : cases) {
            var got = Slots.buildEqualSlots(c.get("refMs").whole(), c.get("durationMs").num(),
                (int) c.get("count").whole(), (i, start, end) -> List.of((long) i, start, end));
            var want = c.get("bounds").items().stream()
                .map(b -> b.items().stream().map(Golden::whole).toList())
                .toList();
            assertEquals(want, got);
        }
        for (Golden c : Golden.read("utils/edges-golden.json").get("anchoredSlots").items()) {
            assertEquals(c.get("ends").items().stream().map(Golden::whole).toList(),
                Slots.buildEqualSlots(c.get("refMs").whole(), c.get("durationMs").num(),
                    (int) c.get("count").whole(), (i, start, end) -> end));
        }
        assertEquals(golden.get("varaChaldeanStart").items().stream().map(n -> (int) n.whole()).toList(),
            Slots.VARA_CHALDEAN_START);
    }
}
