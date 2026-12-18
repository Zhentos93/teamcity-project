package teamcity.api.models;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum Locator {
    USERNAME("username:"),
    ID("id:"),
    NAME("name:"),
    PROJECT("p:"),
    BUILD_TYPE("buildType:"),
    RUNNING("running:"),
    DEFAULT_FILTER("defaultFilter:"),
    START("start:");

    private final String value;

    public String of(String target) {
        return value + target;
    }

    /**
     * Формирует вложенный локатор, например buildType:(id:MyBuild).
     */
    public String of(Locator nested, String target) {
        return of("(" + nested.of(target) + ")");
    }
}
