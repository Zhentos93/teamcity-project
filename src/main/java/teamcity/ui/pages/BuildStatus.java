package teamcity.ui.pages;

import lombok.Getter;

@Getter
public enum BuildStatus {
    SUCCESS("Success"),
    FAILURE("Exit code 1");

    private final String label;

    BuildStatus(String label) {
        this.label = label;
    }
}
