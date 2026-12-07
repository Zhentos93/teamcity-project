package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;

import java.time.Duration;

import static com.codeborne.selenide.Condition.*;
import static com.codeborne.selenide.Selenide.$;

public class ClassicProjectCreationPage extends BasePage<ClassicProjectCreationPage> {
    private final SelenideElement manualTab = $("a[href='#createManually']");
    private final SelenideElement repositoryTab = $("a[href='#createFromUrl']");
    private final SelenideElement nameInput = $("#name");
    private final SelenideElement projectIdInput = $("#externalId");
    private final SelenideElement createButton = $("#createProject");
    private final SelenideElement repositoryUrl = $("#url");
    private final SelenideElement connectButton = $("input[name='createProjectFromUrl']");
    private final SelenideElement creationForm = $(".createFormContainer form");

    @Override
    public String url() {
        return "/admin/createObjectMenu.html";
    }

    @Override
    public ClassicProjectCreationPage checkItIsCorrectPage() {
        manualTab.shouldBe(visible);
        repositoryTab.shouldBe(visible);
        creationForm.shouldBe(visible, Duration.ofSeconds(30));
        return this;
    }

    public ClassicProjectCreationPage chooseManually() {
        manualTab.shouldBe(visible)
                .click();
        manualTab.shouldHave(cssClass("expanded"));
        nameInput.shouldBe(visible, Duration.ofSeconds(30));
        return this;
    }

    public ClassicProjectCreationPage enterName(String name) {
        nameInput.shouldBe(visible)
                .setValue(name);
        return this;
    }

    public ClassicProjectCreationPage checkGeneratedId(String expectedId) {
        projectIdInput.shouldBe(visible)
                .shouldHave(value(expectedId));
        return this;
    }

    public ProjectSettingsPage create() {
        createButton.shouldBe(visible)
                .click();
        return getPage(ProjectSettingsPage.class);
    }

    public ClassicProjectCreationPage chooseFromRepositoryUrl() {
        repositoryTab.shouldBe(visible)
                .click();
        repositoryTab.shouldHave(cssClass("expanded"));
        repositoryUrl.shouldBe(visible, Duration.ofSeconds(30));
        return this;
    }

    public RepositoryProjectConfirmationPage connectRepository(String url) {
        repositoryUrl.shouldBe(visible)
                .setValue(url);
        connectButton.shouldBe(visible)
                .click();
        return getPage(RepositoryProjectConfirmationPage.class).checkItIsCorrectPage();
    }
}
