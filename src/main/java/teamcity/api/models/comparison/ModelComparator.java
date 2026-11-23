package teamcity.api.models.comparison;

import teamcity.api.models.comparison.ModelComparisonConfigLoader.ComparisonRule;
import teamcity.api.models.comparison.ModelComparisonConfigLoader.FieldMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class ModelComparator {

    private ModelComparator() {
    }

    static List<String> compare(ComparisonRule rule, Object expected, Object actual) {
        List<String> differences = new ArrayList<>();
        checkType("expected model", rule.expectedType(), expected, differences);
        checkType("actual model", rule.actualType(), actual, differences);
        if (!differences.isEmpty()) {
            return differences;
        }

        for (FieldMapping mapping : rule.fields()) {
            Object expectedValue = mapping.expected().read(expected);
            Object actualValue = mapping.actual().read(actual);

            if (expectedValue == null || actualValue == null || !Objects.deepEquals(expectedValue, actualValue)) {
                differences.add("%s -> %s: expected %s, actual %s%s".formatted(
                        mapping.expected().name(),
                        mapping.actual().name(),
                        describe(expectedValue),
                        describe(actualValue),
                        expectedValue == null || actualValue == null ? " (field value is required)" : ""
                ));
            }
        }
        return differences;
    }

    private static void checkType(String side, Class<?> type, Object model, List<String> differences) {
        if (!type.isInstance(model)) {
            String actualType = model == null ? "null" : model.getClass().getName();
            differences.add("%s must be %s, received %s".formatted(side, type.getName(), actualType));
        }
    }

    private static String describe(Object value) {
        return value == null ? "<null>" : "<%s> (%s)".formatted(value, value.getClass().getSimpleName());
    }
}
