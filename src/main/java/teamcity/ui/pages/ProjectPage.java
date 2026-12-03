package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Selenide.$;

public class ProjectPage extends BasePage<ProjectPage> {
    private final String projectId;

    // кнопка «+» (title="Create") в шапке проекта
    private final SelenideElement createMenuButton = $("button[data-hint-container-id='project-create-entity']");
    // пункт меню: у строки id вида "list-1-gtig:new-build-configuration", префикс меняется, суффикс постоянный
    private final SelenideElement newBuildConfigurationItem = $("[id$=':new-build-configuration']");

    public ProjectPage(String projectId) {
        this.projectId = projectId;
    }

    @Override
    public String url() {
        return "/project/" + projectId + "?mode=builds";
    }

    // «+» -> New build configuration
    public CreateBuildConfigurationPage createBuildConfiguration() {
        createMenuButton.click();
        newBuildConfigurationItem.click();
        return getPage(CreateBuildConfigurationPage.class);
    }
}
