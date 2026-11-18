package teamcity.api.models;

public enum BuildStepType {
    MAVEN("Maven"),
    COMMAND_LINE("simpleRunner");

    private final String value;

    BuildStepType(String value) {
        this.value = value;
    }
}
