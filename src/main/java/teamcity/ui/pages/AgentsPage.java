package teamcity.ui.pages;

import com.codeborne.selenide.ElementsCollection;
import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;
import org.openqa.selenium.By;
import teamcity.ui.elements.AgentRow;

import static com.codeborne.selenide.Condition.attribute;
import static com.codeborne.selenide.Condition.text;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selectors.byAttribute;
import static com.codeborne.selenide.Selectors.byText;
import static com.codeborne.selenide.Selenide.$;

public class AgentsPage extends BasePage<AgentsPage> {

    private static final By AGENT_ROW = By.xpath("./ancestor::div[@data-test='agent'][1]");

    private final SelenideElement overview = $("main");
    private final SelenideElement allAgentsTab = overview.find(byText("All Agents"));

    private final SelenideElement sidebar = $("[data-test='sidebar']");
    private final SelenideElement unauthorizedHeading = sidebar
            .findAll("[data-test-agents-sidebar-title='true']")
            .findBy(text("Unauthorized"));
    private final SelenideElement unauthorizedToggle = unauthorizedHeading
            .find(By.xpath("./ancestor::div[button][1]/button"));
    private final ElementsCollection sidebarAgentLinks =
            sidebar.findAll("a[data-test='sidebar-link'][href^='/agent/']");

    @Override
    public String url() {
        return "/agents/overview";
    }

    @Override
    public AgentsPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: список агентов", () -> {
            allAgentsTab.shouldBe(visible);
            return this;
        });
    }

    public AgentsPage shouldShowAgent(String agentName) {
        return Allure.step("Проверить наличие агента в списке", () -> {
            agentNameInOverview(agentName).shouldBe(visible);
            return this;
        });
    }

    public AgentRow agentRow(String agentName) {
        return new AgentRow(agentNameInOverview(agentName).find(AGENT_ROW));
    }

    public AgentDetailsPage openAgentDetails(String agentName) {
        agentRow(agentName).clickName();
        return new AgentDetailsPage();
    }

    public AgentDetailsPage openUnauthorizedAgent(String agentName) {
        return Allure.step("Открыть карточку неавторизованного агента", () -> {
            unauthorizedHeading.shouldBe(visible);
            unauthorizedToggle.shouldBe(visible);

            if (!"collapse-button".equals(unauthorizedToggle.getAttribute("data-test"))) {
                unauthorizedToggle.click();
            }

            sidebarAgentLinks.findBy(attribute("aria-label", agentName))
                    .shouldBe(visible)
                    .click();

            return new AgentDetailsPage();
        });
    }

    public AgentsPage openOverview() {
        return open();
    }

    private SelenideElement agentNameInOverview(String agentName) {
        return overview.find(byAttribute("title", "Agent name: " + agentName));
    }
}
