package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import com.codeborne.selenide.SetValueOptions;
import io.qameta.allure.Allure;

import static com.codeborne.selenide.Selenide.$;

public class CreateUserPage extends BasePage<CreateUserPage> {
    private final SelenideElement usernameField = $("#input_teamcityUsername");
    private final SelenideElement passwordField = $("#password1");
    private final SelenideElement confirmPasswordField = $("#retypedPassword");
    private final SelenideElement createUserButton = $("input[name='submitCreateUser']");

    @Override
    public String url() {
        return "/admin/createUser.html";
    }

    @Override
    public CreateUserPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: создание пользователя", () -> {
            usernameField.shouldBe(Condition.visible);
            passwordField.shouldBe(Condition.visible);
            confirmPasswordField.shouldBe(Condition.visible);
            createUserButton.shouldBe(Condition.visible);
            return this;
        });
    }

    public CreateUserPage enterUsername(String username) {
        return Allure.step("Ввести логин нового пользователя", () -> {
            usernameField.shouldBe(Condition.visible).setValue(username);
            return this;
        });
    }

    public CreateUserPage enterPassword(String password) {
        return Allure.step("Ввести пароль нового пользователя", () -> {
            passwordField.shouldBe(Condition.visible).setValue(SetValueOptions.withText(password).sensitive());
            return this;
        });
    }

    public CreateUserPage confirmPassword(String password) {
        return Allure.step("Подтвердить пароль нового пользователя", () -> {
            confirmPasswordField.shouldBe(Condition.visible).setValue(SetValueOptions.withText(password).sensitive());
            return this;
        });
    }

    public UsersPage clickCreateUser() {
        return Allure.step("Создать пользователя", () -> {
            createUserButton.shouldBe(Condition.visible).click();
            createUserButton.should(Condition.disappear);
            return getPage(UsersPage.class);
        });
    }
}
