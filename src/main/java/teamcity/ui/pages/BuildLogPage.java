package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.ElementsCollection;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;

import java.time.Duration;

import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;
import static teamcity.ui.support.UiTimeouts.PAGE_READY;

public class BuildLogPage extends BasePage<BuildLogPage> {
    private final SelenideElement selectedBuildLogTab =
            $("a[data-test='ring-link'][href*='buildTab=log'][data-test-selected='true']");
    private final SelenideElement expandAllButton = $("[data-test-full-build-log='expand']");
    private final SelenideElement scrollToEndButton =
            $("[data-test='build-log-navigation-button'][aria-label='To bottom']");
    private final ElementsCollection logMessages = $$("[data-test='log-message-text']");

    @Override
    public String url() {
        return BuildConfigurationPage.PATH;
    }

    public BuildLogPage open(String buildTypeId, int buildId) {
        Selenide.open(url() + buildTypeId + "/" + buildId);
        return this;
    }

    @Override
    public BuildLogPage checkItIsCorrectPage() {
        selectedBuildLogTab.shouldBe(Condition.visible);
        return this;
    }

    public BuildLogPage expandAllMessages() {
        expandAllButton.click();
        return this;
    }

    public BuildLogPage scrollToEnd() {
        scrollToEndButton.shouldBe(Condition.visible, PAGE_READY).click();
        return this;
    }

    public BuildLogPage awaitOutput(String expectedOutput, Duration timeout) {
        logMessages.findBy(Condition.exactText(expectedOutput)).shouldBe(Condition.visible, timeout);
        return this;
    }

    public BuildLogPage awaitOutputContaining(String expectedOutput, Duration timeout) {
        logMessages.findBy(Condition.text(expectedOutput)).shouldBe(Condition.visible, timeout);
        return this;
    }
}
