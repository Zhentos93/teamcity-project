package teamcity.ui.support;

import com.codeborne.selenide.SelenideElement;
import org.openqa.selenium.Cookie;
import teamcity.api.configs.Config;
import teamcity.api.requests.steps.UserSteps;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static com.codeborne.selenide.WebDriverRunner.getWebDriver;

public final class BrowserFileDownloader {
    private static final Duration DOWNLOAD_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    private BrowserFileDownloader() {
    }

    /**
     * Скачивает файл по ссылке с использованием браузерной сессии.
     * Удалённая загрузка заменяет адрес UI на адрес TeamCity, доступный тестам.
     */
    public static Path download(SelenideElement link, String fileName, Path destination) throws IOException {
        Files.createDirectories(destination);
        Path target = destination.resolve(fileName);
        if (Config.uiRemote().isBlank()) {
            return downloadLocal(link, target);
        }
        return downloadRemote(URI.create(link.getAttribute("href")), URI.create(Config.uiBaseUrl()),
                URI.create(Config.baseUrl()), getWebDriver().manage().getCookieNamed(UserSteps.SESSION_COOKIE), target);
    }

    private static Path downloadLocal(SelenideElement link, Path target) throws IOException {
        return Files.copy(link.download().toPath(), target);
    }

    private static Path downloadRemote(URI href, URI uiBase, URI apiBase, Cookie session, Path target) throws IOException {
        URI download = resolveDownloadUri(href, uiBase, apiBase);
        if (session == null || !UserSteps.SESSION_COOKIE.equals(session.getName())
                || session.getValue() == null || session.getValue().isBlank()) {
            throw new IllegalStateException("В браузере отсутствует сессионная cookie TeamCity");
        }
        try (HttpClient client = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build()) {
            HttpResponse<byte[]> response = client.send(HttpRequest.newBuilder(download)
                    .timeout(DOWNLOAD_TIMEOUT)
                    .header("Cookie", session.getName() + "=" + session.getValue())
                    .GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) {
                throw new IOException("Скачивание артефакта вернуло HTTP " + response.statusCode());
            }
            return Files.write(target, response.body());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Скачивание артефакта прервано", interrupted);
        }
    }

    private static URI resolveDownloadUri(URI href, URI uiBase, URI apiBase) {
        if (!sameOrigin(href, uiBase)) {
            throw new IllegalStateException("Ссылка артефакта не принадлежит настроенному адресу UI TeamCity");
        }
        String path = href.getRawPath() + (href.getRawQuery() == null ? "" : "?" + href.getRawQuery());
        URI download = apiBase.resolve(path);
        if (!sameOrigin(download, apiBase)) {
            throw new IllegalStateException("Итоговый адрес скачивания не принадлежит настроенному TeamCity");
        }
        return download;
    }

    private static boolean sameOrigin(URI address, URI base) {
        return address.getScheme() != null && base.getScheme() != null
                && ("http".equalsIgnoreCase(base.getScheme()) || "https".equalsIgnoreCase(base.getScheme()))
                && address.getScheme().equalsIgnoreCase(base.getScheme())
                && address.getHost() != null && base.getHost() != null
                && address.getHost().equalsIgnoreCase(base.getHost())
                && address.getUserInfo() == null && base.getUserInfo() == null
                && effectivePort(address) == effectivePort(base);
    }

    private static int effectivePort(URI address) {
        return address.getPort() == -1 ? ("https".equalsIgnoreCase(address.getScheme()) ? 443 : 80) : address.getPort();
    }
}
