package teamcity.ui.support;

import lombok.Getter;

@Getter
public enum BuildStatus {
    SUCCESS("Success", "success"),
    FAILURE("Failed", "failure");

    private final String label;
    private final String dataTestValue;

    BuildStatus(String label, String dataTestValue) {
        this.label = label;
        this.dataTestValue = dataTestValue;
    }
}
