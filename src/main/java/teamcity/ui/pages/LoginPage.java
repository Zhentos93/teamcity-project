package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import com.codeborne.selenide.SetValueOptions;
import io.qameta.allure.Allure;
import teamcity.api.models.ui.LoginMessage;

import static com.codeborne.selenide.Selenide.$;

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
        return Allure.step("Проверить страницу: вход в TeamCity", () -> {
            usernameField.shouldBe(Condition.visible);
            passwordField.shouldBe(Condition.visible);
            logInButton.shouldBe(Condition.visible);
            return this;
        });
    }

    public LoginPage enterUsername(String username) {
        return Allure.step("Ввести логин для входа в TeamCity", () -> {
            usernameField.shouldBe(Condition.visible).setValue(username);
            return this;
        });
    }

    public LoginPage enterPassword(String password) {
        return Allure.step("Ввести пароль для входа в TeamCity", () -> {
            passwordField.shouldBe(Condition.visible).setValue(SetValueOptions.withText(password).sensitive());
            return this;
        });
    }

    public ProjectsPage clickLogInButton() {
        return Allure.step("Отправить форму входа и перейти к проектам", () -> {
            logInButton.shouldBe(Condition.visible).click();
            return getPage(ProjectsPage.class);
        });
    }

    public LoginPage clickLogInButtonExpectingError() {
        return Allure.step("Отправить форму входа с ожиданием отказа", () -> {
            logInButton.shouldBe(Condition.visible).click();
            return this;
        });
    }

    public LoginPage checkErrorMessageIs(LoginMessage message) {
        return Allure.step("Проверить сообщение об ошибке входа", () -> {
            errorMessage.shouldBe(Condition.visible)
                    .shouldHave(Condition.exactText(message.getText()));
            return this;
        });
    }

    public LoginPage login(String username, String password) {
        return Allure.step("Войти в TeamCity", () -> {
            enterUsername(username);
            enterPassword(password);
            logInButton.shouldBe(Condition.visible).click();
            usernameField.should(Condition.disappear);
            return this;
        });
    }
}
