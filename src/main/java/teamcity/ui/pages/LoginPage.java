package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;
import com.codeborne.selenide.WebDriverConditions;

import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.webdriver;

public class LoginPage extends BasePage<LoginPage> {
    // TODO: проверить локаторы формы логина на вашем TeamCity
    private final SelenideElement usernameInput = $("#username");
    private final SelenideElement passwordInput = $("#password");
    private final SelenideElement loginButton = $("input[name='submitLogin']");

    @Override
    public String url() {
        return "/login.html";
    }

    public LoginPage login(String username, String password) {
        usernameInput.setValue(username);
        passwordInput.setValue(password);
        loginButton.click();
        // ждём, пока TeamCity уведёт со страницы логина
        webdriver().shouldNotHave(WebDriverConditions.urlContaining(url()));
        return this;
    }
}
