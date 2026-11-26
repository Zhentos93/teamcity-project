package teamcity.api.requests.skeleton;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum QueryParam {
    FIELDS("fields");

    private final String value;
}
