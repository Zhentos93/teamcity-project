package teamcity.ui.components;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import teamcity.ui.pages.LoginPage;

import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.page;

public class Header {
    private final SelenideElement userMenuButton = $("[data-hint-container-id='header-user-menu'] button");
    private final SelenideElement logOutItem = $("[data-test='ring-list-item-label'][title='Log out']");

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
