package teamcity.api.models;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum BuildStatus {
    SUCCESS("SUCCESS"),
    FAILURE("FAILURE"),
    UNKNOWN("UNKNOWN");

    private final String value;
}
