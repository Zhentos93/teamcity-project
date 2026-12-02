package teamcity.ui;

import io.qameta.allure.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.ExecutionMode;
import teamcity.api.configs.Config;
import teamcity.api.extensions.TestDataCleanupExtension;
import teamcity.ui.pages.AgentDetailsPage;
import teamcity.ui.pages.AgentsPage;
import teamcity.ui.pages.LoginPage;
import teamcity.ui.pages.ProjectsPage;


@Epic("TeamCity On-Premises")
@Feature("Agents and server")
@Owner("Khava")
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("teamcity-agents")
public class AgentsTest extends BaseUITest {

    @Test
    @Tag("P1")
    @Story("AGT-01")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("UI-AGT01 Агент виден в списке и подключён")
    void adminCanSeeBuildAgent() {
        new LoginPage().open().loginAs(Config.adminUsername(), Config.adminPassword());

        String agentName = Config.buildAgentName();
        AgentsPage agentsPage = new ProjectsPage().openAgents();

        agentsPage.shouldShowAgent(agentName);
        agentsPage.openAgentDetails(agentName).shouldBeConnected();
    }

    @Test
    @ExtendWith(TestDataCleanupExtension.class)
    @Tag("P1")
    @Story("AGT-02")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("UI-AGT02 Авторизация агента через интерфейс")
    void adminCanAuthorizeAgent() {
        String agentName = new AgentUiFixture().prepareUnauthorizedAgent();

        new LoginPage().open().loginAs(Config.adminUsername(), Config.adminPassword());

        AgentsPage agentsPage = new ProjectsPage().openAgents();
        AgentDetailsPage details = agentsPage.openUnauthorizedAgent(agentName);

        details.authorize();
        details.shouldBeAuthorized();
        details.shouldBeConnected();

        agentsPage.openOverview().shouldShowAgent(agentName);
    }

    @Test
    @ExtendWith(TestDataCleanupExtension.class)
    @Tag("P2")
    @Story("AGT-03")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("UI-AGT03 Отключение агента с комментарием")
    void adminCanDisableAgentWithComment() {
        String agentName = new AgentUiFixture().prepareAuthorizedAndEnabledAgent();
        String comment = "Disabled by UI-AGT03";

        new LoginPage().open().loginAs(Config.adminUsername(), Config.adminPassword());

        AgentDetailsPage details = new ProjectsPage().openAgents().openAgentDetails(agentName);

        details.disableWithComment(comment);
        details.shouldBeDisabledWithComment(comment);
    }
}