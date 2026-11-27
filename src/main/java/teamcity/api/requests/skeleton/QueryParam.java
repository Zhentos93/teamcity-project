package teamcity.api.requests.skeleton;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum QueryParam {
    FIELDS("fields"),
    LOCATOR("locator");

    private final String value;
}
