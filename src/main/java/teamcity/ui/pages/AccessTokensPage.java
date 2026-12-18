package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

import static com.codeborne.selenide.Selenide.$;

public class AccessTokensPage extends BasePage<AccessTokensPage> {

    private final SelenideElement createTokenButton = $("#createTokenButton");
    private final SelenideElement tokenNameField = $("#input_accessTokenName");
    private final SelenideElement createButton = $(".popupSaveButtonsBlock input[type='submit']");
    private final SelenideElement tokenCreatedNotice = $("#tokenCreatedNotice");
    private final SelenideElement createdTokenValue = $("#createdToken");

    @Override
    public String url() {
        return "/profile.html?item=accessTokens";
    }

    @Override
    public AccessTokensPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: Access Tokens", () -> {
            createTokenButton.shouldBe(Condition.visible);
            return this;
        });
    }

    public AccessTokensPage clickCreateAccessToken() {
        return Allure.step("Открыть форму создания access token", () -> {
            createTokenButton.shouldBe(Condition.visible).click();
            return this;
        });
    }

    public AccessTokensPage enterTokenName(String name) {
        return Allure.step("Ввести название access token", () -> {
            tokenNameField.shouldBe(Condition.visible).setValue(name);
            return this;
        });
    }

    public AccessTokensPage clickCreate() {
        return Allure.step("Создать access token", () -> {
            createButton.shouldBe(Condition.visible).click();
            return this;
        });
    }

    public AccessTokensPage checkTokenIsCreated() {
        return Allure.step("Проверить подтверждение создания access token", () -> {
            tokenCreatedNotice.shouldBe(Condition.visible);
            createdTokenValue.shouldNotBe(Condition.empty);
            return this;
        });
    }
}
