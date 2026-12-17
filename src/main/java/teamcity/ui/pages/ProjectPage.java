package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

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
        return Allure.step("Проверить страницу: проект", () -> {
            createMenuButton.shouldBe(Condition.visible);
            return this;
        });
    }

    public ProjectPage open(String projectId) {
        return Allure.step("Открыть проект", () -> {
            Selenide.open(url() + projectId + "?mode=builds");
            return this;
        });
    }

    // «+» -> New build configuration
    public CreateBuildConfigurationPage createBuildConfiguration() {
        return Allure.step("Открыть форму создания конфигурации сборки в проекте", () -> {
            createMenuButton.click();
            newBuildConfigurationItem.click();
            return getPage(CreateBuildConfigurationPage.class);
        });
    }
}
