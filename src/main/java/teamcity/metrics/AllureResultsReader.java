package teamcity.metrics;

import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public class AllureResultsReader {
    private final ObjectMapper mapper = new ObjectMapper();

    public List<AllureResult> read(Path dir) throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files
                    .filter(p -> p.getFileName()
                            .toString()
                            .endsWith("-result.json"))
                    .map(p -> mapper.readValue(p.toFile(), AllureResult.class))
                    .toList();
        }
    }
}
