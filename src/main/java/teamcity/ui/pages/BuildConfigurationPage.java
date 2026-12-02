package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;

import java.time.Duration;

import static com.codeborne.selenide.Selenide.$;

public class BuildConfigurationPage extends BasePage<BuildConfigurationPage> {
    private final SelenideElement runBuildButton = $("[data-test='run-build']");
    private final SelenideElement pageContent = $("body");

    public BuildConfigurationPage open(String buildTypeId) {
        return Selenide.open(url() + buildTypeId, BuildConfigurationPage.class);
    }

    @Override
    String url() {
        return "/buildConfiguration/";
    }

    public BuildConfigurationPage runBuild() {
        runBuildButton.click();
        return this;
    }

    public BuildConfigurationPage awaitStatus(BuildStatus status, Duration timeout) {
        pageContent.shouldHave(Condition.text(status.label()), timeout);
        return this;
    }

    public BuildConfigurationPage awaitFailureReason(Duration timeout) {
        pageContent.shouldHave(Condition.matchText("(?is).*(exit|code 1).*"), timeout);
        return this;
    }
}
