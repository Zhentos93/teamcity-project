package teamcity.api.models;

import lombok.Getter;

/**
 * Готовые скрипты для шага Command Line.
 */
@Getter
public enum CommandLineScript {
    SUCCESS("echo hello"),
    FAILURE("exit 1");

    private final String content;

    CommandLineScript(String content) {
        this.content = content;
    }
}
