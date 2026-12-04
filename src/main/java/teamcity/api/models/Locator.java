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
    START("start:");

    private final String value;

    public String of(String target) {
        return value + target;
    }
}
