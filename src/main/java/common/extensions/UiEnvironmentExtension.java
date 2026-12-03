package common.extensions;

import com.codeborne.selenide.Configuration;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import teamcity.api.configs.Config;

import java.util.Map;

/**
 * Настраивает Selenide перед каждым тестом из Config: адрес TeamCity, браузер, размер окна.
 * Должно стоять в BaseUITest первым: остальные расширения открывают браузер,
 * и настройки к этому моменту уже должны быть применены.
 */
public class UiEnvironmentExtension implements BeforeEachCallback {

    @Override
    public void beforeEach(ExtensionContext context) {
        Configuration.baseUrl = Config.uiBaseUrl();
        Configuration.browser = Config.uiBrowser();
        Configuration.browserSize = Config.uiBrowserSize();
        Configuration.headless = Config.uiHeadless();
        Configuration.timeout = 10_000;

        // удалённый браузер (Selenoid): адрес сервера и его настройки сессии
        if (!Config.uiRemote().isBlank()) {
            Configuration.remote = Config.uiRemote();
            Configuration.browserCapabilities.setCapability("selenoid:options",
                    Map.of("enableVNC", Config.uiVnc(), "enableLog", true));
        }
    }
}
