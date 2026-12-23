package io.github.ishankgupta95.panchang.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.ishankgupta95.panchang.internal.json.JsonValues;
import io.github.ishankgupta95.panchang.internal.json.JsonWriter;
import io.github.ishankgupta95.panchang.types.GeoLocation;
import io.github.ishankgupta95.panchang.types.PanchangException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Supplier;

/** The goldens named {@code edges}, whose cases have a digest or a refusal for each call. */
public final class Edges {
    private Edges() {
    }

    /**
     * One call of a case: the digest of its JSON, or a refusal with the same code and text. Where the TypeScript
     * crashes, or answers with a hole in the value, the code is {@code INVALID_INPUT}.
     */
    public static void check(Golden c, String call, Supplier<Object> got) {
        String what = call + ": " + c.value();
        if (c.get(call).value() instanceof String digest) {
            JsonWriter json = JsonWriter.compact();
            JsonValues.write(json, got.get());
            assertEquals(digest, sha256(json.finish()), what);
            return;
        }
        List<Golden> refused = c.get(call).get("refused").items();
        String code = refused.get(0).str();
        PanchangException error = assertThrows(PanchangException.class, got::get, what);
        boolean crash = code.equals("TypeError") || code.equals("hole");
        assertEquals(crash || code.equals("RangeError") ? "INVALID_INPUT" : code, error.code().value(), what);
        // Nor do the ports send a reader to React Native for a time zone.
        if (!crash && !code.equals("TIMEZONE_RESOLUTION_FAILED")) {
            assertEquals(refused.get(1).str(), error.getMessage(), what);
        }
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    /** The cases of that name. Every key of one that is no input is a call, so none can be missed. */
    public static List<Golden> cases(Golden golden, String name, int count, int inputs, int calls) {
        List<Golden> cases = golden.get(name).items();
        assertEquals(count, cases.size(), name);
        cases.forEach(c -> assertEquals(inputs + calls, c.keys().size(), name));
        return cases;
    }

    public static GeoLocation location(Golden json) {
        Double elevation = json.keys().contains("elevation") ? (Double) json.get("elevation").num() : null;
        return new GeoLocation(json.get("latitude").num(), json.get("longitude").num(), elevation);
    }
}
