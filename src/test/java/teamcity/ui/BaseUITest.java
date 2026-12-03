package teamcity.ui;

import com.codeborne.selenide.Configuration;
import com.codeborne.selenide.Selenide;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import teamcity.api.BaseApiTest;
import teamcity.api.configs.Config;

import java.util.Map;

public class BaseUITest extends BaseApiTest {

    //TODO: Настройка селеноида
    @BeforeAll
    static void setUpBrowser() {
        Configuration.baseUrl = Config.uiBaseUrl();
        Configuration.browser = Config.browser();
        Configuration.browserSize = Config.browserSize();
        Configuration.timeout = Config.uiTimeout();

        Configuration.browserCapabilities.setCapability(
                "selenoid:options",
                Map.of("enableVNC", true, "enableLog", true)
        );
    }

    @AfterEach
    void closeBrowser() {
        Selenide.closeWebDriver();
    }
}
