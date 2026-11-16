package teamcity.api;

import io.qameta.allure.*;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.models.AgentResponse;
import teamcity.api.steps.AgentSteps;

@Epic("TeamCity On-Premises")
@Feature("Agents")
@Owner("Khava")
@Tag("P0")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ResourceLock("teamcity-agents")
public class AgentAndServerTest {
    private static final Logger LOGGER = LoggerFactory.getLogger(AgentAndServerTest.class);
    private static final String AGENT_NAME = "agent-1";

    private final AgentSteps agentSteps = new AgentSteps();
    private boolean initiallyAuthorized;

    @BeforeEach
    void rememberAgentState() {
        initiallyAuthorized = agentSteps.isAuthorized(AGENT_NAME);
    }

    @AfterEach
    void restoreAgentState() {
        LOGGER.info("[CLEANUP] Restoring agent authorization: {}", initiallyAuthorized);
        agentSteps.setAuthorized(AGENT_NAME, initiallyAuthorized);
    }

    @Test
    @Story("AGT-02")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("AGT-02 Авторизация агента")
    void shouldAuthorizeAgent() {
        LOGGER.info("[AGT-02] Test started");

        Allure.step("Предусловие: снимаем авторизацию с агента", () -> {
            agentSteps.setAuthorized(AGENT_NAME, false);
            Assertions.assertFalse(agentSteps.isAuthorized(AGENT_NAME));
        });

        Allure.step("Авторизуем агента", () -> agentSteps.setAuthorized(AGENT_NAME, true));

        AgentResponse agent = agentSteps.getAgent(AGENT_NAME);

        SoftAssertions softly = new SoftAssertions();
        softly.assertThat(agent.getName()).isEqualTo(AGENT_NAME);
        softly.assertThat(agent.getAuthorized()).as("authorized в JSON агента").isTrue();
        softly.assertThat(agentSteps.isAuthorized(AGENT_NAME)).as("GET .../authorizedInfo").isTrue();
        softly.assertAll();
        LOGGER.info("[AGT-02] Response assertions passed");
    }
}