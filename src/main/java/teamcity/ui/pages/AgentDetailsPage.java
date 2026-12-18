package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;
import org.openqa.selenium.By;

import java.time.Duration;

import static com.codeborne.selenide.Condition.exactText;
import static com.codeborne.selenide.Condition.text;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selectors.byText;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;

public class AgentDetailsPage extends BasePage<AgentDetailsPage> {

    private static final Duration CONNECTION_TIMEOUT = Duration.ofSeconds(90);

    private final SelenideElement content = $("#main-content-tag");
    private final SelenideElement pageTitle = content.find("[data-test='agent-page-title']");

    private final SelenideElement connectedStatus = content.find(byText("Connected"));
    private final SelenideElement authorizedStatus = content.find(byText("Authorized"));
    private final SelenideElement disabledStatus = content.find(byText("Disabled"));

    private final SelenideElement openAuthorizeDialogButton =
            content.find("button[data-test-authorize-agent='true']");
    private final SelenideElement authorizeButton =
            $$("button").filterBy(visible).findBy(exactText("Authorize"));

    private final SelenideElement openDisableDialogButton =
            content.find("[data-test-enable-agent='true'] button");
    private final SelenideElement disableButton =
            $$("button[type='submit']").filterBy(visible).findBy(exactText("Disable"));
    private final SelenideElement disableCommentInput =
            disableButton.find(By.xpath("./ancestor::form[1]")).find("textarea");

    @Override
    public String url() {
        throw new UnsupportedOperationException(
                "Open agent details through AgentsPage");
    }

    @Override
    public AgentDetailsPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: карточка агента", () -> {
            pageTitle.shouldBe(visible);
            return this;
        });
    }

    public AgentDetailsPage shouldBeConnected() {
        return Allure.step("Проверить подключение агента", () -> {
            connectedStatus.shouldBe(visible, CONNECTION_TIMEOUT);
            return this;
        });
    }

    public AgentDetailsPage shouldBeAuthorized() {
        return Allure.step("Проверить авторизацию агента", () -> {
            authorizedStatus.shouldBe(visible);
            return this;
        });
    }

    public AgentDetailsPage authorize() {
        return Allure.step("Авторизовать агента", () -> {
            openAuthorizeDialogButton.shouldBe(visible).click();
            authorizeButton.click();
            return this;
        });
    }

    public AgentDetailsPage disableWithComment(String comment) {
        return Allure.step("Отключить агента с комментарием", () -> {
            openDisableDialogButton.shouldBe(visible).click();
            disableCommentInput.shouldBe(visible).setValue(comment);
            disableButton.click();
            return this;
        });
    }

    public void shouldBeDisabledWithComment(String comment) {
        Allure.step("Проверить отключение агента и сохранённый комментарий", () -> {
            disabledStatus.shouldBe(visible);
            content.shouldHave(text(comment));
        });
    }

    public AgentsPage openAgentsOverview() {
        return new AgentsPage().openOverview();
    }
}
