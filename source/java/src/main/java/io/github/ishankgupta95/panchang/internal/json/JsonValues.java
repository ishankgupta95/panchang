package io.github.ishankgupta95.panchang.internal.json;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;
import io.github.ishankgupta95.panchang.types.Elements.GandaMulaInfo;
import io.github.ishankgupta95.panchang.types.Elements.PanchakaInfo;
import io.github.ishankgupta95.panchang.types.JsonName;
import io.github.ishankgupta95.panchang.types.OmittedWhenNull;
import io.github.ishankgupta95.panchang.types.StringEnum;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * The JSON of a result. A record's keys are its components in the order they are declared, which is the order of the
 * object the TypeScript returns. No TypeScript counterpart.
 */
public final class JsonValues {
    private JsonValues() {
    }

    public static String compact(Object value) {
        JsonWriter out = JsonWriter.compact();
        write(out, value);
        return out.finish();
    }

    /** With an indent of two spaces. */
    public static String indented(Object value) {
        JsonWriter out = JsonWriter.indented();
        write(out, value);
        return out.finish();
    }

    public static void write(JsonWriter out, Object value) {
        if (value == null) {
            out.nullValue();
        } else if (value instanceof String text) {
            out.string(text);
        } else if (value instanceof Integer number) {
            out.number(number);
        } else if (value instanceof Long number) {
            // Exact up to 2^53, far past any instant.
            out.number(number);
        } else if (value instanceof Double number) {
            out.number(number);
        } else if (value instanceof Boolean bool) {
            out.bool(bool);
        } else if (value instanceof Instant instant) {
            out.string(JsNum.isoString(instant.toEpochMilli()));
        } else if (value instanceof StringEnum member) {
            out.string(member.value());
        } else if (value instanceof List<?> list) {
            out.beginArray();
            for (Object item : list) {
                write(out, item);
            }
            out.endArray();
        } else if (value instanceof Map<?, ?> map) {
            out.beginObject();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                out.key(entry.getKey() instanceof StringEnum member ? member.value() : entry.getKey().toString());
                write(out, entry.getValue());
            }
            out.endObject();
        } else if (value instanceof Record result) {
            record(out, result);
        } else {
            throw new IllegalArgumentException("no JSON for " + value.getClass());
        }
    }

    private static void record(JsonWriter out, Record result) {
        out.beginObject();
        // Which of the two records it is says this in Java, and a key does in the TypeScript.
        if (result instanceof PanchakaInfo panchaka) {
            out.key("active");
            out.bool(panchaka.active());
        } else if (result instanceof GandaMulaInfo gandaMula) {
            out.key("active");
            out.bool(gandaMula.active());
        }
        if (!RecordWriters.write(out, result)) {
            foreign(out, result);
        }
        out.endObject();
    }

    /** A record that is not the library's. */
    private static void foreign(JsonWriter out, Record result) {
        RecordComponent[] components = result.getClass().getRecordComponents();
        if (components == null) {
            // Android's build keeps a record but not what its components are.
            throw new UnsupportedOperationException("no JSON on Android for " + result.getClass());
        }
        for (RecordComponent component : components) {
            Object value = read(component, result);
            if (value != null || !component.isAnnotationPresent(OmittedWhenNull.class)) {
                JsonName name = component.getAnnotation(JsonName.class);
                out.key(name == null ? component.getName() : name.value());
                write(out, value);
            }
        }
    }

    private static Object read(RecordComponent component, Record result) {
        try {
            return component.getAccessor().invoke(result);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("cannot read " + component, e);
        }
    }
}
