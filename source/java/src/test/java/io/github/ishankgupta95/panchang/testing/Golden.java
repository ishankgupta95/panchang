package io.github.ishankgupta95.panchang.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.ishankgupta95.panchang.internal.json.Json;
import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.StringEnum;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Access to a golden that must have the asked shape: anything else ends the test. */
public record Golden(Object value) {
    /** A file under {@code testdata/goldens/}. */
    public static Golden read(String path) {
        return new Golden(Json.parse(TestData.read("goldens/" + path)));
    }

    /** Any other file under {@code testdata/}. */
    public static Golden testData(String path) {
        return new Golden(Json.parse(TestData.read(path)));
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

    public boolean isNull() {
        return value == null;
    }

    public boolean bool() {
        return (Boolean) value;
    }

    /** The member of an enum that has this text. */
    public <E extends Enum<E> & StringEnum> E member(Class<E> type) {
        return member(type, str());
    }

    public static <E extends Enum<E> & StringEnum> E member(Class<E> type, String text) {
        for (E member : type.getEnumConstants()) {
            if (member.value().equals(text)) {
                return member;
            }
        }
        throw new IllegalArgumentException("no member " + text);
    }

    /** {@code latitude} and {@code longitude} of an object, at sea level. */
    public GeoLocation place() {
        return new GeoLocation(get("latitude").num(), get("longitude").num(), null);
    }

    /** That a call gives {@code chart} of {@code {ok, chart}}, or fails with {@code code} of {@code {ok, code}}. */
    public void checkOutcome(Supplier<?> call, String what) {
        if (get("ok").bool()) {
            get("chart").check(call.get(), what);
        } else {
            PanchangException e = assertThrows(PanchangException.class, call::get, what);
            assertEquals(get("code").str(), e.code().value(), what);
        }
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
