package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Selectors.byLinkText;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;

public class UsersPage extends BasePage<UsersPage> {
    private final SelenideElement createUserAccountButton = $("a[href*='/admin/createUser.html']");

    @Override
    public String url() {
        return "/admin/admin.html?item=users";
    }

    @Override
    public UsersPage checkItIsCorrectPage() {
        createUserAccountButton.shouldBe(Condition.visible);
        return this;
    }


    public CreateUserPage clickCreateUserAccount() {
        createUserAccountButton.shouldBe(Condition.visible).click();
        return getPage(CreateUserPage.class);
    }

    public UsersPage checkUserIsInList(String username) {
        $$("a").findBy(Condition.text(username)).shouldBe(Condition.visible);
        return this;
    }
}
