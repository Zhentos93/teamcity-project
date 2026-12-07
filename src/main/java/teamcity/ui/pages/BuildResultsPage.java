package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;
import teamcity.ui.support.BuildStatus;

import java.time.Duration;

import static com.codeborne.selenide.Selenide.$;

public class BuildResultsPage extends BasePage<BuildResultsPage> {
    private final SelenideElement buildLogTab = $("a[data-test='ring-link'][href*='buildTab=log']");
    private final SelenideElement statusBadge = $("[data-test='status-badge']");
    private final String attributeToCheck = "data-test-status";

    public BuildResultsPage open(String buildTypeId, int buildId) {
        return Selenide.open(url() + buildTypeId + "/" + buildId, BuildResultsPage.class);
    }

    @Override
    public String url() {
        return "/buildConfiguration/";
    }

    @Override
    public BuildResultsPage checkItIsCorrectPage() {
        statusBadge.shouldBe(Condition.visible);
        return this;
    }

    public BuildResultsPage openBuildLog() {
        buildLogTab.click();
        return this;
    }

    public BuildResultsPage awaitStatusBadge(BuildStatus status, Duration timeout) {
        statusBadge.shouldHave(Condition.attribute(attributeToCheck, status.getDataTestValue()), timeout);
        return this;
    }
}
