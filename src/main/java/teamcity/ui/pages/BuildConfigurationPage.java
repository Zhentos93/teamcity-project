package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Selectors.byText;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.webdriver;
import static com.codeborne.selenide.WebDriverConditions.urlContaining;

public class BuildConfigurationPage extends BasePage<BuildConfigurationPage> {

    private final SelenideElement pageTitle = $("[class*='BuildTypePageHeader-module__heading']");
    private final SelenideElement runButton = $("[data-test='run-build']");
    private final SelenideElement editSettingsLink = $("a[href*='/admin/editBuild.html']");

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
        runButton.shouldNotBe(Condition.visible);
        return this;
    }

    public BuildConfigurationPage checkEditSettingsIsNotShown() {
        editSettingsLink.shouldNotBe(Condition.visible);
        return this;
    }
}
