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

    public static String browser() {
        return required("browser");
    }

    public static String browserSize() {
        String browserSize = PROPERTIES.getProperty("browser.size");
        return browserSize == null || browserSize.isBlank()
                ? required("browserSize")
                : browserSize.trim();
    }

    public static String uiBaseUrl() {
        return required("uiBaseUrl");
    }

    public static String getProperty(String key) {
        return required(key);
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

    private static String required(String key) {
        String value = PROPERTIES.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(key + " is required in " + CONFIG_FILE);
        }
        return value.trim();
    }

    private static String removeTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
