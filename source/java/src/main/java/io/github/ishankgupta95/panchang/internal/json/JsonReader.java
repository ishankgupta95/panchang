package io.github.ishankgupta95.panchang.internal.json;

import io.github.ishankgupta95.panchang.internal.jsnum.JsDate;
import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.types.PanchangException;
import io.github.ishankgupta95.panchang.types.PanchangException.PanchangErrorCode;
import io.github.ishankgupta95.panchang.types.StringEnum;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reading a table file into its types: what {@code JSON.parse} and a cast do in the TypeScript, but checked. This is a
 * value and where it is in the file; the place is only put into words for an error. No TypeScript counterpart.
 *
 * <p>What does not fit is {@code INVALID_INPUT}, with the place in the file: a missing field, another type, a fraction
 * where a whole number belongs, a text the type does not know. A key the type does not have is passed over, and a null
 * counts as missing.
 */
public final class JsonReader {
    private final Object value;
    private final JsonReader parent;
    /** The key or the index in the parent, and null for the file itself. */
    private final Object step;

    private JsonReader(Object value, JsonReader parent, Object step) {
        this.value = value;
        this.parent = parent;
        this.step = step;
    }

    /** The text of a file. */
    public static JsonReader of(String text) {
        if (text == null) {
            throw new PanchangException("Not JSON: null", PanchangErrorCode.INVALID_INPUT);
        }
        try {
            return new JsonReader(Json.parse(text), null, null);
        } catch (JsonException e) {
            throw new PanchangException("Not JSON: " + e.getMessage(), PanchangErrorCode.INVALID_INPUT);
        }
    }

    private String path() {
        if (parent == null) {
            return "the file";
        }
        if (step instanceof Integer) {
            return parent.path() + "[" + step + "]";
        }
        return parent.parent == null ? step.toString() : parent.path() + "." + step;
    }

    /** The error for a value that is not {@code wanted}. */
    public PanchangException fail(String wanted) {
        return new PanchangException(
            "Bad table file: " + path() + " must be " + wanted, PanchangErrorCode.INVALID_INPUT);
    }

    private Map<?, ?> object() {
        if (value instanceof Map<?, ?> map) {
            return map;
        }
        throw fail("an object");
    }

    /** A field, or null when it is missing or null. */
    public JsonReader optional(String key) {
        Object found = object().get(key);
        return found == null ? null : new JsonReader(found, this, key);
    }

    public JsonReader field(String key) {
        JsonReader found = optional(key);
        if (found == null) {
            throw new JsonReader(null, this, key).fail("there");
        }
        return found;
    }

    public boolean isList() {
        return value instanceof List;
    }

    public String text() {
        if (value instanceof String text) {
            return text;
        }
        throw fail("a text");
    }

    public double number() {
        // JSON can say 1e999, which is an infinity in JavaScript too.
        if (value instanceof Double x && Double.isFinite(x)) {
            return x;
        }
        throw fail("a number");
    }

    public int whole() {
        if (value instanceof Double x && (int) (double) x == x) {
            return (int) (double) x;
        }
        throw fail("a whole number");
    }

    /** An instant as milliseconds, which JavaScript's {@code Date} must be able to hold. */
    public long instant() {
        if (value instanceof Double x && (long) (double) x == x && JsNum.isDate((long) (double) x)) {
            return (long) (double) x;
        }
        throw fail("an instant in whole milliseconds");
    }

    public boolean bool() {
        if (value instanceof Boolean bool) {
            return bool;
        }
        throw fail("true or false");
    }

    /** The member of an enum with this text. */
    public <E extends Enum<E> & StringEnum> E member(Class<E> type) {
        for (E member : type.getEnumConstants()) {
            if (member.value().equals(value)) {
                return member;
            }
        }
        throw fail("one of "
            + Arrays.stream(type.getEnumConstants()).map(StringEnum::value).collect(Collectors.joining(", ")));
    }

    /** A calendar date as {@code YYYY-MM-DD}. */
    public String date() {
        if (value instanceof String text && isDateKey(text)) {
            return text;
        }
        throw fail("a date as YYYY-MM-DD");
    }

    public <T> List<T> list(Function<JsonReader, T> read) {
        if (!(value instanceof List<?> items)) {
            throw fail("a list");
        }
        List<T> out = new ArrayList<>(items.size());
        for (Object item : items) {
            out.add(read.apply(new JsonReader(item, this, out.size())));
        }
        return out;
    }

    /** Every key of an object with its value. */
    public void entries(BiConsumer<String, JsonReader> read) {
        object().forEach((key, item) -> read.accept((String) key, new JsonReader(item, this, key)));
    }

    static boolean isDateKey(String text) {
        if (text.length() != 10) {
            return false;
        }
        for (int i = 0; i < 10; i++) {
            char c = text.charAt(i);
            if (i == 4 || i == 7 ? c != '-' : c < '0' || c > '9') {
                return false;
            }
        }
        int year = Integer.parseInt(text.substring(0, 4));
        int month = Integer.parseInt(text.substring(5, 7));
        int day = Integer.parseInt(text.substring(8, 10));
        // A day the month does not have runs over into the next one.
        JsDate.Fields fields = JsDate.fields(JsDate.utcMs(year, month - 1, day));
        return fields.fullYear() == year && fields.month() == month - 1 && fields.date() == day;
    }
}
