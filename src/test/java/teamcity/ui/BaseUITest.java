package teamcity.ui;

import com.codeborne.selenide.Configuration;
import com.codeborne.selenide.Selenide;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import teamcity.api.BaseApiTest;
import teamcity.api.configs.Config;

public abstract class BaseUITest extends BaseApiTest {

    @BeforeAll
    static void configureBrowser() {
        Configuration.baseUrl = Config.baseUrl();
    }

    @AfterEach
    void closeBrowser() {
        Selenide.closeWebDriver();
    }
}