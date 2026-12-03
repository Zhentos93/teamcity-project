package teamcity.ui.pages;

import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;
import org.openqa.selenium.By;
import teamcity.ui.elements.AgentRow;

import static com.codeborne.selenide.Condition.attribute;
import static com.codeborne.selenide.Condition.text;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selectors.byAttribute;
import static com.codeborne.selenide.Selenide.$;

public class AgentsPage extends BasePage<AgentsPage> {

    @Override
    public String url() {
        return "";
    }

    @Override
    public AgentsPage checkItIsCorrectPage() {
        return null;
    }

    private final SelenideElement overview = $("main");

    public AgentsPage shouldShowAgent(String agentName) {
        overview.find(byAttribute("title", "Agent name: " + agentName))
                .shouldBe(visible);
        return this;
    }

    public AgentRow agentRow(String agentName) {
        SelenideElement name = overview.find(
                byAttribute("title", "Agent name: " + agentName)
        );
        SelenideElement row = name.find(
                By.xpath("./ancestor::div[@data-test='agent'][1]")
        );
        return new AgentRow(row);
    }

    public AgentDetailsPage openAgentDetails(String agentName) {
        agentRow(agentName).clickName();
        return new AgentDetailsPage();
    }

    public AgentDetailsPage openUnauthorizedAgent(String agentName) {
        SelenideElement sidebar = $("[data-test='sidebar']");
        SelenideElement heading = sidebar
                .findAll("[data-test-agents-sidebar-title='true']")
                .findBy(text("Unauthorized"))
                .shouldBe(visible);

        SelenideElement toggle = heading
                .find(By.xpath("./ancestor::div[button][1]/button"))
                .shouldBe(visible);

        if (!"collapse-button".equals(toggle.getAttribute("data-test"))) {
            toggle.click();
        }

        sidebar.findAll("a[data-test='sidebar-link'][href^='/agent/']")
                .findBy(attribute("aria-label", agentName))
                .shouldBe(visible)
                .click();

        return new AgentDetailsPage();
    }

    public AgentsPage openOverview() {
        Selenide.open("/agents/overview");
        return this;
    }
}