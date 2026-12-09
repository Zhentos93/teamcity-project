package teamcity.ui.pages;

import com.codeborne.selenide.*;
import teamcity.ui.support.BuildStatus;

import java.time.Duration;
import java.util.regex.Pattern;

import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;
import static teamcity.ui.support.UiTimeouts.PAGE_READY;

public class BuildResultsPage extends BasePage<BuildResultsPage> {
    private final SelenideElement buildLogTab =
            $$("a[aria-label='Build Log'][href*='buildTab=log']").findBy(Condition.visible);
    private final SelenideElement statusBadge = $("#main-content-tag [data-test='status-badge']");
    private final String attributeToCheck = "data-test-status";

    public BuildResultsPage open(String buildTypeId, int buildId) {
        return Selenide.open(url() + buildTypeId + "/" + buildId, BuildResultsPage.class);
    }

    @Override
    public String url() {
        return BuildConfigurationPage.PATH;
    }

    @Override
    public BuildResultsPage checkItIsCorrectPage() {
        statusBadge.shouldBe(Condition.visible);
        return this;
    }

    public BuildResultsPage openBuildLog() {
        buildLogTab.click();
        buildLogTab.shouldHave(Condition.attribute("data-test-selected", "true"));
        return this;
    }

    public BuildResultsPage awaitStatusBadge(BuildStatus status, Duration timeout) {
        statusBadge.shouldHave(Condition.attribute(attributeToCheck, status.getDataTestValue()), timeout);
        return this;
    }

    public int getBuildId() {
        var match = Pattern.compile(BuildConfigurationPage.PATH + "[^/]+/(\\d+)")
                .matcher(WebDriverRunner.url());
        if (!match.find()) {
            throw new IllegalStateException("Current UI page does not identify a build");
        }
        return Integer.parseInt(match.group(1));
    }

    public BuildResultsPage checkSuccessfulStatus() {
        statusBadge.shouldBe(Condition.visible, PAGE_READY);
        awaitStatusBadge(BuildStatus.SUCCESS, PAGE_READY);
        statusBadge.shouldHave(Condition.exactText(BuildStatus.SUCCESS.getLabel()));
        return this;
    }

    public BuildTestsPage openTests() {
        $(Selectors.byText("Tests")).shouldBe(Condition.visible).click();
        return getPage(BuildTestsPage.class);
    }

    public BuildArtifactsPage openArtifacts() {
        $(Selectors.byText("Artifacts")).shouldBe(Condition.visible).click();
        return getPage(BuildArtifactsPage.class);
    }
}
