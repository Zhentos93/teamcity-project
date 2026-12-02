package teamcity.ui;

import com.codeborne.selenide.Configuration;
import com.codeborne.selenide.Selenide;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import teamcity.api.BaseApiTest;
import teamcity.api.configs.Config;

public class BaseUITest extends BaseApiTest {

    @BeforeAll
    static void setUpBrowser() {
        Configuration.baseUrl = Config.baseUrl();
        Configuration.browser = Config.browser();
        Configuration.browserSize = Config.browserSize();
    }

    @AfterEach
    void closeBrowser() {
        Selenide.closeWebDriver();
    }
}
