package teamcity.api.models;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum BuildState {
    QUEUED("queued"),
    FINISHED("finished");

    private final String value;
}
