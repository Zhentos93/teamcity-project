package teamcity.metrics;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AllureResult(String uuid, String fullName, String name, String status,
                           Long start, Long stop, StatusDetails statusDetails, List<Label> labels) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Label(String name, String value) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record StatusDetails(String message) {
    }

    public String caseId() {
        if (labels == null) {
            return null;
        }
        return labels.stream()
                .filter(l -> "story".equals(l.name()))
                .map(Label::value)
                .findFirst()
                .orElse(null);
    }

    public String suite() {
        if (fullName == null) {
            return null;
        }
        if (fullName.startsWith("teamcity.api")) {
            return "api";
        }
        if (fullName.startsWith("teamcity.ui")) {
            return "ui";
        }
        return "other";
    }

    public Long durationMs() {
        return (start == null || stop == null) ? null : stop - start;
    }

    public String errorMessage() {
        return statusDetails == null ? null : statusDetails.message();
    }
}
