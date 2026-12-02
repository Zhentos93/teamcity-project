package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import teamcity.ui.components.Header;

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

    public Header header() {
        return new Header();
    }
}
