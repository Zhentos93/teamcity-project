package teamcity.api.storage;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum CleanupResource {
    USER("user");

    private final String value;

    public String describe(String name) {
        return value + " " + name;
    }
}
