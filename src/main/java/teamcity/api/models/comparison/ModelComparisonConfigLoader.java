package teamcity.api.models.comparison;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class ModelComparisonConfigLoader {

    private static final String RESOURCE = "model-comparison.properties";
    private static final String MODEL_PACKAGE = "teamcity.api.models.";

    private final Map<String, ComparisonRule> rules;

    ModelComparisonConfigLoader() {
        try (InputStream input = ModelComparisonConfigLoader.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (input == null) {
                throw new IllegalStateException("Comparison rules file not found: " + RESOURCE);
            }
            rules = loadRules(new InputStreamReader(input, StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read " + RESOURCE, exception);
        }
    }

    ComparisonRule getRule(String name) {
        ComparisonRule rule = rules.get(name);
        if (rule == null) {
            throw new IllegalArgumentException("Unknown model comparison rule: " + name);
        }
        return rule;
    }

    static Map<String, ComparisonRule> loadRules(Reader reader) throws IOException {
        Properties properties = new Properties() {
            @Override
            public synchronized Object put(Object key, Object value) {
                if (containsKey(key)) {
                    throw new IllegalArgumentException("Duplicate model comparison rule: " + key);
                }
                return super.put(key, value);
            }
        };
        properties.load(reader);

        if (properties.isEmpty()) {
            throw new IllegalArgumentException("The model comparison rules file is empty");
        }

        Map<String, ComparisonRule> result = new HashMap<>();
        for (String name : properties.stringPropertyNames()) {
            try {
                result.put(name, parseRule(properties.getProperty(name)));
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("Invalid comparison rule " + name + ": "
                        + exception.getMessage(), exception);
            }
        }
        return Map.copyOf(result);
    }

    private static ComparisonRule parseRule(String definition) {
        String[] sections = definition.split(":", -1);
        if (sections.length != 2) {
            throw new IllegalArgumentException("Expected ExpectedModel -> ActualModel : field, other=target");
        }

        String[] classes = sections[0].split("->", -1);
        if (classes.length != 2) {
            throw new IllegalArgumentException("Expected two model types separated by ->");
        }

        Class<?> expectedType = resolveType(classes[0].trim());
        Class<?> actualType = resolveType(classes[1].trim());
        List<FieldMapping> fields = new ArrayList<>();

        for (String entry : sections[1].split(",", -1)) {
            String[] paths = entry.split("=", -1);
            if (paths.length > 2) {
                throw new IllegalArgumentException("Invalid field mapping: " + entry);
            }

            String expectedPath = paths[0].trim();
            String actualPath = paths[paths.length - 1].trim();
            FieldMapping mapping = new FieldMapping(
                    FieldPath.compile(expectedType, expectedPath),
                    FieldPath.compile(actualType, actualPath)
            );
            if (fields.contains(mapping)) {
                throw new IllegalArgumentException("Duplicate field mapping: " + entry);
            }
            fields.add(mapping);
        }
        return new ComparisonRule(expectedType, actualType, List.copyOf(fields));
    }

    private static Class<?> resolveType(String name) {
        String qualifiedName = name.contains(".") ? name : MODEL_PACKAGE + name;
        try {
            return Class.forName(qualifiedName, false, ModelComparisonConfigLoader.class.getClassLoader());
        } catch (ClassNotFoundException exception) {
            throw new IllegalArgumentException("Model class not found: " + qualifiedName, exception);
        }
    }

    record ComparisonRule(Class<?> expectedType, Class<?> actualType, List<FieldMapping> fields) {
    }

    record FieldMapping(FieldPath expected, FieldPath actual) {
    }

    record FieldPath(String name, List<Field> fields) {

        static FieldPath compile(Class<?> rootType, String name) {
            if (name.isBlank()) {
                throw new IllegalArgumentException("Field path must not be blank");
            }

            List<Field> fields = new ArrayList<>();
            Class<?> type = rootType;
            for (String segment : name.split("\\.", -1)) {
                Field field = findField(type, segment);
                if (Modifier.isStatic(field.getModifiers()) || !field.trySetAccessible()) {
                    throw new IllegalArgumentException("Cannot read model field " + name + " on " + rootType.getName());
                }
                fields.add(field);
                type = field.getType();
            }
            return new FieldPath(name, List.copyOf(fields));
        }

        private static Field findField(Class<?> type, String name) {
            for (Class<?> current = type; current != null; current = current.getSuperclass()) {
                try {
                    return current.getDeclaredField(name);
                } catch (NoSuchFieldException ignored) {
                    // The field may be declared in a parent model.
                }
            }
            throw new IllegalArgumentException("Field " + name + " not found on " + type.getName());
        }

        Object read(Object model) {
            Object value = model;
            for (Field field : fields) {
                if (value == null) {
                    return null;
                }
                try {
                    value = field.get(value);
                } catch (IllegalAccessException exception) {
                    throw new IllegalStateException("Cannot read model field " + name, exception);
                }
            }
            return value;
        }
    }
}
