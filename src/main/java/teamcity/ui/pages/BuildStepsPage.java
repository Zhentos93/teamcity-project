package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;
import teamcity.ui.elements.BuildStepRow;
import teamcity.ui.elements.ParametersTable;

import static com.codeborne.selenide.Selenide.$;

/**
 * Вкладка Build Steps.
 */
public class BuildStepsPage extends BuildSettingsTabPage<BuildStepsPage> {
    // у кнопки в href всегда есть runnerId=__NEW_RUNNER__
    private final SelenideElement addBuildStepButton = $("#buildStepsContainerInner a.btn[href*='runnerId=__NEW_RUNNER__']");
    private final ParametersTable stepsTable = new ParametersTable($("#buildStepsContainerInner table.parametersTable"));

    @Override
    public String url() {
        return "/admin/editBuildRunners.html";
    }

    @Override
    public BuildStepsPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: Build Steps", () -> {
            addBuildStepButton.shouldBe(Condition.visible);
            return this;
        });
    }

    public NewBuildStepPage addBuildStep() {
        return Allure.step("Открыть форму добавления шага сборки", () -> {
            addBuildStepButton.click();
            return getPage(NewBuildStepPage.class);
        });
    }

    // шаг по названию
    public BuildStepRow getStep(String name) {
        return new BuildStepRow(stepsTable.rowWithText(name)).shouldBeVisible();
    }
}
