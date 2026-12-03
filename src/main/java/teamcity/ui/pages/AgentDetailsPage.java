package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;
import org.openqa.selenium.By;

import java.time.Duration;

import static com.codeborne.selenide.Condition.*;
import static com.codeborne.selenide.Selectors.byText;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;

public class AgentDetailsPage extends BasePage<AgentDetailsPage> {

    @Override
    public String url() {
        return "";
    }

    @Override
    public AgentDetailsPage checkItIsCorrectPage() {
        return null;
    }

    private static final Duration CONNECTION_TIMEOUT = Duration.ofSeconds(90);

    private final SelenideElement content = $("#main-content-tag");

    public AgentDetailsPage shouldBeConnected() {
        content.find(byText("Connected")).shouldBe(visible, CONNECTION_TIMEOUT);
        return this;
    }

    public AgentDetailsPage shouldBeAuthorized() {
        content.find(byText("Authorized")).shouldBe(visible);
        return this;
    }

    public AgentDetailsPage authorize() {
        openAuthorizeDialog();

        $$("button")
                .filterBy(visible)
                .findBy(exactText("Authorize"))
                .click();

        return this;
    }

    private void openAuthorizeDialog() {
        content.find("button[data-test-authorize-agent='true']")
                .shouldBe(visible)
                .click();
    }

    public AgentDetailsPage disableWithComment(String comment) {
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
        return this;
    }

    public void shouldBeDisabledWithComment(String comment) {
        content.find(byText("Disabled")).shouldBe(visible);
        content.shouldHave(text(comment));
    }

    public AgentsPage openAgentsOverview() {
        return new AgentsPage().openOverview();
    }
}
