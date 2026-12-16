package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;
import static teamcity.ui.support.UiTimeouts.REPOSITORY_IMPORT;

public class RepositoryProjectConfirmationPage extends BasePage<RepositoryProjectConfirmationPage> {
    private final SelenideElement projectName = $("#projectName");
    private final SelenideElement buildTypeName = $("#buildTypeName");
    private final SelenideElement branch = $("#branch");
    private final SelenideElement proceedButton = $("input[name='createProject']");

    @Override
    public String url() {
        return "/admin/createObjectFromUrl.html";
    }

    @Override
    public RepositoryProjectConfirmationPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: параметры импорта проекта из Git", () -> {
            projectName.shouldBe(visible, REPOSITORY_IMPORT);
            buildTypeName.shouldBe(visible);
            return this;
        });
    }

    public RepositoryProjectConfirmationPage confirmNamesAndBranch(String project, String buildType, String gitBranch) {
        return Allure.step("Указать имена проекта и конфигурации и Git-ветку", () -> {
            projectName.setValue(project);
            buildTypeName.setValue(buildType);
            branch.setValue(gitBranch);
            return this;
        });
    }

    public DetectedBuildStepsPage proceed() {
        return Allure.step("Подтвердить импорт проекта из Git", () -> {
            proceedButton.shouldBe(visible)
                    .click();
            return getPage(DetectedBuildStepsPage.class).checkItIsCorrectPage();
        });
    }
}
