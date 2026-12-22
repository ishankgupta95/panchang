package io.github.ishankgupta95.panchang.internal.json;

import io.github.ishankgupta95.panchang.internal.jsnum.JsNum;

/**
 * {@code JSON.stringify}, compact or with an indent of two spaces. No TypeScript counterpart.
 *
 * <p>The caller names each value in turn, so what {@code JSON.stringify} decides from the object is the caller's here:
 * the order of the keys, and leaving out a key whose value is {@code undefined}. An object in JavaScript puts keys that
 * are whole numbers first, in rising order, wherever they were added.
 */
public final class JsonWriter {
    private final StringBuilder out = new StringBuilder();
    private final boolean indented;
    private int depth;
    /** Nothing has been written yet in the innermost list or object. */
    private boolean first = true;
    private boolean afterKey;

    private JsonWriter(boolean indented) {
        this.indented = indented;
    }

    public static JsonWriter compact() {
        return new JsonWriter(false);
    }

    public static JsonWriter indented() {
        return new JsonWriter(true);
    }

    public void beginObject() {
        begin('{');
    }

    public void endObject() {
        end('}');
    }

    public void beginArray() {
        begin('[');
    }

    public void endArray() {
        end(']');
    }

    public void key(String name) {
        separate();
        quote(name);
        out.append(indented ? ": " : ":");
        afterKey = true;
    }

    public void nullValue() {
        raw("null");
    }

    public void bool(boolean value) {
        raw(value ? "true" : "false");
    }

    /** -0 is written as 0, and NaN and the infinities as null. */
    public void number(double value) {
        if (Double.isFinite(value)) {
            raw(JsNum.toText(value));
        } else {
            nullValue();
        }
    }

    public void string(String value) {
        separate();
        quote(value);
    }

    public String finish() {
        if (depth != 0) {
            throw new IllegalStateException("a list or an object is still open");
        }
        return out.toString();
    }

    private void begin(char bracket) {
        separate();
        out.append(bracket);
        depth++;
        first = true;
    }

    private void end(char bracket) {
        depth--;
        // An empty one stays on its line.
        if (!first) {
            newLine();
        }
        out.append(bracket);
        first = false;
    }

    private void raw(String text) {
        separate();
        out.append(text);
    }

    /** The comma and the new line before an item or a key. The value after a key has neither. */
    private void separate() {
        if (!afterKey && depth > 0) {
            if (!first) {
                out.append(',');
            }
            newLine();
        }
        afterKey = false;
        first = false;
    }

    private void newLine() {
        if (indented) {
            out.append('\n').append("  ".repeat(depth));
        }
    }

    /** Only what JSON requires is escaped, and half of a surrogate pair, which no UTF-8 can hold. */
    private void quote(String text) {
        out.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    boolean pair = i + 1 < text.length() && Character.isSurrogatePair(c, text.charAt(i + 1));
                    if (pair) {
                        out.append(c).append(text.charAt(++i));
                    } else if (c < ' ' || Character.isSurrogate(c)) {
                        String hex = Integer.toHexString(c);
                        out.append("\\u").append("0".repeat(4 - hex.length())).append(hex);
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }
}
