package teamcity.ui;

import com.codeborne.selenide.logevents.SelenideLogger;
import io.qameta.allure.selenide.AllureSelenide;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

public final class AllureSelenideExtension implements BeforeEachCallback, AfterEachCallback {
    private static final String LISTENER_NAME = "AllureSelenide";

    @Override
    public void beforeEach(ExtensionContext context) {
        SelenideLogger.addListener(LISTENER_NAME, new AllureSelenide());
    }

    @Override
    public void afterEach(ExtensionContext context) {
        SelenideLogger.removeListener(LISTENER_NAME);
    }
}
