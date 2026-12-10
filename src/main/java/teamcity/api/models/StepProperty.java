package teamcity.api.models;

import lombok.Getter;

/**
 * Имена свойств шагов сборки TeamCity.
 */
@Getter
public enum StepProperty {
    GOALS("goals"),
    RUNNER_ARGS("runnerArgs"),
    USE_CUSTOM_SCRIPT("use.custom.script"),
    SCRIPT_CONTENT("script.content");

    private final String key;

    StepProperty(String key) {
        this.key = key;
    }

    /**
     * StepProperty.GOALS.with("clean test") вместо new Property("goals", "clean test").
     */
    public Property with(String value) {
        return new Property(key, value);
    }
}
