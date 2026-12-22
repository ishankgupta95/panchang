package io.github.ishankgupta95.panchang.internal.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonTest {
    @Test
    void readsEveryKindOfValue() {
        Map<?, ?> json = (Map<?, ?>) Json.parse(" {\"a\": [1, -0, 2.5e-3, 1E+2], \"b\": null,"
            + " \"c\": {\"d\": true, \"e\": false}, \"a b\": \"x\\n\\u0905\\ud83d\\ude00\\/\"} ");
        // List.equals compares doubles by their bits, so this sees the sign of zero.
        assertEquals(List.of(1.0, -0.0, 0.0025, 100.0), json.get("a"));
        assertEquals(List.of("a", "b", "c", "a b"), List.copyOf(json.keySet()));
        // A null and a missing key are not the same.
        assertTrue(json.containsKey("b"));
        assertNull(json.get("b"));
        assertFalse(json.containsKey("z"));
        assertEquals("x\n\u0905\ud83d\ude00/", json.get("a b"));
        Map<?, ?> repeated = (Map<?, ?>) Json.parse("{\"a\":1,\"b\":2,\"a\":3}");
        assertEquals("[a, b]", repeated.keySet().toString());
        assertEquals(3.0, repeated.get("a"));
    }

    @Test
    void refusesWhatJsonParseRefuses() {
        for (String text : List.of("", "{", "[1,]", "{\"a\":1,}", "{a:1}", "01", "1.", ".5", "-", "1e", "+1", "NaN",
                "tru", "\"a", "\"\\x\"", "\"\\u12g4\"", "\"a\nb\"", "1 2", "[1 2]", "'a'")) {
            assertThrows(JsonException.class, () -> Json.parse(text), text);
        }
        assertThrows(JsonException.class, () -> Json.parse("[".repeat(100_000)));
    }
}
