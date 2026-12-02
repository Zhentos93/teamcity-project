package teamcity.ui.pages;

public enum BuildStatus {
    SUCCESS("Success"),
    FAILURE("Exit code 1");

    private final String label;

    BuildStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
