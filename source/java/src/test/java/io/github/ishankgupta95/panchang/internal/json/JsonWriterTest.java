package io.github.ishankgupta95.panchang.internal.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.testing.TestData;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonWriterTest {
    private static void write(Object value, JsonWriter to) {
        if (value == null) {
            to.nullValue();
        } else if (value instanceof Boolean b) {
            to.bool(b);
        } else if (value instanceof Double d) {
            to.number(d);
        } else if (value instanceof String s) {
            to.string(s);
        } else if (value instanceof List<?> items) {
            to.beginArray();
            for (Object item : items) {
                write(item, to);
            }
            to.endArray();
        } else {
            to.beginObject();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                to.key((String) entry.getKey());
                write(entry.getValue(), to);
            }
            to.endObject();
        }
    }

    private static String written(Object value, JsonWriter to) {
        write(value, to);
        return to.finish();
    }

    @Test
    void everyDocumentIsAsInJavaScript() {
        List<Golden> documents = Golden.read("utils/javascript-golden.json").get("documents").items();
        assertTrue(documents.size() > 10);
        for (Golden document : documents) {
            Object value = document.get("value").value();
            assertEquals(document.get("compact").str(), written(value, JsonWriter.compact()));
            assertEquals(document.get("indented").str(), written(value, JsonWriter.indented()));
        }
    }

    @Test
    void everyNumberAndStringIsAsInJavaScript() {
        Golden golden = Golden.read("utils/javascript-golden.json");
        for (Golden c : golden.get("numbers").items()) {
            String bits = c.get("x").str();
            double x = Double.longBitsToDouble(Long.parseUnsignedLong(bits, 16));
            assertEquals(c.get("json").str(), written(x, JsonWriter.compact()), bits);
        }
        for (Golden c : golden.get("strings").items()) {
            StringBuilder text = new StringBuilder();
            for (Golden unit : c.get("units").items()) {
                text.append((char) unit.num());
            }
            assertEquals(c.get("json").str(), written(text.toString(), JsonWriter.compact()));
        }
    }

    /** A whole file, read and written again. */
    @Test
    void aWholeGoldenIsWrittenBack() throws IOException {
        var path = TestData.repoRoot().resolve("testdata/goldens/utils/javascript-golden.json");
        String text = Files.readString(path);
        assertEquals(text, written(Json.parse(text), JsonWriter.indented()) + "\n");
    }

    @Test
    void anOpenListIsRefused() {
        JsonWriter writer = JsonWriter.compact();
        writer.beginArray();
        assertThrows(IllegalStateException.class, writer::finish);
    }
}
