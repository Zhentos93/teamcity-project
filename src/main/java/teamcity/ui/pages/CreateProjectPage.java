package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;

public class CreateProjectPage extends BasePage<CreateProjectPage> {
    private final SelenideElement projectName = $("[data-test='project-name-input']");
    private final SelenideElement classicWizardLink =
            $("a[href*='/admin/createObjectMenu.html'][href*='showMode=createProjectMenu']");

    @Override
    public String url() {
        return "/projects/create";
    }

    @Override
    public CreateProjectPage checkItIsCorrectPage() {
        projectName.shouldBe(visible);
        return this;
    }

    /**
     * Открывает мастер Manually / From a repository URL по ссылке в интерфейсе TeamCity 2026.2.
     */
    public ClassicProjectCreationPage openClassicWizard() {
        classicWizardLink.shouldBe(visible)
                .click();
        return getPage(ClassicProjectCreationPage.class).checkItIsCorrectPage();
    }
}
