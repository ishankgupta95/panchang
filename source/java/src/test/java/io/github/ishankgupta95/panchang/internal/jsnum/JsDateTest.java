package io.github.ishankgupta95.panchang.internal.jsnum;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.testing.Golden;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class JsDateTest {
    @Test
    void everyInstantIsAsInJavaScript() {
        var instants = Golden.read("types/jsdate-golden.json").get("instants").items();
        assertEquals(427, instants.size());
        for (Golden want : instants) {
            long ms = (long) want.get("ms").num();
            String iso = want.get("iso").str();
            assertEquals(iso, JsNum.isoString(ms));
            assertEquals(want.get("json").str(), JsonValues.compact(Instant.ofEpochMilli(ms)));
            assertEquals(want.get("utcFullYear").num(), JsDate.utcFullYear(ms), iso);
            assertEquals(want.get("utcDay").num(), JsDate.utcDay(ms), iso);
            // And back from the fields to the day.
            JsDate.Fields t = JsDate.fields(ms);
            assertEquals(ms - Math.floorMod(ms, 86_400_000L), JsDate.utcMs((int) t.fullYear(), t.month(), t.date()));
        }
    }

    @Test
    void dateUtcIsAsInJavaScript() {
        var cases = Golden.read("types/jsdate-golden.json").get("dateUtc").items();
        assertEquals(14, cases.size());
        for (Golden c : cases) {
            long got = JsDate.utc((int) c.get("year").num(), (int) c.get("month").num(), (int) c.get("day").num());
            assertEquals((long) c.get("ms").num(), got, c.toString());
        }
    }
}
