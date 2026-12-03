package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.Selectors;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Selenide.$;

public class BuildResultsPage extends BasePage<BuildResultsPage> {
    private final SelenideElement buildLogTab = $(Selectors.byText("Build Log"));

    //TODO: переделать через super.open() , buildTypeId и buildId хранить в полях ?
    public BuildResultsPage open(String buildTypeId, int buildId) {
        return Selenide.open(url() + buildTypeId + "/" + buildId, BuildResultsPage.class);
    }

    @Override
    public String url() {
        return "/buildConfiguration/";
    }

    @Override
    public BuildResultsPage checkItIsCorrectPage() {
        buildLogTab.shouldBe(Condition.visible);
        return this;
    }

    public BuildResultsPage openBuildLog() {
        buildLogTab.click();
        return this;
    }
}
