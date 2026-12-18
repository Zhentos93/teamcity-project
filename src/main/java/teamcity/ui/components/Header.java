package teamcity.ui.components;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;
import teamcity.ui.pages.LoginPage;
import teamcity.ui.pages.ProjectAdministrationPage;

import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.page;

public class Header {
    private final SelenideElement userMenuButton = $("[data-hint-container-id='header-user-menu'] button");
    private final SelenideElement logOutItem = $("[data-test='ring-list-item-label'][title='Log out']");
    private final SelenideElement administrationLink = $(
            "[data-hint-container-id='header-administration-link']"
    );

    public ProjectAdministrationPage openAdministration() {
        return Allure.step("Открыть Administration", () -> {
            administrationLink.shouldBe(Condition.visible).click();
            return page(ProjectAdministrationPage.class);
        });
    }

    public Header openUserMenu() {
        return Allure.step("Открыть меню пользователя", () -> {
            userMenuButton.shouldBe(Condition.visible).click();
            return this;
        });
    }

    public LoginPage clickLogOut() {
        return Allure.step("Выйти из TeamCity", () -> {
            logOutItem.shouldBe(Condition.visible).click();
            return page(LoginPage.class);
        });
    }
}
