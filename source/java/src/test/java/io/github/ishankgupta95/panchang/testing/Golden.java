package io.github.ishankgupta95.panchang.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.internal.json.Json;
import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import java.util.List;
import java.util.Map;

/** Access to a golden that must have the asked shape: anything else ends the test. */
public record Golden(Object value) {
    /** A file under {@code testdata/goldens/}. */
    public static Golden read(String path) {
        return new Golden(Json.parse(TestData.read("goldens/" + path)));
    }

    /** A file under {@code testdata/reference/}, which has the published values. */
    public static Golden reference(String name) {
        return new Golden(Json.parse(TestData.read("reference/" + name + ".json")));
    }

    public Golden get(String key) {
        Map<?, ?> map = (Map<?, ?>) value;
        if (!map.containsKey(key)) {
            throw new IllegalArgumentException("no key " + key);
        }
        return new Golden(map.get(key));
    }

    /** That a result has this JSON: the same keys in the same order, and the same numbers. */
    public void check(Object result, String what) {
        assertEquals(JsonValues.compact(value), JsonValues.compact(result), what);
    }

    public double num() {
        return (Double) value;
    }

    /** A number that is a whole one. */
    public long whole() {
        double x = num();
        if (x != Math.floor(x) || Math.abs(x) > 9007199254740991.0) {
            throw new IllegalArgumentException("not whole: " + x);
        }
        return (long) x;
    }

    /** A double written as its 64 bits in hexadecimal. */
    public double bits() {
        return Double.longBitsToDouble(Long.parseUnsignedLong(str(), 16));
    }

    public String str() {
        return (String) value;
    }

    public List<Golden> items() {
        return ((List<?>) value).stream().map(Golden::new).toList();
    }

    /** A list of numbers. */
    public double[] nums() {
        return ((List<?>) value).stream().mapToDouble(Double.class::cast).toArray();
    }

    public List<String> keys() {
        return ((Map<?, ?>) value).keySet().stream().map(String.class::cast).toList();
    }
}
