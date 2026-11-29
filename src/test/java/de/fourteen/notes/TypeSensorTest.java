package de.fourteen.notes;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.StringWriter;
import java.net.URI;
import java.util.List;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;

/**
 * The type checks of build.gradle (NullAway, a switch that misses an enum case) are themselves
 * under test: snippets that must not compile are compiled with the same Error Prone checks, and a
 * snippet that keeps the types must compile. Without this, a loosened flag would pass silently.
 */
class TypeSensorTest {

    @Test
    void a_null_where_none_is_declared_does_not_compile() {
        assertThat(
                        errors(
                                """
                                @org.jspecify.annotations.NullMarked
                                class Snippet {
                                    String name() { return null; }
                                }
                                """))
                .anyMatch(message -> message.contains("NullAway"));
    }

    @Test
    void dereferencing_a_nullable_does_not_compile() {
        assertThat(
                        errors(
                                """
                                @org.jspecify.annotations.NullMarked
                                class Snippet {
                                    int length(@org.jspecify.annotations.Nullable String text) {
                                        return text.length();
                                    }
                                }
                                """))
                .anyMatch(message -> message.contains("NullAway"));
    }

    @Test
    void a_switch_without_a_case_for_every_enum_value_does_not_compile() {
        assertThat(
                        errors(
                                """
                                class Snippet {
                                    enum Color { RED, GREEN }
                                    int code(Color color) {
                                        switch (color) {
                                            case RED:
                                                return 1;
                                        }
                                        return 0;
                                    }
                                }
                                """))
                .anyMatch(message -> message.contains("MissingCasesInEnumSwitch"));
    }

    @Test
    void code_that_keeps_the_types_compiles() {
        assertThat(
                        errors(
                                """
                                @org.jspecify.annotations.NullMarked
                                class Snippet {
                                    enum Color { RED, GREEN }
                                    int code(Color color) {
                                        switch (color) {
                                            case RED:
                                                return 1;
                                            case GREEN:
                                                return 2;
                                        }
                                        return 0;
                                    }
                                    int length(@org.jspecify.annotations.Nullable String text) {
                                        return text == null ? 0 : text.length();
                                    }
                                }
                                """))
                .isEmpty();
    }

    /** The error messages of compiling the source with the checks of build.gradle. */
    private static List<String> errors(String source) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        JavaFileObject file =
                new SimpleJavaFileObject(
                        URI.create("string:///Snippet.java"), JavaFileObject.Kind.SOURCE) {
                    @Override
                    public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                        return source;
                    }
                };
        List<String> options =
                List.of(
                        "-proc:none",
                        "-d",
                        System.getProperty("java.io.tmpdir"),
                        "-classpath",
                        System.getProperty("java.class.path"),
                        // NullAway is found as a custom check on the processor path.
                        "-processorpath",
                        System.getProperty("java.class.path"),
                        "-XDcompilePolicy=simple",
                        "--should-stop=ifError=FLOW",
                        "-Xplugin:ErrorProne"
                                + " -Xep:NullAway:ERROR"
                                + " -Xep:MissingCasesInEnumSwitch:ERROR"
                                + " -XepOpt:NullAway:OnlyNullMarked=true");
        compiler.getTask(new StringWriter(), null, diagnostics, options, null, List.of(file))
                .call();
        return diagnostics.getDiagnostics().stream()
                .filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                .map(d -> d.getMessage(null))
                .toList();
    }
}
