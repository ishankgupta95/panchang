package io.github.ishankgupta95.panchang.internal.json;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code JSON.parse} for the table files and the test data. No TypeScript counterpart.
 *
 * <p>A value is {@code null}, a {@code Boolean}, a {@code Double}, a {@code String}, a {@code List<Object>} or a
 * {@code Map<String, Object>} that keeps its keys in the order of the text. A key whose value is null is in the map, so
 * {@code containsKey} tells it from a missing one.
 */
public final class Json {
    /** Deeper nesting is refused, because it would overflow the stack. */
    private static final int MAX_DEPTH = 512;

    private final String text;
    private int at;
    private int depth;

    private Json(String text) {
        this.text = text;
    }

    public static Object parse(String text) {
        Json reader = new Json(text);
        reader.space();
        Object value = reader.value();
        reader.space();
        if (reader.at < text.length()) {
            throw reader.fail("text after the value");
        }
        return value;
    }

    private JsonException fail(String message) {
        return new JsonException(message, at);
    }

    /** The next character, or -1 at the end. */
    private int peek() {
        return at < text.length() ? text.charAt(at) : -1;
    }

    private boolean take(char c) {
        boolean found = peek() == c;
        if (found) {
            at++;
        }
        return found;
    }

    private void space() {
        while (peek() == ' ' || peek() == '\n' || peek() == '\r' || peek() == '\t') {
            at++;
        }
    }

    private Object value() {
        int c = peek();
        switch (c) {
            case '{':
            case '[':
                return nested(c == '{');
            case '"':
                return string();
            case 't':
                return word("true", Boolean.TRUE);
            case 'f':
                return word("false", Boolean.FALSE);
            case 'n':
                return word("null", null);
            default:
                if (c == '-' || isDigit(c)) {
                    return number();
                }
                throw fail("expected a value");
        }
    }

    private Object nested(boolean object) {
        if (depth == MAX_DEPTH) {
            throw fail("nested too deeply");
        }
        depth++;
        at++;
        space();
        Object value = object ? object() : array();
        depth--;
        return value;
    }

    private Object word(String word, Object value) {
        if (!text.startsWith(word, at)) {
            throw fail("expected a value");
        }
        at += word.length();
        return value;
    }

    private Map<String, Object> object() {
        Map<String, Object> entries = new LinkedHashMap<>();
        if (take('}')) {
            return Collections.unmodifiableMap(entries);
        }
        while (true) {
            if (peek() != '"') {
                throw fail("expected a key");
            }
            String key = string();
            space();
            if (!take(':')) {
                throw fail("expected a colon");
            }
            space();
            // A repeated key keeps its first place and takes the last value, as in JavaScript.
            entries.put(key, value());
            space();
            if (take('}')) {
                return Collections.unmodifiableMap(entries);
            }
            if (!take(',')) {
                throw fail("expected a comma or a closing brace");
            }
            space();
        }
    }

    private List<Object> array() {
        List<Object> items = new ArrayList<>();
        if (take(']')) {
            return Collections.unmodifiableList(items);
        }
        while (true) {
            items.add(value());
            space();
            if (take(']')) {
                return Collections.unmodifiableList(items);
            }
            if (!take(',')) {
                throw fail("expected a comma or a closing bracket");
            }
            space();
        }
    }

    private static boolean isDigit(int c) {
        return c >= '0' && c <= '9';
    }

    private boolean digits() {
        int start = at;
        while (isDigit(peek())) {
            at++;
        }
        return at > start;
    }

    private Double number() {
        int start = at;
        take('-');
        boolean whole = take('0') || digits();
        boolean fraction = !take('.') || digits();
        boolean exponent = true;
        if (take('e') || take('E')) {
            if (!take('+')) {
                take('-');
            }
            exponent = digits();
        }
        if (!(whole && fraction && exponent)) {
            throw fail("expected a digit");
        }
        return Double.valueOf(text.substring(start, at));
    }

    private String string() {
        at++;
        StringBuilder out = new StringBuilder();
        while (true) {
            int start = at;
            while (peek() >= ' ' && peek() != '"' && peek() != '\\') {
                at++;
            }
            out.append(text, start, at);
            if (take('"')) {
                return out.toString();
            }
            if (!take('\\')) {
                throw fail("a string is not closed");
            }
            out.append(escape());
        }
    }

    private char escape() {
        int c = peek();
        at++;
        switch (c) {
            case '"':
            case '\\':
            case '/':
                return (char) c;
            case 'b':
                return '\b';
            case 'f':
                return '\f';
            case 'n':
                return '\n';
            case 'r':
                return '\r';
            case 't':
                return '\t';
            case 'u':
                return hex4();
            default:
                at--;
                throw fail("unknown escape");
        }
    }

    private char hex4() {
        int code = 0;
        for (int i = 0; i < 4; i++) {
            int c = peek();
            // Character.digit also takes the digits of other scripts.
            int digit = c < 128 ? Character.digit(c, 16) : -1;
            if (digit < 0) {
                throw fail("expected four hexadecimal digits");
            }
            code = code * 16 + digit;
            at++;
        }
        return (char) code;
    }
}
