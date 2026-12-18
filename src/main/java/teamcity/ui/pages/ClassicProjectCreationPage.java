package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

import static com.codeborne.selenide.Condition.*;
import static com.codeborne.selenide.Selenide.$;
import static teamcity.ui.support.UiTimeouts.PAGE_READY;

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
        return Allure.step("Проверить страницу: классический мастер создания проекта", () -> {
            manualTab.shouldBe(visible);
            repositoryTab.shouldBe(visible);
            creationForm.shouldBe(visible, PAGE_READY);
            return this;
        });
    }

    public ClassicProjectCreationPage chooseManually() {
        return Allure.step("Выбрать создание проекта вручную", () -> {
            manualTab.shouldBe(visible)
                    .click();
            manualTab.shouldHave(cssClass("expanded"));
            nameInput.shouldBe(visible, PAGE_READY);
            return this;
        });
    }

    public ClassicProjectCreationPage enterName(String name) {
        return Allure.step("Ввести имя проекта", () -> {
            nameInput.shouldBe(visible)
                    .setValue(name);
            return this;
        });
    }

    public ClassicProjectCreationPage checkGeneratedId(String expectedId) {
        return Allure.step("Проверить автоматически сгенерированный ID проекта", () -> {
            projectIdInput.shouldBe(visible)
                    .shouldHave(value(expectedId));
            return this;
        });
    }

    public ProjectSettingsPage create() {
        return Allure.step("Создать проект", () -> {
            createButton.shouldBe(visible)
                    .click();
            return getPage(ProjectSettingsPage.class);
        });
    }

    public ClassicProjectCreationPage chooseFromRepositoryUrl() {
        return Allure.step("Выбрать создание проекта из URL репозитория", () -> {
            repositoryTab.shouldBe(visible)
                    .click();
            repositoryTab.shouldHave(cssClass("expanded"));
            repositoryUrl.shouldBe(visible, PAGE_READY);
            return this;
        });
    }

    public RepositoryProjectConfirmationPage connectRepository(String url) {
        return Allure.step("Подключить Git-репозиторий проекта", () -> {
            repositoryUrl.shouldBe(visible)
                    .setValue(url);
            connectButton.shouldBe(visible)
                    .click();
            return getPage(RepositoryProjectConfirmationPage.class).checkItIsCorrectPage();
        });
    }
}
