package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import teamcity.ui.components.Header;

import java.time.Duration;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selectors.byText;
import static com.codeborne.selenide.Selenide.$;

public class ProjectsPage extends BasePage<ProjectsPage>{
    private final SelenideElement sidebarSearch = $("#sidebar-search");
    private final SelenideElement pageTitle = $("[class*='ProjectPageHeader-module__title']");

    @Override
    public String url() {
        return "/favorite/projects";
    }

    @Override
    public ProjectsPage checkItIsCorrectPage() {
        sidebarSearch.shouldBe(Condition.visible);
        return this;
    }

    public AgentsPage openAgents() {
        $(byText("Agents")).shouldBe(visible, Duration.ofSeconds(15)).click();
        return new AgentsPage();
    }

    public Header header() {
        return new Header();
    }
}