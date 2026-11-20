package teamcity.api.models;

import lombok.*;

@Getter
@AllArgsConstructor
public enum BuildStatus {
    SUCCESS("SUCCESS"),
    FAILURE("FAILURE"),
    UNKNOWN("UNKNOWN");

    private final String value;
}
