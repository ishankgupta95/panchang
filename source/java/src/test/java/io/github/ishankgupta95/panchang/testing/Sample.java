package io.github.ishankgupta95.panchang.testing;

import io.github.ishankgupta95.panchang.types.OmittedWhenNull;
import java.lang.reflect.Constructor;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A record of any type, filled in: what the tests write as JSON to see its keys. */
public final class Sample {
    private final boolean omitted;

    /**
     * How to fill the records.
     *
     * @param omitted whether the components that are left out of the JSON when null are null
     */
    public Sample(boolean omitted) {
        this.omitted = omitted;
    }

    public <T extends Record> T of(Class<T> type) {
        RecordComponent[] components = type.getRecordComponents();
        Class<?>[] types = new Class<?>[components.length];
        Object[] values = new Object[components.length];
        for (int i = 0; i < components.length; i++) {
            types[i] = components[i].getType();
            boolean skip = omitted && components[i].isAnnotationPresent(OmittedWhenNull.class);
            values[i] = skip ? null : value(types[i], components[i].getGenericType());
        }
        try {
            Constructor<T> constructor = type.getDeclaredConstructor(types);
            return constructor.newInstance(values);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(type + " cannot be made", e);
        }
    }

    private Object value(Class<?> type, Type generic) {
        if (type == int.class || type == Integer.class) {
            return 0;
        } else if (type == double.class || type == Double.class) {
            return 0.0;
        } else if (type == boolean.class || type == Boolean.class) {
            return false;
        } else if (type == String.class) {
            return "";
        } else if (type == Instant.class) {
            return Instant.EPOCH;
        } else if (type.isEnum()) {
            return type.getEnumConstants()[0];
        } else if (type == List.class) {
            return List.of();
        } else if (type == Map.class) {
            Map<Object, Object> map = new LinkedHashMap<>();
            Type[] arguments = ((ParameterizedType) generic).getActualTypeArguments();
            if (arguments[0] == Integer.class) {
                return map;
            }
            for (Object key : ((Class<?>) arguments[0]).getEnumConstants()) {
                map.put(key, null);
            }
            return map;
        } else if (type.isRecord()) {
            return of(type.asSubclass(Record.class));
        } else if (type.isSealed()) {
            return of(type.getPermittedSubclasses()[0].asSubclass(Record.class));
        }
        throw new IllegalArgumentException("no sample of " + type);
    }
}
