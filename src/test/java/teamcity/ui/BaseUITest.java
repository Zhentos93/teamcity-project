package teamcity.ui;

import com.codeborne.selenide.Configuration;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.logevents.SelenideLogger;
import common.extensions.AdminSessionExtension;
import io.qameta.allure.selenide.AllureSelenide;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.extension.ExtendWith;
import org.openqa.selenium.MutableCapabilities;
import org.openqa.selenium.chrome.ChromeDriverService;
import teamcity.api.BaseApiTest;
import teamcity.api.configs.Config;

import java.util.Map;

// Расширение входа подключено здесь и срабатывает для каждого теста наследников.
// @AdminSession включает вход системного администратора; @WithUser(login = true) — вход созданного пользователя.
// @WithProject и @WithBuildType подключают свои расширения подготовки через API.
// Порядок: настройки браузера (один раз на класс) -> вход в браузере (перед каждым тестом).
// Данные для сценария готовим через API (@WithProject, @WithBuildType), очистка в BaseApiTest.
@ExtendWith(AdminSessionExtension.class)
public abstract class BaseUITest extends BaseApiTest {

    // настройки Selenide из Config: адрес TeamCity, браузер, размер окна, удалённый браузер (Selenoid)
    @BeforeAll
    static void configureBrowser() {
        Configuration.baseUrl = Config.uiBaseUrl();
        Configuration.browser = Config.browser();
        Configuration.browserSize = Config.browserSize();
        Configuration.headless = Config.uiHeadless();
        Configuration.timeout = Config.uiTimeout();
        SelenideLogger.addListener("AllureSelenide", new AllureSelenide());

        if (Config.uiRemote().isBlank() && !Config.chromeDriverPath().isBlank()) {
            System.setProperty(ChromeDriverService.CHROME_DRIVER_EXE_PROPERTY, Config.chromeDriverPath());
        }

        if (!Config.uiRemote().isBlank()) {
            Configuration.remote = Config.uiRemote();
            Configuration.browserCapabilities = new MutableCapabilities();
            Configuration.browserCapabilities.setCapability("selenoid:options",
                    Map.of("enableVNC", Config.uiVnc(), "enableLog", true));
        }
    }

    // чистое состояние браузера для каждого теста: иначе остаётся сессия прошлого теста
    @AfterEach
    public void closeBrowser() {
        Selenide.closeWebDriver();
    }
}
