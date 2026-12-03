package teamcity.api.models;

import com.fasterxml.jackson.annotation.JsonValue;

public enum BuildTriggerType {
    VCS("vcsTrigger");

    private final String value;

    BuildTriggerType(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }
}
