package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;
import org.openqa.selenium.By;

import java.time.Duration;

import static com.codeborne.selenide.Condition.*;
import static com.codeborne.selenide.Selectors.byText;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;

public class AgentDetailsPage {

    private final SelenideElement content = $("#main-content-tag");
    private static final Duration CONNECTION_TIMEOUT = Duration.ofSeconds(90);

    public void shouldBeConnected() {
        content.find(byText("Connected")).shouldBe(visible, CONNECTION_TIMEOUT);
    }
    public void shouldBeAuthorized() {
        content.find(byText("Authorized")).shouldBe(visible);
    }

    public void authorize() {
        openAuthorizeDialog();

        $$("button")
                .filterBy(visible)
                .findBy(exactText("Authorize"))
                .click();
    }

    private void openAuthorizeDialog() {
        content.find("button[data-test-authorize-agent='true']")
                .shouldBe(visible)
                .click();
    }

    public void disableWithComment(String comment) {
        content.find("[data-test-enable-agent='true'] button")
                .shouldBe(visible)
                .click();

        SelenideElement submit = $$("button[type='submit']")
                .filterBy(visible)
                .findBy(exactText("Disable"))
                .shouldBe(visible);

        submit.find(By.xpath("./ancestor::form[1]"))
                .find("textarea")
                .shouldBe(visible)
                .setValue(comment);

        submit.click();
    }

    public void shouldBeDisabledWithComment(String comment) {
        content.find(byText("Disabled")).shouldBe(visible);
        content.shouldHave(text(comment));
    }
}