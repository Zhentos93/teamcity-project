package teamcity.coverage;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class SwaggerReader {
    /**
     * ключ эндпоинта -> описание из Swagger (summary)
     */
    public static Map<EndpointKey, String> readSummaries(Path swaggerJson) {
        JsonNode root = new ObjectMapper().readTree(swaggerJson.toFile());
        Map<EndpointKey, String> summaries = new HashMap<>();
        for (var path : root.path("paths").properties()) {
            for (var method : path.getValue().properties()) {
                summaries.put(EndpointKey.of(method.getKey(), path.getKey()),
                        method.getValue().path("summary").asString(""));
            }
        }
        return summaries;
    }
}
