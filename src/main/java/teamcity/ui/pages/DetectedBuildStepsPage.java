package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

import static com.codeborne.selenide.Condition.*;
import static com.codeborne.selenide.Selenide.$$;
import static teamcity.ui.support.UiTimeouts.REPOSITORY_IMPORT;

public class DetectedBuildStepsPage extends BasePage<DetectedBuildStepsPage> {
    private final SelenideElement mavenRow = $$("#discoveredRunners tr").findBy(text("Maven"));
    private final SelenideElement useSelected = $$("a.btn").findBy(exactText("Use selected"));

    @Override
    public String url() {
        return "/admin/editBuildRunners.html";
    }

    @Override
    public DetectedBuildStepsPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: обнаруженные шаги сборки", () -> {
            mavenRow.shouldBe(visible, REPOSITORY_IMPORT);
            mavenRow.$("[data-test='discovered-runner-name']").shouldHave(exactText("Maven"));
            mavenRow.shouldHave(text("Path to POM: pom.xml"));
            return this;
        });
    }

    public BuildStepsPage useDiscoveredMavenStep() {
        return Allure.step("Выбрать и подключить обнаруженный Maven-шаг", () -> {
            SelenideElement checkbox = mavenRow.$("input[name='runnerId']");
            if (!checkbox.isSelected()) {
                checkbox.click();
            }
            checkbox.shouldBe(selected);
            useSelected.shouldBe(visible)
                    .click();
            return getPage(BuildStepsPage.class).checkItIsCorrectPage();
        });
    }
}
