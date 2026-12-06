package teamcity.coverage;

import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Set;
import java.util.TreeSet;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

public class CoverageOutputReader {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** ключ эндпоинта -> коды ответов, которые получили тесты */
    public static Map<EndpointKey, Set<String>> read(Path outputDir) throws IOException {
        Map<EndpointKey, Set<String>> calls = new HashMap<>();
        try (Stream<Path> files = Files.list(outputDir)) {
            files.filter(f -> f.toString().endsWith(".json"))
                    .forEach(f -> addCalls(MAPPER.readTree(f.toFile()), calls));
        }
        return calls;
    }

    private static void addCalls(JsonNode root, Map<EndpointKey, Set<String>> calls) {
        for (var path : root.path("paths").properties()) {
            for (var method : path.getValue().properties()) {
                EndpointKey key = EndpointKey.of(method.getKey(), path.getKey());
                Set<String> codes = calls.computeIfAbsent(key, k -> new TreeSet<>());
                method.getValue().path("responses").propertyNames().forEach(codes::add);
            }
        }
    }
}
