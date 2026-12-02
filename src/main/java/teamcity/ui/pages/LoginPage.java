package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import teamcity.api.models.ui.LoginMessage;

import static com.codeborne.selenide.Selenide.$;

public class LoginPage extends BasePage<LoginPage> {

    private final SelenideElement usernameField = $("#username");
    private final SelenideElement passwordField = $("#password");
    private final SelenideElement logInButton = $("input[name='submitLogin']");
    private final SelenideElement errorMessage = $("#errorMessage");

    @Override
    public String url() {
        return "/login.html";
    }

    @Override
    public LoginPage checkItIsCorrectPage() {
        usernameField.shouldBe(Condition.visible);
        passwordField.shouldBe(Condition.visible);
        logInButton.shouldBe(Condition.visible);
        return this;
    }

    public LoginPage enterUsername(String username) {
        usernameField.shouldBe(Condition.visible).setValue(username);
        return this;
    }

    public LoginPage enterPassword(String password) {
        passwordField.shouldBe(Condition.visible).setValue(password);
        return this;
    }

    public ProjectsPage clickLogInButton() {
        logInButton.shouldBe(Condition.visible).click();
        return getPage(ProjectsPage.class);
    }

    public LoginPage clickLogInButtonExpectingError() {
        logInButton.shouldBe(Condition.visible).click();
        return this;
    }

    public LoginPage checkErrorMessageIs(LoginMessage message) {
        errorMessage.shouldBe(Condition.visible)
                .shouldHave(Condition.exactText(message.getText()));
        return this;
    }
}
