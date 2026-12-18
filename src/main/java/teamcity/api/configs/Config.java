package teamcity.api.configs;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class Config {
    private static final String CONFIG_FILE = "config.properties";
    private static final Properties PROPERTIES = loadProperties();

    private Config() {
    }

    public static String baseUrl() {
        return removeTrailingSlash(required("teamcity.baseUrl"));
    }

    public static String apiBaseUrl() {
        return baseUrl() + "/app/rest";
    }

    // Адрес TeamCity, как его видит браузер. Обычно совпадает с baseUrl, но если браузер работает в Docker (Selenoid),
    // localhost для него - это сам контейнер, и нужен адрес вида http://host.docker.internal:8111
    public static String uiBaseUrl() {
        return optional("teamcity.uiBaseUrl", baseUrl());
    }

    // UI-настройки необязательные: если ключа нет в config.properties, берётся значение по умолчанию
    public static String browser() {
        return optional("browser", "chrome");
    }

    public static String browserSize() {
        return optional("browser.size", "1920x1080");
    }

    public static String chromeDriverPath() {
        return optional("webdriver.chrome.driver", "");
    }

    // сколько Selenide ждёт появления элемента, в миллисекундах
    public static long uiTimeout() {
        return Long.parseLong(optional("ui.timeout", "10000"));
    }

    public static boolean uiHeadless() {
        return Boolean.parseBoolean(optional("browser.headless", "false"));
    }

    // включить VNC в Selenoid, чтобы смотреть выполнение теста в Selenoid UI (http://localhost:8080)
    public static boolean uiVnc() {
        return Boolean.parseBoolean(optional("browser.vnc", "false"));
    }

    // адрес удалённого браузера (Selenoid и т.п.); пусто = запускать Chrome локально
    public static String uiRemote() {
        return optional("browser.remote", "");
    }

    public static String adminUsername() {
        return required("admin.username");
    }

    public static String adminPassword() {
        return required("admin.password");
    }

    public static String agentName() {
        return required("agent.name");
    }

    public static String buildAgentName() {
        return required("agent.build.name");
    }

    public static String testGitRepositoryUrl() {
        return required("teamcity.test.git.url");
    }

    public static String testGitBranch() {
        return required("teamcity.test.git.branch");
    }

    private static Properties loadProperties() {
        Properties properties = new Properties();

        try (InputStream input = Config.class.getClassLoader().getResourceAsStream(CONFIG_FILE)) {

            if (input == null) {
                throw new IllegalStateException(CONFIG_FILE + " not found in resources");
            }

            properties.load(input);
            return properties;
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to load " + CONFIG_FILE, exception);
        }
    }

    // Приоритет значения: 1) системное свойство (-Dadmin.password=...),
    // 2) переменная окружения (admin.password -> ADMIN_PASSWORD), 3) config.properties.
    // Так в Docker и CI секреты и адреса передаются снаружи, а не лежат в файле.
    private static String lookup(String key) {
        String systemValue = System.getProperty(key);
        if (systemValue != null && !systemValue.isBlank()) {
            return systemValue.trim();
        }

        String envValue = System.getenv(key.toUpperCase().replace('.', '_'));
        if (envValue != null && !envValue.isBlank()) {
            return envValue.trim();
        }

        String fileValue = PROPERTIES.getProperty(key);

        return fileValue == null || fileValue.isBlank() ? null : fileValue.trim();
    }

    private static String required(String key) {
        String value = lookup(key);
        if (value == null) {
            throw new IllegalStateException(
                    key + " is required: set it in " + CONFIG_FILE + ", as -D" + key + " or as env " + key.toUpperCase()
                            .replace('.', '_')
            );
        }

        return value;
    }

    private static String optional(String key, String defaultValue) {
        String value = lookup(key);

        return value == null ? defaultValue : value;
    }

    private static String removeTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
