package io.github.ishankgupta95.panchang.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The library may not call the platform's own mathematics or number formatting: each differs from JavaScript, or
 * between JDKs, in a last digit. This reads the compiled classes, so a static import or a method reference does not
 * hide a call.
 */
class BannedCallsTest {
    /** What IEEE 754 or the language defines exactly. Not {@code Math.round}, which has no -0. */
    private static final Set<String> EXACT = Set.of("abs", "ceil", "copySign", "floor", "floorDiv", "floorMod", "max",
        "min", "multiplyHigh", "sqrt");

    static boolean isBanned(String owner, String name, String descriptor) {
        String arguments = descriptor.substring(0, descriptor.indexOf(')') + 1);
        boolean takesDouble = arguments.replaceAll("L[^;]*;", "").matches(".*[DF].*");
        switch (owner) {
            case "java/lang/StrictMath":
                return true;
            case "java/lang/Math":
                return !EXACT.contains(name);
            // Text of a double: before JDK 19 it is not the shortest, and it is never spelled as in JavaScript.
            case "java/lang/Double":
            case "java/lang/Float":
                return name.equals("toString");
            case "java/lang/String":
                return name.equals("format") || name.equals("formatted") || name.equals("valueOf") && takesDouble;
            case "java/lang/StringBuilder":
                return name.equals("append") && takesDouble;
            // Goes through Double.toString.
            case "java/math/BigDecimal":
                return name.equals("valueOf") && takesDouble;
            default:
                return name.equals("makeConcatWithConstants") && takesDouble;
        }
    }

    /** Every method the class refers to, as "owner name descriptor", from its constant pool. */
    static List<String> calls(byte[] classFile) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(classFile));
        in.skipNBytes(8);
        int count = in.readUnsignedShort();
        String[] text = new String[count];
        int[][] refs = new int[count][];
        int[] tags = new int[count];
        for (int i = 1; i < count; i++) {
            tags[i] = in.readUnsignedByte();
            switch (tags[i]) {
                case 1 -> text[i] = in.readUTF();
                case 3, 4 -> in.skipNBytes(4);
                case 5, 6 -> {
                    in.skipNBytes(8);
                    i++; // A long or a double takes two places.
                }
                case 7, 8, 16, 19, 20 -> refs[i] = new int[] {in.readUnsignedShort()};
                case 9, 10, 11, 12, 17, 18 -> refs[i] = new int[] {in.readUnsignedShort(), in.readUnsignedShort()};
                case 15 -> in.skipNBytes(3);
                default -> throw new IOException("constant pool tag " + tags[i]);
            }
        }
        List<String> out = new ArrayList<>();
        for (int i = 1; i < count; i++) {
            boolean dynamic = tags[i] == 18;
            if (tags[i] == 10 || tags[i] == 11 || dynamic) {
                String owner = dynamic ? "dynamic" : text[refs[refs[i][0]][0]];
                int[] nameAndType = refs[refs[i][1]];
                out.add(owner + " " + text[nameAndType[0]] + " " + text[nameAndType[1]]);
            }
        }
        return out;
    }

    static Set<String> banned(byte[] classFile) throws IOException {
        Set<String> out = new TreeSet<>();
        for (String call : calls(classFile)) {
            String[] parts = call.split(" ");
            if (isBanned(parts[0], parts[1], parts[2])) {
                out.add(parts[0] + "." + parts[1]);
            }
        }
        return out;
    }

    @Test
    void theLibraryCallsNone() throws IOException {
        Path root = TestData.repoRoot().resolve("source/java/target/classes");
        List<Path> files;
        try (Stream<Path> walk = Files.walk(root)) {
            files = walk.filter(p -> p.toString().endsWith(".class")).sorted().toList();
        }
        assertTrue(files.size() > 10, "the walk found nothing");
        List<String> problems = new ArrayList<>();
        for (Path file : files) {
            for (String call : banned(Files.readAllBytes(file))) {
                problems.add(root.relativize(file) + " calls " + call);
            }
        }
        assertEquals(List.of(), problems);
    }

    /** One of each kind of call, and the exact ones beside them. */
    @SuppressWarnings("unused")
    private static final class Sample {
        static final java.util.function.DoubleUnaryOperator REFERENCE = StrictMath::cos;

        static String all(double x) {
            double y = Math.sin(x) + Math.fma(x, x, x) + Math.round(x) + Math.sqrt(x) + Math.floor(x);
            return "text " + y + String.valueOf(x) + Double.toString(x) + String.format("%f", x);
        }
    }

    @Test
    void eachKindOfCallIsSeen() throws IOException {
        try (var in = BannedCallsTest.class.getResourceAsStream("BannedCallsTest$Sample.class")) {
            assertEquals(Set.of("dynamic.makeConcatWithConstants", "java/lang/Double.toString", "java/lang/Math.fma",
                "java/lang/Math.round", "java/lang/Math.sin", "java/lang/StrictMath.cos", "java/lang/String.format",
                "java/lang/String.valueOf"), banned(in.readAllBytes()));
        }
    }
}
