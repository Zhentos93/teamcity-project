package teamcity.api.models.comparison;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.zip.ZipFile;

import static org.assertj.core.api.Assertions.assertThat;

public final class JarAssertions {
    private JarAssertions() {
    }

    /**
     * Проверяет наличие JAR и текстовой записи с ожидаемым содержимым UTF-8.
     */
    public static void assertContainsTextEntry(Path archive, String entryName, String expectedContent)
            throws IOException {
        assertThat(archive).as("Скачанный JAR").isRegularFile();
        try (ZipFile jar = new ZipFile(archive.toFile())) {
            var entry = jar.getEntry(entryName);
            assertThat(entry).as("Запись %s в JAR %s", entryName, archive).isNotNull();
            try (var content = jar.getInputStream(entry)) {
                assertThat(new String(content.readAllBytes(), StandardCharsets.UTF_8))
                        .as("Содержимое %s в JAR %s", entryName, archive)
                        .isEqualTo(expectedContent);
            }
        }
    }
}
