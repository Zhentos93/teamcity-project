package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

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
        return Allure.step("Проверить страницу: пользователи", () -> {
            createUserAccountButton.shouldBe(Condition.visible);
            return this;
        });
    }


    public CreateUserPage clickCreateUserAccount() {
        return Allure.step("Открыть форму создания пользователя", () -> {
            createUserAccountButton.shouldBe(Condition.visible).click();
            return getPage(CreateUserPage.class);
        });
    }

    public UsersPage checkUserIsInList(String username) {
        return Allure.step("Проверить наличие пользователя в списке", () -> {
            $$("a").findBy(Condition.text(username)).shouldBe(Condition.visible);
            return this;
        });
    }
}
