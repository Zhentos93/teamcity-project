package teamcity.api.models;

/** Готовые скрипты для шага Command Line. */
public enum CommandLineScript {
    SUCCESS("echo hello"),
    FAILURE("exit 1");

    private final String content;

    CommandLineScript(String content) {
        this.content = content;
    }

    public String getContent() {
        return content;
    }
}