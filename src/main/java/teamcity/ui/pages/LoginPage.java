package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import io.restassured.specification.RequestSpecification;
import org.openqa.selenium.Cookie;
import teamcity.api.models.ui.LoginMessage;
import teamcity.api.requests.steps.UserSteps;

import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.WebDriverRunner.getWebDriver;

public class LoginPage extends BasePage<LoginPage> {
    private final SelenideElement usernameField = $("input[name='username'], #username");
    private final SelenideElement passwordField = $("input[name='password'], #password");
    private final SelenideElement logInButton = $(
            "input[name='submitLogin'], button[type='submit'], input[type='submit']");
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

    public LoginPage login(String username, String password) {
        enterUsername(username);
        enterPassword(password);
        logInButton.shouldBe(Condition.visible).click();
        usernameField.should(Condition.disappear);
        return this;
    }

    /**
     * Авторизует браузер сессией пользователя, полученной через API после открытия страницы.
     */
    public LoginPage loginBySession(RequestSpecification userSpecification) {
        open();
        String sessionId = new UserSteps().getSessionId(userSpecification);
        getWebDriver()
                .manage()
                .addCookie(new Cookie.Builder(UserSteps.SESSION_COOKIE, sessionId)
                        .path("/")
                        .build());
        return this;
    }
}
