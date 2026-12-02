package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;
import teamcity.api.models.ui.LoginMessage;

import static com.codeborne.selenide.Condition.exactText;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;

public class LoginPage extends BasePage<LoginPage> {

    private final SelenideElement usernameField = $("#username");
    private final SelenideElement passwordField = $("#password");
    private final SelenideElement loginButton = $("input.loginButton");
    private final SelenideElement errorMessage = $("#errorMessage");

    @Override
    public String url() {
        return "/";
    }

    @Override
    public LoginPage checkItIsCorrectPage() {
        usernameField.shouldBe(visible);
        passwordField.shouldBe(visible);
        loginButton.shouldBe(visible);
        return this;
    }

    public void loginAs(String username, String password) {
        enterUsername(username).enterPassword(password).clickLogInButton();
    }

    public LoginPage enterUsername(String username) {
        usernameField.shouldBe(visible).setValue(username);
        return this;
    }

    public LoginPage enterPassword(String password) {
        passwordField.shouldBe(visible).setValue(password);
        return this;
    }

    public ProjectsPage clickLogInButton() {
        loginButton.shouldBe(visible).click();
        return getPage(ProjectsPage.class);
    }

    public LoginPage clickLogInButtonExpectingError() {
        loginButton.shouldBe(visible).click();
        return this;
    }

    public LoginPage checkErrorMessageIs(LoginMessage message) {
        errorMessage.shouldBe(visible).shouldHave(exactText(message.getText()));
        return this;
    }
}