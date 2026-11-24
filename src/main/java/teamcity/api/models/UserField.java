package teamcity.api.models;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum UserField {

    USERNAME("username"),
    NAME("name"),
    EMAIL("email");

    private final String value;
}
