package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

import static com.codeborne.selenide.Condition.exactText;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.webdriver;
import static com.codeborne.selenide.WebDriverConditions.urlContaining;

public class ProjectSettingsPage extends BasePage<ProjectSettingsPage> {
    private final SelenideElement breadcrumbs = $("#restPageTitle");

    @Override
    public String url() {
        return "/admin/editProject.html";
    }

    @Override
    public ProjectSettingsPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: настройки проекта", () -> {
            webdriver().shouldHave(urlContaining(url()));
            breadcrumbs.shouldBe(visible);
            return this;
        });
    }

    public ProjectSettingsPage checkProjectBreadcrumb(String projectId, String name) {
        return Allure.step("Проверить ID и имя проекта в навигационной цепочке", () -> {
            checkItIsCorrectPage();
            breadcrumbs.$("a[href*='projectId=" + projectId + "']")
                    .shouldBe(visible)
                    .shouldHave(exactText(name));
            return this;
        });
    }
}
