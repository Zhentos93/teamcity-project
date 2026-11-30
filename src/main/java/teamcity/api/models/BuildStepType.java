package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonValue;

public enum BuildStepType {
    MAVEN("Maven"),
    COMMAND_LINE("simpleRunner");

    private final String value;

    BuildStepType(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }
}
