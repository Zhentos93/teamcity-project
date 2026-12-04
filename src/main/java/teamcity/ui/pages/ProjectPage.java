package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Selenide.$;

public class ProjectPage extends BasePage<ProjectPage> {
    // кнопка «+» (title="Create") в шапке проекта
    private final SelenideElement createMenuButton = $("button[data-hint-container-id='project-create-entity']");
    // пункт меню: у строки id вида "list-1-gtig:new-build-configuration", префикс меняется, суффикс постоянный
    private final SelenideElement newBuildConfigurationItem = $("[id$=':new-build-configuration']");

    // id проекта не хранится в странице: страницы создаются через getPage()/Selenide.open() - нужен конструктор без аргументов
    @Override
    public String url() {
        return "/project/";
    }

    @Override
    public ProjectPage checkItIsCorrectPage() {
        createMenuButton.shouldBe(Condition.visible);
        return this;
    }

    public ProjectPage open(String projectId) {
        Selenide.open(url() + projectId + "?mode=builds");
        return this;
    }

    // «+» -> New build configuration
    public CreateBuildConfigurationPage createBuildConfiguration() {
        createMenuButton.click();
        newBuildConfigurationItem.click();
        return getPage(CreateBuildConfigurationPage.class);
    }
}
