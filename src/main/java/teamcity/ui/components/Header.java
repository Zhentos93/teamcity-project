package teamcity.ui.components;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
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
        administrationLink.shouldBe(Condition.visible).click();
        return page(ProjectAdministrationPage.class);
    }

    public Header openUserMenu() {
        userMenuButton.shouldBe(Condition.visible).click();
        return this;
    }

    public LoginPage clickLogOut() {
        logOutItem.shouldBe(Condition.visible).click();
        return page(LoginPage.class);
    }

    public Header checkUserMenuIsNotShown() {
        userMenuButton.shouldNot(Condition.exist);
        return this;
    }
}
