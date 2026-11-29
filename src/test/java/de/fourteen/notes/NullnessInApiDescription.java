package de.fourteen.notes;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.models.media.Schema;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

/**
 * Puts what NullAway knows into the description of the API: every component of a record is
 * required, and one marked {@code @Nullable} may be {@code null}. Without it springdoc marks every
 * property optional and the generated frontend types say nothing about null.
 */
@TestConfiguration
class NullnessInApiDescription {

    @Bean
    @SuppressWarnings("rawtypes") // swagger's Schema is raw by its own design
    OpenApiCustomizer nullnessOfRecords() {
        Map<String, Class<?>> records = records();
        return openApi ->
                openApi.getComponents()
                        .getSchemas()
                        .forEach((name, schema) -> {
                            Class<?> type = records.get(name);
                            if (type != null) {
                                describe(type, schema);
                            }
                        });
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void describe(Class<?> type, Schema schema) {
        List<String> required = new ArrayList<>();
        for (RecordComponent component : type.getRecordComponents()) {
            String name = jsonName(component);
            required.add(name);
            boolean nullable = component.getAnnotatedType().isAnnotationPresent(Nullable.class);
            Schema property =
                    schema.getProperties() == null
                            ? null
                            : (Schema) schema.getProperties().get(name);
            if (nullable && property != null) {
                property.addType("null");
            }
        }
        schema.setRequired(required);
    }

    /** The name in the JSON: that of {@code @JsonProperty}, else of the component. */
    private static String jsonName(RecordComponent component) {
        JsonProperty renamed = component.getAccessor().getAnnotation(JsonProperty.class);
        return renamed == null || renamed.value().isEmpty() ? component.getName() : renamed.value();
    }

    /** The records of the application by simple name; the names of the schemas are those. */
    private static Map<String, Class<?>> records() {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(Record.class));
        Map<String, Class<?>> records = new HashMap<>();
        scanner.findCandidateComponents("de.fourteen.notes").stream()
                .filter(definition -> definition.getBeanClassName() != null)
                .forEach(definition -> {
                    try {
                        Class<?> type = Class.forName(definition.getBeanClassName());
                        records.put(type.getSimpleName(), type);
                    } catch (ClassNotFoundException e) {
                        throw new IllegalStateException(e);
                    }
                });
        return records;
    }
}
