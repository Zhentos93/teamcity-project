package teamcity.metrics;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record P0Summary(String status, int expected, Integer passed) {
    public int passedOrZero() {
        return passed == null ? 0 : passed;
    }
}
