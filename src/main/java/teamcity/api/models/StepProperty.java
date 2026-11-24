package teamcity.api.models;

/** Имена свойств шагов сборки TeamCity. */
public enum StepProperty {
    GOALS("goals"),
    USE_CUSTOM_SCRIPT("use.custom.script"),
    SCRIPT_CONTENT("script.content");

    private final String key;

    StepProperty(String key) {
        this.key = key;
    }

    public String getKey() {
        return key;
    }

    /** StepProperty.GOALS.with("clean test") вместо new Property("goals", "clean test"). */
    public Property with(String value) {
        return new Property(key, value);
    }
}
