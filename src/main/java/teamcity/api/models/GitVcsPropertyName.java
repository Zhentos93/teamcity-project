package teamcity.api.models;

import lombok.Getter;

@Getter
public enum GitVcsPropertyName {
    URL("url"),
    BRANCH("branch"),
    AUTH_METHOD("authMethod");

    private final String value;

    GitVcsPropertyName(String value) {
        this.value = value;
    }
}
