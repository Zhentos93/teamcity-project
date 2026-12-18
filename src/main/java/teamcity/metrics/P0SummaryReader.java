package teamcity.metrics;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import tools.jackson.databind.ObjectMapper;

public class P0SummaryReader {
    private final ObjectMapper mapper = new ObjectMapper();

    public Optional<P0Summary> read(Path file) {
        if (!Files.exists(file)) {
            System.out.println("P0 summary not found: " + file + " (coverage will be skipped)");
            return Optional.empty();
        }
        return Optional.of(mapper.readValue(file.toFile(), P0Summary.class));
    }
}
