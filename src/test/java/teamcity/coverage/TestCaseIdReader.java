package teamcity.coverage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.nio.file.Path;
import java.util.stream.Stream;

public class TestCaseIdReader {
    private static final Pattern STORY = Pattern.compile("@Story\\(\"([A-Z]+-\\d+)[a-z]?\"\\)");

    public static Set<String> read(Path apiTestsDir) throws IOException {
        try (Stream<Path> files = Files.walk(apiTestsDir)) {
            return files
                    .filter(path -> path.toString().endsWith(".java"))
                    .map(TestCaseIdReader::readFile)
                    .flatMap(text -> STORY.matcher(text).results())
                    .map(match -> match.group(1))
                    .collect(Collectors.toCollection(java.util.TreeSet::new));
        }
    }

    private static String readFile(Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось прочитать " + path, e);
        }
    }
}
