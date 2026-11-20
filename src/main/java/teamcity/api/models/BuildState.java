package teamcity.api.models;

import lombok.*;

@Getter
@AllArgsConstructor
public enum BuildState {
    QUEUED("queued"),
    FINISHED("finished");

    private final String value;
}
