package teamcity.api.models;

public final class ErrorMessages {
    private static final String ALREADY_EXISTS = "already exists";
    private static final String QUOTE = "'";

    private ErrorMessages() {
    }

    public static boolean isDuplicateNameError(String message, String name) {
        return message != null
                && message.contains(QUOTE + name + QUOTE)
                && message.contains(ALREADY_EXISTS);
    }
}
