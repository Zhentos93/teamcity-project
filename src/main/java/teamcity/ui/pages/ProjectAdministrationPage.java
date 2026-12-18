package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;

public class ProjectAdministrationPage extends BasePage<ProjectAdministrationPage> {
    private final SelenideElement projectsLink = $("a[href*='item=projects&init=1']");
    private final SelenideElement createProjectLink = $("a[href^='/projects/create?projectId=_Root']");

    @Override
    public String url() {
        return "/admin/admin.html?item=projects";
    }

    @Override
    public ProjectAdministrationPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: администрирование проектов", () -> {
            projectsLink.shouldBe(visible);
            return this;
        });
    }

    public ProjectAdministrationPage openProjects() {
        return Allure.step("Открыть раздел Projects в Administration", () -> {
            projectsLink.shouldBe(visible)
                    .click();
            createProjectLink.shouldBe(visible);
            return this;
        });
    }

    public CreateProjectPage createProject() {
        return Allure.step("Открыть форму создания проекта", () -> {
            createProjectLink.shouldBe(visible)
                    .click();
            return getPage(CreateProjectPage.class).checkItIsCorrectPage();
        });
    }
}
