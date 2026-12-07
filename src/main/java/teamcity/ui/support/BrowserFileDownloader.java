package teamcity.ui.support;

import com.codeborne.selenide.SelenideElement;
import teamcity.api.configs.Config;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.codeborne.selenide.WebDriverRunner.getWebDriver;

public final class BrowserFileDownloader {
    private static final Duration DOWNLOAD_TIMEOUT = Duration.ofSeconds(30);

    private BrowserFileDownloader() {
    }

    /**
     * Скачивает файл по ссылке с использованием браузерной сессии.
     * Для удалённого браузера заменяет адрес UI на доступный тестам адрес TeamCity,
     * сохраняя путь и параметры ссылки.
     */
    public static Path download(SelenideElement link, String fileName, Path destination) throws IOException {
        Files.createDirectories(destination);
        Path target = destination.resolve(fileName);
        if (Config.uiRemote().isBlank()) {
            Files.copy(link.download().toPath(), target);
        } else {
            URI href = URI.create(link.getAttribute("href"));
            URI ui = URI.create(Config.uiBaseUrl());
            if (!Objects.equals(
                    href.getScheme(),
                    ui.getScheme())
                    || !Objects.equals(href.getAuthority(),
                    ui.getAuthority()))
            {
                throw new IllegalStateException("Artifact link does not belong to the configured TeamCity UI");
            }
            String path = href.getRawPath() + (href.getRawQuery() == null ? "" : "?" + href.getRawQuery());
            URI download = URI.create(Config.baseUrl())
                    .resolve(path);
            String cookies = getWebDriver()
                    .manage()
                    .getCookies()
                    .stream()
                    .map(cookie -> cookie.getName() + "=" + cookie.getValue())
                    .collect(Collectors.joining("; "));
            try (HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .build()) {
                HttpResponse<byte[]> response = client.send(
                        HttpRequest.newBuilder(download)
                                .timeout(DOWNLOAD_TIMEOUT)
                                .header("Cookie", cookies)
                                .GET()
                                .build(),
                        HttpResponse.BodyHandlers.ofByteArray()
                );
                if (response.statusCode() != 200) {
                    throw new IOException("Artifact download returned HTTP " + response.statusCode());
                }
                Files.write(target, response.body());
            } catch (InterruptedException interrupted) {
                Thread.currentThread()
                        .interrupt();
                throw new IOException("Artifact download interrupted", interrupted);
            }
        }
        return target;
    }
}
