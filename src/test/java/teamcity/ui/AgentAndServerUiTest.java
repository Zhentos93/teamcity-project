package teamcity.ui;

import common.extensions.TestDataCleanupExtension;
import io.qameta.allure.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import teamcity.api.configs.Config;
import teamcity.api.requests.steps.AgentSteps;
import teamcity.ui.pages.LoginPage;
import teamcity.ui.pages.ProjectsPage;
import teamcity.ui.support.AgentUiFixture;

import java.util.UUID;

@Epic("TeamCity On-Premises")
@Feature("Agents and server")
@Owner("Khava")
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("teamcity-agents")
public class AgentAndServerUiTest extends BaseUITest {
    private static final String DISABLE_COMMENT_PREFIX = "Disabled by UI-AGT-03 ";

    private final AgentSteps agentSteps = new AgentSteps();

    @Test
    @Tag("P1")
    @Story("UI-AGT-01")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("UI-AGT-01 Агент виден в списке и подключён")
    void adminCanSeeBuildAgent() {
        String agentName = AgentSteps.BUILD_AGENT_NAME;

        new LoginPage()
                .open()
                .login(Config.adminUsername(), Config.adminPassword())
                .getPage(ProjectsPage.class)
                .openAgents()
                .shouldShowAgent(agentName)
                .openAgentDetails(agentName)
                .shouldBeConnected();

        softly.assertThat(agentSteps.getAgent(agentName).getConnected())
                .as("Агент %s подключён по данным API", agentName)
                .isTrue();
    }

    @Test
    @ExtendWith(TestDataCleanupExtension.class)
    @Tag("P1")
    @Story("UI-AGT-02")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("UI-AGT-02 Авторизация агента через интерфейс")
    void adminCanAuthorizeAgent() {
        String agentName = new AgentUiFixture().prepareUnauthorizedAgent();

        new LoginPage()
                .open()
                .login(Config.adminUsername(), Config.adminPassword())
                .getPage(ProjectsPage.class)
                .openAgents()
                .openUnauthorizedAgent(agentName)
                .authorize()
                .shouldBeAuthorized()
                .shouldBeConnected()
                .openAgentsOverview()
                .shouldShowAgent(agentName);

        softly.assertThat(agentSteps.isAuthorized(agentName))
                .as("Агент %s авторизован по данным API", agentName)
                .isTrue();
    }

    @Test
    @ExtendWith(TestDataCleanupExtension.class)
    @Tag("P2")
    @Story("UI-AGT-03")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("UI-AGT-03 Отключение агента с комментарием")
    void adminCanDisableAgentWithComment() {
        String agentName = new AgentUiFixture().prepareAuthorizedAndEnabledAgent();
        String comment = DISABLE_COMMENT_PREFIX + UUID.randomUUID();

        new LoginPage()
                .open()
                .login(Config.adminUsername(), Config.adminPassword())
                .getPage(ProjectsPage.class)
                .openAgents()
                .openAgentDetails(agentName)
                .disableWithComment(comment)
                .shouldBeDisabledWithComment(comment);

        softly.assertThat(agentSteps.isEnabled(agentName))
                .as("Агент %s отключён по данным API", agentName)
                .isFalse();
    }
}
