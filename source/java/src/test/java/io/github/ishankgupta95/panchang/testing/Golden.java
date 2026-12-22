package io.github.ishankgupta95.panchang.testing;

import io.github.ishankgupta95.panchang.internal.json.Json;
import java.util.List;
import java.util.Map;

/** Access to a golden that must have the asked shape: anything else ends the test. */
public record Golden(Object value) {
    /** A file under {@code testdata/goldens/}. */
    public static Golden read(String path) {
        return new Golden(Json.parse(TestData.read("goldens/" + path)));
    }

    public Golden get(String key) {
        Map<?, ?> map = (Map<?, ?>) value;
        if (!map.containsKey(key)) {
            throw new IllegalArgumentException("no key " + key);
        }
        return new Golden(map.get(key));
    }

    public double num() {
        return (Double) value;
    }

    public String str() {
        return (String) value;
    }

    public List<Golden> items() {
        return ((List<?>) value).stream().map(Golden::new).toList();
    }

    public List<String> keys() {
        return ((Map<?, ?>) value).keySet().stream().map(String.class::cast).toList();
    }
}
