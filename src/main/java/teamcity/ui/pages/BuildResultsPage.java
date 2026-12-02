package teamcity.ui.pages;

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
    String url() {
        return "/buildConfiguration/";
    }

    public BuildResultsPage openBuildLog() {
        buildLogTab.click();
        return this;
    }
}
