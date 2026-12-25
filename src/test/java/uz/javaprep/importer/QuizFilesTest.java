package uz.javaprep.importer;

import org.junit.jupiter.api.Test;
import uz.javaprep.importer.QuizMarkdownParser.Item;
import uz.javaprep.importer.QuizMarkdownParser.Quiz;
import uz.javaprep.service.QuizService;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class QuizFilesTest {

    static final String COMPILE_ERROR = "Kompilyatsiya xatosi";
    private static final Pattern TYPE_DECL = Pattern.compile("(?m)^\\s*(public\\s+|abstract\\s+|final\\s+|sealed\\s+)*(class|record|interface|enum)\\s");
    private static final String IMPORTS = "import java.util.*; import java.util.function.*; import java.util.stream.*; "
            + "import java.util.concurrent.*; import java.util.concurrent.atomic.*; import java.util.concurrent.locks.*; import java.text.*; import java.io.*; import java.time.temporal.*; import java.nio.file.*; import java.util.regex.*; import java.util.jar.*; import java.net.*; import java.net.http.*; import java.lang.reflect.*; import java.lang.annotation.*; import java.time.*; import java.math.*; ";

    private static final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    private static final StandardJavaFileManager standard = compiler.getStandardFileManager(null, Locale.ROOT, StandardCharsets.UTF_8);

    record Run(boolean compiled, String output, String thrown, String errors) {
    }

    @Test
    void everyQuizIsValidMatchesALessonAndCodeAnswersAreTrue() throws Exception {
        Map<String, Quiz> quizzes = QuizService.loadAll();
        Map<Integer, ParsedModule> modules = new HashMap<>();
        try (Stream<Path> files = Files.list(Path.of("questions"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".md")).toList()) {
                ParsedModule m = new MarkdownQuestionParser().parseFile(p.getFileName().toString(), Files.readString(p, StandardCharsets.UTF_8));
                modules.put(m.orderNo(), m);
            }
        }
        List<String> failures = new ArrayList<>();
        int outputs = 0;
        for (Quiz quiz : quizzes.values()) {
            ParsedModule module = modules.get(quiz.module());
            assertThat(module).as("module of quiz " + quiz.module() + "." + quiz.lesson()).isNotNull();
            assertThat(quiz.lesson()).as("lesson of quiz " + quiz.module() + "." + quiz.lesson()).isBetween(1, module.lessons().size());
            for (int i = 0; i < quiz.items().size(); i++) {
                Item item = quiz.items().get(i);
                if (!item.isOutput()) {
                    continue;
                }
                outputs++;
                String where = quiz.module() + "." + quiz.lesson() + " #" + (i + 1);
                Run run = run(item.code());
                String expected = item.options().get(item.answer());
                String actual = describe(run);
                if (!matches(expected, run)) {
                    failures.add(where + ": kutilgan [" + expected + "], haqiqiy [" + actual + "]" + (run.errors().isEmpty() ? "" : " " + run.errors()));
                }
                for (int o = 0; o < item.options().size(); o++) {
                    if (o != item.answer() && matches(item.options().get(o), run)) {
                        failures.add(where + ": noto'g'ri variant ham mos keladi [" + item.options().get(o) + "]");
                    }
                }
            }
        }
        int lessons = modules.values().stream().mapToInt(m -> m.lessons().size()).sum();
        assertThat(quizzes).hasSize(lessons);
        assertThat(outputs).isGreaterThan(quizzes.size() / 2);
        assertThat(failures).as("tekshirilgan kod savollari: " + outputs).isEmpty();
    }

    static String describe(Run run) {
        if (!run.compiled()) {
            return COMPILE_ERROR;
        }
        return run.thrown() != null ? run.output() + " !" + run.thrown() : run.output();
    }

    static boolean matches(String option, Run run) {
        if (option.startsWith(COMPILE_ERROR)) {
            return !run.compiled();
        }
        if (!run.compiled()) {
            return false;
        }
        if (run.thrown() != null) {
            return option.contains(run.thrown()) && (run.output().isEmpty() || option.startsWith(run.output()));
        }
        return option.equals(run.output());
    }

    static Run run(String code) throws Exception {
        String source = TYPE_DECL.matcher(code).find()
                ? IMPORTS + code.replaceAll("(?m)^public\\s+(?=(abstract\\s+|final\\s+|sealed\\s+)*(class|record|interface|enum)\\s)", "")
                : IMPORTS + "class Snippet { public static void main(String[] args) throws Exception {\n" + code + "\n} }";

        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        Map<String, ByteArrayOutputStream> classes = new HashMap<>();

        JavaFileManager manager = new ForwardingJavaFileManager<>(standard) {
            @Override
            public JavaFileObject getJavaFileForOutput(Location location, String className, JavaFileObject.Kind kind, FileObject sibling) {
                return new SimpleJavaFileObject(URI.create("mem:///" + className.replace('.', '/') + ".class"), kind) {
                    @Override
                    public OutputStream openOutputStream() {
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        classes.put(className, out);
                        return out;
                    }
                };
            }
        };
        JavaFileObject file = new SimpleJavaFileObject(URI.create("string:///Snippet.java"), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignore) {
                return source;
            }
        };
        boolean ok = compiler.getTask(null, manager, diagnostics, List.of("-proc:none", "-Xlint:none", "-nowarn"), null, List.of(file)).call();
        if (!ok) {
            StringBuilder errors = new StringBuilder();
            for (Diagnostic<?> d : diagnostics.getDiagnostics()) {
                if (d.getKind() == Diagnostic.Kind.ERROR) {
                    errors.append(d.getLineNumber()).append(": ").append(d.getMessage(Locale.ROOT)).append("; ");
                }
            }
            return new Run(false, "", null, errors.toString());
        }
        ClassLoader loader = new ClassLoader(QuizFilesTest.class.getClassLoader()) {
            @Override
            protected Class<?> findClass(String name) throws ClassNotFoundException {
                ByteArrayOutputStream bytes = classes.get(name);
                if (bytes == null) {
                    throw new ClassNotFoundException(name);
                }
                byte[] b = bytes.toByteArray();
                return defineClass(name, b, 0, b.length);
            }
        };
        Method main = null;
        for (String name : classes.keySet()) {
            Class<?> c = loader.loadClass(name);
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals("main") && Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == String[].class) {
                    main = m;
                }
            }
        }
        assertThat(main).as("main topilmadi:\n" + code).isNotNull();
        main.setAccessible(true);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream original = System.out;
        Method entry = main;
        ExecutorService executor = Executors.newSingleThreadExecutor(r -> new Thread(r, "main"));
        String thrown = null;
        System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8));
        try {
            Future<?> future = executor.submit(() -> {
                entry.invoke(null, (Object) new String[0]);
                return null;
            });
            try {
                future.get(10, TimeUnit.SECONDS);
            } catch (java.util.concurrent.ExecutionException e) {
                Throwable cause = e.getCause() instanceof InvocationTargetException ite ? ite.getCause() : e.getCause();
                thrown = cause.getClass().getSimpleName();
            }
        } finally {
            System.out.flush();
            System.setOut(original);
            executor.shutdownNow();
        }
        String output = buffer.toString(StandardCharsets.UTF_8).replace("\r\n", "\n").lines().map(String::strip)
                .reduce((a, b) -> a + " " + b).orElse("").strip();
        return new Run(true, output, thrown, "");
    }

    @Test
    void runnerHandlesStatementsClassesErrorsAndExceptions() throws Exception {
        assertThat(describe(run("int x = 5;\nSystem.out.print(x++ + ++x);"))).isEqualTo("12");
        assertThat(describe(run("System.out.println(\"a\");\nSystem.out.println(\"b\");"))).isEqualTo("a b");
        assertThat(describe(run("public class Main {\n  public static void main(String[] args) { System.out.print(new B().n()); }\n}\nclass B { int n() { return 7; } }"))).isEqualTo("7");
        assertThat(describe(run("int x = \"s\";"))).isEqualTo(COMPILE_ERROR);
        assertThat(describe(run("System.out.print(1);\nint z = 1 / 0;"))).isEqualTo("1 !ArithmeticException");
        assertThat(matches("1, keyin ArithmeticException", run("System.out.print(1);\nint z = 1 / 0;"))).isTrue();
    }
}
