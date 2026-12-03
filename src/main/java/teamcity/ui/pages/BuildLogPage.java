package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;

import java.time.Duration;

import static com.codeborne.selenide.Selenide.$;

public class BuildLogPage extends BasePage<BuildLogPage> {
    private String buildTypeId;
    private int buildId;
    private final SelenideElement pageContent = $("body");
    private final SelenideElement expandAllButton = $("[data-test-full-build-log='expand']");

    @Override
    public String url() {
        return "/buildConfiguration/" + buildTypeId + "/" + buildId;
    }

    @Override
    public BuildLogPage checkItIsCorrectPage() {
        pageContent.shouldHave(Condition.text("Build Log"));
        return this;
    }

    public BuildLogPage expandAllMessages() {
        expandAllButton.click();
        return this;
    }

    public BuildLogPage awaitOutput(String expectedOutput, Duration timeout) {
        pageContent.shouldHave(Condition.text("Build Log"), timeout);
        pageContent.shouldHave(Condition.text(expectedOutput), timeout);
        return this;
    }
}
