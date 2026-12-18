package teamcity.coverage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class TestPlanReader {
    private static final String SEPARATOR = ";";
    private static final int COLUMNS = 6;

    public static List<PlanEndpoint> read(Path csv) throws IOException {
        return Files.readAllLines(csv, StandardCharsets.UTF_8).stream()
                .skip(1)                                  // заголовок
                .filter(line -> !line.isBlank())
                .map(line -> toPlanEndpoint(line, csv))
                .toList();
    }

    private static PlanEndpoint toPlanEndpoint(String line, Path csv) {
        String[] c = line.split(SEPARATOR, -1);
        if (c.length != COLUMNS) {
            throw new IllegalStateException("Ожидалось " + COLUMNS + " колонок в " + csv + ": " + line);
        }
        return new PlanEndpoint(c[0], c[1], c[2], c[3], c[4], c[5]);
    }
}
