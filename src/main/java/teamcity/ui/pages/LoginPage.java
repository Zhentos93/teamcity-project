package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Selenide.$;

public class LoginPage extends BasePage<LoginPage> {

    private final SelenideElement usernameInput = $("input[name='username']");
    private final SelenideElement passwordInput = $("input[name='password']");
    private final SelenideElement submitButton = $("button[type='submit'], input[type='submit']");

    @Override
    String url() {
        return "/login.html";
    }

    public LoginPage login(String usernameValue, String passwordValue) {
        usernameInput.setValue(usernameValue);
        passwordInput.setValue(passwordValue);
        submitButton.click();
        usernameInput.should(Condition.disappear);
        return this;
    }
}
