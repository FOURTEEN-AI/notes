package de.fourteen.notes.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * A rule of object calisthenics for the domain, checked on the compiled classes: a class with a
 * collection has no other field (first-class collections). There is no list of exceptions; where a
 * class needs a collection next to something else, the collection gets a class of its own.
 */
class DomainTypesTest {

    private static final Path SOURCES = Path.of("src/main/java/de/fourteen/notes/domain");

    @Test
    void a_class_with_a_collection_has_no_other_field() throws IOException {
        assertThat(domainClasses()).flatExtracting(DomainTypesTest::collectionViolations).isEmpty();
    }

    @Test
    void the_rule_flags_a_collection_next_to_another_field() {
        assertThat(collectionViolations(ListAndText.class)).hasSize(1);
        assertThat(collectionViolations(TwoLists.class)).hasSize(1);
        assertThat(collectionViolations(MapAndNumber.class)).hasSize(1);
        assertThat(collectionViolations(ArrayAndText.class)).hasSize(1);
    }

    @Test
    void the_rule_allows_a_class_that_only_wraps_its_collection() {
        assertThat(collectionViolations(OnlyList.class)).isEmpty();
        assertThat(collectionViolations(TextOnly.class)).isEmpty();
    }

    /** One finding per class that has a collection and one more field of any kind. */
    private static List<String> collectionViolations(Class<?> type) {
        List<Field> fields =
                Arrays.stream(type.getDeclaredFields())
                        .filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
                        .toList();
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

    private static boolean isCollection(Class<?> type) {
        return Collection.class.isAssignableFrom(type)
                || Map.class.isAssignableFrom(type)
                || type.isArray();
    }

    /** All classes of the domain package, found by their source files. */
    private static List<Class<?>> domainClasses() throws IOException {
        try (Stream<Path> files = Files.list(SOURCES)) {
            return files.map(p -> p.getFileName().toString())
                    .filter(name -> name.endsWith(".java") && !name.equals("package-info.java"))
                    .map(name -> name.substring(0, name.length() - ".java".length()))
                    .<Class<?>>map(name -> {
                        try {
                            return Class.forName("de.fourteen.notes.domain." + name);
                        } catch (ClassNotFoundException e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .toList();
        }
    }

    private record ListAndText(String text, List<String> values) {}

    private record TwoLists(List<String> first, List<String> second) {}

    private record MapAndNumber(int number, Map<String, String> values) {}

    private record ArrayAndText(String text, String[] values) {}

    private record OnlyList(List<String> values) {}

    private record TextOnly(String text) {}
}
