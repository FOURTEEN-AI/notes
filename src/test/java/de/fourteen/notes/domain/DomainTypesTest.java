package de.fourteen.notes.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Two rules of object calisthenics for the domain, checked on the compiled classes. There is no
 * list of exceptions; where a class does not fit, the code changes.
 *
 * <ul>
 *   <li>First-class collections: a class with a collection has no other field.
 *   <li>Wrap all primitives and strings: no field and no public method uses {@code String}, a
 *       number or their boxed types. A wrapper, a class whose only field is such a value, is where
 *       a raw value enters and leaves the domain, so it is exempt. So is an exception: its message
 *       is for people. Booleans are not wrapped: they are answers, not values.
 * </ul>
 */
class DomainTypesTest {

    private static final Path SOURCES = Path.of("src/main/java/de/fourteen/notes/domain");

    private static final Set<Class<?>> RAW =
            Set.of(
                    String.class,
                    int.class,
                    long.class,
                    double.class,
                    float.class,
                    short.class,
                    byte.class,
                    char.class,
                    Integer.class,
                    Long.class,
                    Double.class,
                    Float.class,
                    Short.class,
                    Byte.class,
                    Character.class);

    @Test
    void a_class_with_a_collection_has_no_other_field() throws IOException {
        assertThat(domainClasses()).flatExtracting(DomainTypesTest::collectionViolations).isEmpty();
    }

    @Test
    void the_rules_look_at_the_real_classes_of_the_domain() throws IOException {
        assertThat(domainClasses())
                .extracting(Class::getSimpleName)
                .contains("Note", "Idea", "GitHub", "Ready", "DomainException");
    }

    @Test
    void the_domain_uses_no_raw_string_or_number() throws IOException {
        assertThat(domainClasses()).flatExtracting(DomainTypesTest::primitiveViolations).isEmpty();
    }

    @Test
    void the_collection_rule_flags_a_collection_next_to_another_field() {
        assertThat(collectionViolations(ListAndText.class)).hasSize(1);
        assertThat(collectionViolations(TwoLists.class)).hasSize(1);
        assertThat(collectionViolations(MapAndNumber.class)).hasSize(1);
        assertThat(collectionViolations(ArrayAndText.class)).hasSize(1);
    }

    @Test
    void the_collection_rule_allows_a_class_that_only_wraps_its_collection() {
        assertThat(collectionViolations(OnlyList.class)).isEmpty();
        assertThat(collectionViolations(TextOnly.class)).isEmpty();
    }

    @Test
    void the_primitive_rule_flags_a_raw_field_and_a_raw_signature() {
        // A raw field is found together with its accessor.
        assertThat(primitiveViolations(TextAndNumber.class)).hasSize(4);
        assertThat(primitiveViolations(RawPort.class)).hasSize(2);
        assertThat(primitiveViolations(RawReturn.class)).hasSize(1);
        assertThat(primitiveViolations(BoxedField.class)).hasSize(2);
    }

    @Test
    void the_primitive_rule_allows_a_wrapper_an_exception_booleans_and_wrapped_values() {
        assertThat(primitiveViolations(Wrapper.class)).isEmpty();
        assertThat(primitiveViolations(NumberWrapper.class)).isEmpty();
        assertThat(primitiveViolations(Failure.class)).isEmpty();
        assertThat(primitiveViolations(Answers.class)).isEmpty();
        assertThat(primitiveViolations(UsesWrappers.class)).isEmpty();
        assertThat(primitiveViolations(Color.class)).isEmpty();
    }

    /** One finding per class that has a collection and one more field of any kind. */
    private static List<String> collectionViolations(Class<?> type) {
        List<Field> fields = instanceFields(type);
        boolean hasCollection = fields.stream().anyMatch(f -> isCollection(f.getType()));
        if (!hasCollection || fields.size() == 1) {
            return List.of();
        }
        return List.of(
                type.getName()
                        + " has a collection and "
                        + (fields.size() - 1)
                        + " more field(s): wrap the collection in a class of its own");
    }

