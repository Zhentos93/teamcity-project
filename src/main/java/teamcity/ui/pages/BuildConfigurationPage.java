package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;

import java.time.Duration;

import static com.codeborne.selenide.Selenide.$;

public class BuildConfigurationPage extends BasePage<BuildConfigurationPage> {

    private final SelenideElement pageTitle = $("[class*='BuildTypePageHeader-module__heading']");
    private final SelenideElement runBuildButton = $("[data-test='run-build']");
    private final SelenideElement editSettingsLink = $("a[href*='/admin/editBuild.html']");
    private final SelenideElement pageContent = $("body");

    @Override
    public String url() {
        return "/buildConfiguration/";
    }

    public BuildConfigurationPage open(String buildTypeId) {
        return Selenide.open(url() + buildTypeId, BuildConfigurationPage.class);
    }

    @Override
    public BuildConfigurationPage checkItIsCorrectPage() {
        pageTitle.shouldBe(Condition.visible);
        return this;
    }

    public BuildConfigurationPage checkBuildTypeNameIs(String name) {
        pageTitle.shouldHave(Condition.text(name));
        return this;
    }

    public BuildConfigurationPage checkRunButtonIsNotShown() {
        runBuildButton.shouldNotBe(Condition.visible);
        return this;
    }

    public BuildConfigurationPage checkEditSettingsIsNotShown() {
        editSettingsLink.shouldNotBe(Condition.visible);
        return this;
    }

    public BuildConfigurationPage runBuild() {
        runBuildButton.click();
        return this;
    }

    public BuildConfigurationPage awaitStatus(BuildStatus status, Duration timeout) {
        pageContent.shouldHave(Condition.text(status.getLabel()), timeout);
        return this;
    }

    public BuildConfigurationPage awaitFailureReason(Duration timeout) {
        pageContent.shouldHave(Condition.matchText("(?is).*(exit|code 1).*"), timeout);
        return this;
    }
}
