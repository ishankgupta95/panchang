package io.github.ishankgupta95.panchang.internal.jsnum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ishankgupta95.panchang.testing.Digest;
import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.testing.JavascriptInputs;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;

class JsNumTest {
    /** {@code doubleToLongBits} has one NaN for all, as the golden does. */
    private static String hex(double x) {
        return HexFormat.of().toHexDigits(Double.doubleToLongBits(x));
    }

    @Test
    void everyEdgeIsAsInJavaScript() {
        Golden golden = Golden.read("utils/javascript-golden.json");
        List<Golden> digits = golden.get("fixedDigits").items();
        List<Golden> divisors = golden.get("divisors").items();
        List<Golden> numbers = golden.get("numbers").items();
        assertTrue(numbers.size() > 70);
        for (Golden c : numbers) {
            String at = c.get("x").str();
            double x = Double.longBitsToDouble(Long.parseUnsignedLong(at, 16));
            assertEquals(c.get("text").str(), JsNum.toText(x), at);
            assertEquals(c.get("round").str(), hex(JsNum.round(x)), at);
            for (int i = 0; i < digits.size(); i++) {
                assertEquals(c.get("fixed").items().get(i).str(), JsNum.toFixed(x, (int) digits.get(i).num()), at);
            }
            for (int i = 0; i < divisors.size(); i++) {
                assertEquals(c.get("remainder").items().get(i).str(), hex(x % divisors.get(i).num()), at);
            }
            Golden time = c.get("time");
            assertEquals(time.value() == null ? JsNum.INVALID_DATE : (long) time.num(), JsNum.timeClip(x), at);
        }
    }

    @Test
    void everySweepIsAsInJavaScript() {
        Golden golden = Golden.read("utils/javascript-golden.json");
        List<Golden> digits = golden.get("fixedDigits").items();
        List<Golden> divisors = golden.get("divisors").items();
        assertEquals(6, golden.get("sweeps").keys().size());
        for (String name : golden.get("sweeps").keys()) {
            Golden sweep = golden.get("sweeps").get(name);
            double[] inputs = JavascriptInputs.of(name, (int) sweep.get("samples").num());
            assertEquals(sweep.get("samples").num(), inputs.length, name);
            Digest input = new Digest();
            Digest text = new Digest();
            Digest rounded = new Digest();
            Digest remainder = new Digest();
            Digest fixed = new Digest();
            for (int i = 0; i < inputs.length; i++) {
                double x = inputs[i];
                input.push(x);
                text.push(JsNum.toText(x));
                rounded.push(JsNum.round(x));
                remainder.push(x % divisors.get(i % divisors.size()).num());
                if (i < sweep.get("fixedSamples").num()) {
                    fixed.push(JsNum.toFixed(x, (int) digits.get(i % digits.size()).num()));
                }
            }
            assertEquals(sweep.get("input").str(), input.hex(), name + ": input");
            assertEquals(sweep.get("text").str(), text.hex(), name + ": text");
            assertEquals(sweep.get("round").str(), rounded.hex(), name + ": round");
            assertEquals(sweep.get("remainder").str(), remainder.hex(), name + ": remainder");
            assertEquals(sweep.get("fixed").str(), fixed.hex(), name + ": toFixed");
        }
    }

    @Test
    void instantsAreWrittenAsInJavaScript() {
        List<Golden> instants = Golden.read("types/jsdate-golden.json").get("instants").items();
        assertTrue(instants.size() > 400);
        for (Golden instant : instants) {
            assertEquals(instant.get("iso").str(), JsNum.isoString((long) instant.get("ms").num()));
        }
    }
}
