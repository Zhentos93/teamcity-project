package teamcity.api.models.ui;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum LoginMessage {
    INCORRECT_USERNAME_OR_PASSWORD("Incorrect username or password.");

    private final String text;
}
