package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;

import java.time.Duration;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;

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
        projectName.shouldBe(visible, Duration.ofMinutes(2));
        buildTypeName.shouldBe(visible);
        return this;
    }

    public RepositoryProjectConfirmationPage confirmNamesAndBranch(String project, String buildType, String gitBranch) {
        projectName.setValue(project);
        buildTypeName.setValue(buildType);
        branch.setValue(gitBranch);
        return this;
    }

    public DetectedBuildStepsPage proceed() {
        proceedButton.shouldBe(visible)
                .click();
        return getPage(DetectedBuildStepsPage.class).checkItIsCorrectPage();
    }
}