    /** One finding per raw field, parameter and return type of a class that is no wrapper. */
    private static List<String> primitiveViolations(Class<?> type) {
        if (isWrapper(type) || Throwable.class.isAssignableFrom(type)) {
            return List.of();
        }
        List<String> findings = new ArrayList<>();
        for (Field field : instanceFields(type)) {
            if (RAW.contains(field.getType())) {
                findings.add(type.getName() + "." + field.getName() + " is a raw value");
            }
        }
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            if (Modifier.isPublic(constructor.getModifiers()) && !constructor.isSynthetic()) {
                findings.addAll(
                        rawParameters(type, "constructor", constructor.getParameterTypes()));
            }
        }
        for (Method method : type.getDeclaredMethods()) {
            if (!isCheckedMethod(type, method)) {
                continue;
            }
            findings.addAll(rawParameters(type, method.getName(), method.getParameterTypes()));
            if (RAW.contains(method.getReturnType())) {
                findings.add(type.getName() + "." + method.getName() + " returns a raw value");
            }
        }
        return findings.stream().distinct().toList();
    }

    private static List<String> rawParameters(Class<?> type, String name, Class<?>[] parameters) {
        return Arrays.stream(parameters)
                .filter(RAW::contains)
                .map(p -> type.getName() + "." + name + " takes a raw " + p.getSimpleName())
                .toList();
    }

    /** Public methods that are the class's own: not synthetic, not what Object or an enum add. */
    private static boolean isCheckedMethod(Class<?> type, Method method) {
        if (!Modifier.isPublic(method.getModifiers()) || method.isSynthetic()) {
            return false;
        }
        String name = method.getName();
        boolean fromObject =
                (name.equals("toString") || name.equals("hashCode") || name.equals("equals"))
                        && method.getParameterCount() <= 1;
        boolean fromEnum = type.isEnum() && (name.equals("values") || name.equals("valueOf"));
        return !fromObject && !fromEnum;
    }

    /** A class whose only field is a raw value: the boundary where raw values come and go. */
    private static boolean isWrapper(Class<?> type) {
        List<Field> fields = instanceFields(type);
        return fields.size() == 1 && RAW.contains(fields.get(0).getType());
    }

    private static List<Field> instanceFields(Class<?> type) {
        return Arrays.stream(type.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
                .toList();
    }

    private static boolean isCollection(Class<?> type) {
        return Collection.class.isAssignableFrom(type)
                || Map.class.isAssignableFrom(type)
                || type.isArray();
    }

    /** All classes of the domain package, nested ones included, found by their source files. */
    private static List<Class<?>> domainClasses() throws IOException {
        List<Class<?>> classes = new ArrayList<>();
        try (Stream<Path> files = Files.list(SOURCES)) {
            for (String name :
                    files.map(p -> p.getFileName().toString())
                            .filter(n -> n.endsWith(".java") && !n.equals("package-info.java"))
                            .map(n -> n.substring(0, n.length() - ".java".length()))
                            .toList()) {
                try {
                    addWithNested(Class.forName("de.fourteen.notes.domain." + name), classes);
                } catch (ClassNotFoundException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        return classes;
    }

    private static void addWithNested(Class<?> type, List<Class<?>> classes) {
        classes.add(type);
        for (Class<?> nested : type.getDeclaredClasses()) {
            addWithNested(nested, classes);
        }
    }

    private record ListAndText(String text, List<String> values) {}

    private record TwoLists(List<String> first, List<String> second) {}

    private record MapAndNumber(int number, Map<String, String> values) {}

    private record ArrayAndText(String text, String[] values) {}

    private record OnlyList(List<String> values) {}

    private record TextOnly(String text) {}

    private record TextAndNumber(String text, int number) {}

    private interface RawPort {
        void save(String text);

        Wrapper find(long id);
    }

    private interface RawReturn {
        String name();
    }

    private record BoxedField(Wrapper wrapper, Integer count) {}

    private record Wrapper(String value) {}

    private record NumberWrapper(long value) {}

    private static class Failure extends RuntimeException {
        Failure(String message) {
            super(message);
        }
    }

    private record Answers(boolean yes, Wrapper text) {

        public boolean confirmed() {
            return yes;
        }
    }

    private record UsesWrappers(Wrapper text, NumberWrapper number) {

        public Wrapper again(NumberWrapper other) {
            return text;
        }
    }

    private enum Color {
        RED,
        GREEN
    }
}
