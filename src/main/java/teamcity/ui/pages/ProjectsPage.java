package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;
import teamcity.ui.components.Header;

import java.time.Duration;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selectors.byText;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.webdriver;
import static com.codeborne.selenide.WebDriverConditions.urlContaining;

public class ProjectsPage extends BasePage<ProjectsPage> {

    private final SelenideElement content = $("#main-content-tag");

    @Override
    public String url() {
        return "/favorite/projects?mode=builds";
    }

    @Override
    public ProjectsPage checkItIsCorrectPage() {
        webdriver().shouldHave(urlContaining("/favorite/projects"), Duration.ofSeconds(15));
        content.shouldBe(visible, Duration.ofSeconds(15));
        return this;
    }

    @Override
    public void shouldBeOpened() {
        $(byText("Favorite Projects")).shouldBe(visible, Duration.ofSeconds(15));
    }

    public AgentsPage openAgents() {
        $(byText("Agents")).shouldBe(visible, Duration.ofSeconds(15)).click();
        return new AgentsPage();
    }

    public Header header() {
        return new Header();
    }
}