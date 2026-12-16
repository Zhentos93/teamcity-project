package teamcity.api.models.comparison;

import org.assertj.core.api.SoftAssertions;

import java.util.List;
import java.util.Objects;

public final class ModelAssertions {

    private static final ModelComparisonConfigLoader RULES =
            new ModelComparisonConfigLoader();

    private final SoftAssertions softly;

    public ModelAssertions(SoftAssertions softly) {
        this.softly = Objects.requireNonNull(
                softly,
                "soft assertions are required"
        );
    }

    public void assertThatModels(
            ModelComparisonRule rule,
            Object expected,
            Object actual
    ) {
        String ruleName = rule.getValue();

        List<String> differences = ModelComparator.compare(
                RULES.getRule(ruleName),
                expected,
                actual
        );

        if (!differences.isEmpty()) {
            softly.fail(
                    "[%s] Model comparison failed:%n%s",
                    ruleName,
                    String.join(System.lineSeparator(), differences)
            );
        }
    }
}
