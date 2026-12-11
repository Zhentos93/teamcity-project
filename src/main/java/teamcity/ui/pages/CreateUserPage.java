package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;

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
        usernameField.shouldBe(Condition.visible);
        passwordField.shouldBe(Condition.visible);
        confirmPasswordField.shouldBe(Condition.visible);
        createUserButton.shouldBe(Condition.visible);
        return this;
    }

    public CreateUserPage enterUsername(String username) {
        usernameField.shouldBe(Condition.visible).setValue(username);
        return this;
    }

    public CreateUserPage enterPassword(String password) {
        passwordField.shouldBe(Condition.visible).setValue(password);
        return this;
    }

    public CreateUserPage confirmPassword(String password) {
        confirmPasswordField.shouldBe(Condition.visible).setValue(password);
        return this;
    }

    public UsersPage clickCreateUser() {
        createUserButton.shouldBe(Condition.visible).click();
        createUserButton.should(Condition.disappear);
        return getPage(UsersPage.class);
    }
}
