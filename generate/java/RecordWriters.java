import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.lang.model.element.Modifier;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * Writes the Java library's {@code RecordWriters}, which puts each record of a result into JSON.
 *
 * <pre>
 * java generate/java/RecordWriters.java          rewrite it
 * java generate/java/RecordWriters.java --check  fail if it is not what this would write
 * </pre>
 *
 * It reads the source and not the classes: after a change to a record the library does not compile until this has run.
 */
public class RecordWriters {
    private static final String PACKAGE = "io.github.ishankgupta95.panchang.";
    private static final Path MAIN = Path.of("source/java/src/main/java", PACKAGE.split("\\."));
    private static final int WIDTH = 120;
    private static final List<String> FOLDERS = List.of("types", "internal/types");

    /** By the name to use for the record, such as {@code Jyotish.BirthChart}. */
    private static final TreeMap<String, ClassTree> RECORDS = new TreeMap<>();
    private static final TreeSet<String> IMPORTS = new TreeSet<>();

    public static void main(String[] args) throws IOException {
        for (String folder : FOLDERS) {
            read(folder);
        }
        if (RECORDS.size() < 100) {
            throw new IllegalStateException("found only " + RECORDS.size() + " records; run this at the root");
        }
        Path file = MAIN.resolve("internal/json/RecordWriters.java");
        String text = written();
        if (args.length == 0) {
            Files.writeString(file, text);
            System.out.println("record writers: wrote " + RECORDS.size());
        } else if (!Files.exists(file) || !Files.readString(file).equals(text)) {
            System.err.println("record writers: " + file + " is not what the records say.\n"
                + "Run `java generate/java/RecordWriters.java` and commit the result with the change that caused it.");
            System.exit(1);
        }
    }

    private static void read(String folder) throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.list(MAIN.resolve(folder))) {
            files = walk.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        try (StandardJavaFileManager manager = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            JavacTask task = (JavacTask) compiler.getTask(
                null, manager, null, null, null, manager.getJavaFileObjectsFromPaths(files));
            for (CompilationUnitTree unit : task.parse()) {
                for (Tree type : unit.getTypeDecls()) {
                    if (type instanceof ClassTree top) {
                        find(top, top.getSimpleName().toString(), PACKAGE + folder.replace('/', '.') + ".");
                    }
                }
            }
        }
    }

    private static void find(ClassTree type, String name, String in) {
        if (type.getModifiers().getFlags().contains(Modifier.PRIVATE)) {
            return;
        }
        if (type.getKind() == Tree.Kind.RECORD) {
            if (RECORDS.put(name, type) != null) {
                throw new IllegalStateException("two records are called " + name);
            }
            IMPORTS.add(in + name.replaceFirst("\\..*", ""));
        }
        for (Tree member : type.getMembers()) {
            if (member instanceof ClassTree inner) {
                find(inner, name + "." + inner.getSimpleName(), in);
            }
        }
    }

    /** The components in their order. The parser gives them as fields that are not static. */
    private static List<VariableTree> components(ClassTree type) {
        List<VariableTree> out = new ArrayList<>();
        for (Tree member : type.getMembers()) {
            if (member instanceof VariableTree field && !field.getModifiers().getFlags().contains(Modifier.STATIC)) {
                out.add(field);
            }
        }
        return out;
    }

    private static AnnotationTree annotation(VariableTree component, String name) {
        return component.getModifiers().getAnnotations().stream()
            .filter(a -> a.getAnnotationType().toString().equals(name)).findFirst().orElse(null);
    }

    private static String written() {
        StringBuilder cases = new StringBuilder();
        StringBuilder classes = new StringBuilder();
        StringBuilder methods = new StringBuilder();
        int n = 0;
        for (var entry : RECORDS.entrySet()) {
            String name = entry.getKey();
            String type = name + (entry.getValue().getTypeParameters().isEmpty() ? "" : "<?>");
            String method = Character.toLowerCase(name.charAt(0)) + name.substring(1).replace(".", "");
            classes.append("        ").append(name).append(".class,\n");
            cases.append("            case ").append(n++).append(" -> ").append(method)
                .append("(out, (").append(type).append(") value);\n");
            List<VariableTree> components = components(entry.getValue());
            String head = "    private static void " + method + "(";
            String parameters = "JsonWriter out, " + type + " value) {\n";
            boolean fits = head.length() + parameters.length() <= WIDTH;
            methods.append('\n').append(head).append(fits ? "" : "\n        ").append(parameters);
            for (VariableTree component : components) {
                methods.append(component(component));
            }
            methods.append("    }\n");
        }
        StringBuilder imports = new StringBuilder();
        IMPORTS.forEach(i -> imports.append("import ").append(i).append(";\n"));
        return """
            package io.github.ishankgupta95.panchang.internal.json;

            %simport java.util.HashMap;
            import java.util.Map;

            /**
             * Writes the components of each record of a result, in their order. GENERATED FILE: do not edit. Written from the
             * records by {@code java generate/java/RecordWriters.java}.
             *
             * <p>Android has no {@link Class#getRecordComponents}, and R8 renames what a program looks up by name. Calls like
             * these it understands.
             */
            final class RecordWriters {
                private static final Class<?>[] CLASSES = {
            %s    };

                private static final Map<Class<?>, Integer> INDEX = new HashMap<>();

                static {
                    for (int i = 0; i < CLASSES.length; i++) {
                        INDEX.put(CLASSES[i], i);
                    }
                }

                private RecordWriters() {
                }

                /** False for a record that is not the library's. */
                static boolean write(JsonWriter out, Record value) {
                    Integer index = INDEX.get(value.getClass());
                    if (index == null) {
                        return false;
                    }
                    switch (index) {
            %s            default -> throw new IllegalStateException("no writer for " + value.getClass());
                    }
                    return true;
                }
            %s}
            """.formatted(imports, classes, cases, methods);
    }

    private static String component(VariableTree component) {
        String name = component.getName().toString();
        String key = name;
        AnnotationTree named = annotation(component, "JsonName");
        if (named != null) {
            Tree value = named.getArguments().get(0);
            key = (String) ((LiteralTree) (value instanceof AssignmentTree a ? a.getExpression() : value)).getValue();
        }
        String read = "value." + name + "()";
        String write = switch (component.getType().toString()) {
            case "int", "long", "double" -> "out.number(" + read + ");\n";
            case "boolean" -> "out.bool(" + read + ");\n";
            default -> "JsonValues.write(out, " + read + ");\n";
        };
        if (annotation(component, "OmittedWhenNull") == null) {
            return "        out.key(\"" + key + "\");\n        " + write;
        }
        return "        if (" + read + " != null) {\n            out.key(\"" + key + "\");\n            " + write
            + "        }\n";
    }
}
