
package teamcity.api;

import io.qameta.allure.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.configs.Config;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.steps.*;

import java.util.List;

@Epic("TeamCity On-Premises")
@Feature("Agents and server")
@Owner("Khava")
@ResourceLock("teamcity-agents")
public class AgentAndServerTest extends BaseApiTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(AgentAndServerTest.class);
    private static final String AGENT_NAME = Config.agentName();

    private final AgentSteps agentSteps = new AgentSteps();
    private final ServerSteps serverSteps = new ServerSteps();
    private final UserSteps userSteps = new UserSteps();
    private final ProjectSteps adminProjectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());

    private boolean initiallyAuthorized;
    private boolean initiallyEnabled;

    @BeforeEach
    void rememberAgentState() {
        initiallyAuthorized = agentSteps.isAuthorized(AGENT_NAME);
        initiallyEnabled = agentSteps.isEnabled(AGENT_NAME);
    }

    @AfterEach
    void restoreAgentState() {
        LOGGER.info("[CLEANUP] Restoring agent: authorized={}, enabled={}",
                initiallyAuthorized, initiallyEnabled);

        // enabled меняем только у авторизованного агента, поэтому порядок именно такой
        agentSteps.setAuthorized(AGENT_NAME, true);
        agentSteps.setEnabled(AGENT_NAME, initiallyEnabled);
        agentSteps.setAuthorized(AGENT_NAME, initiallyAuthorized);
    }

    @Test
    @Tag("P0")
    @Story("AGT-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("AGT-01 (часть 1) Есть агент, готовый выполнять билды")
    void shouldFindReadyAgent() {
        AgentResponse readyAgent = agentSteps.getReadyAgent();

        List<AgentResponse> readyAgents = agentSteps.findReadyAgents();

        softly.assertThat(readyAgents).as("список готовых агентов").isNotEmpty();
        softly.assertThat(readyAgents).as("готовый агент из getReadyAgent() в списке")
                .extracting(AgentResponse::getName).contains(readyAgent.getName());

        readyAgents.forEach(agent -> {
            softly.assertThat(agent.getConnected()).as("connected").isTrue();
            softly.assertThat(agent.getAuthorized()).as("authorized").isTrue();
            softly.assertThat(agent.getEnabled()).as("enabled").isTrue();
        });

        // TODO: вторая часть AGT-01 (compatibleBuildTypes) после BT-08 (QA 2)
    }

    @Test
    @Tag("P0")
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

        softly.assertThat(agent.getName()).isEqualTo(AGENT_NAME);
        softly.assertThat(agent.getAuthorized()).as("authorized в JSON агента").isTrue();
        softly.assertThat(agentSteps.isAuthorized(AGENT_NAME)).as("GET .../authorizedInfo").isTrue();

        LOGGER.info("[AGT-02] Response assertions passed");
    }

    @Test
    @Tag("P2")
    @Story("AGT-03")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("AGT-03 Снятие авторизации с агента")
    void shouldUnauthorizeAgent() {
        agentSteps.setAuthorized(AGENT_NAME, true);

        agentSteps.setAuthorized(AGENT_NAME, false);

        softly.assertThat(agentSteps.getAgent(AGENT_NAME).getAuthorized())
                .as("authorized в JSON агента").isFalse();
        softly.assertThat(agentSteps.isAuthorized(AGENT_NAME))
                .as("GET .../authorizedInfo").isFalse();
    }

    @Test
    @Tag("P1")
    @Story("AGT-05")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("AGT-05 Включение агента")
    void shouldEnableAgent() {
        agentSteps.setAuthorized(AGENT_NAME, true);
        agentSteps.setEnabled(AGENT_NAME, false);

        agentSteps.setEnabled(AGENT_NAME, true);

        softly.assertThat(agentSteps.getAgent(AGENT_NAME).getEnabled())
                .as("enabled в JSON агента").isTrue();
        softly.assertThat(agentSteps.isEnabled(AGENT_NAME))
                .as("GET .../enabledInfo").isTrue();
    }

    @Test
    @Tag("P2")
    @Story("AGT-06")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("AGT-06 Создание и удаление пула агентов")
    void shouldCreateAndDeleteAgentPool() {
        AgentPoolResponse pool = poolSteps.createWithRandomName();

        softly.assertThat(pool.getId()).as("id пула").isNotNull();
        softly.assertThat(poolSteps.get(pool.getId()).getName())
                .as("имя пула").isEqualTo(pool.getName());

        poolSteps.delete(pool.getId());
        poolSteps.checkNotFound(pool.getId());
    }

    @Test
    @Tag("P2")
    @Story("AGT-07")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("AGT-07 Перенос агента в пул")
    void shouldMoveAgentToPool() {
        agentSteps.setAuthorized(AGENT_NAME, true);
        int agentId = agentSteps.getAgent(AGENT_NAME).getId();

        AgentPoolResponse pool = poolSteps.createWithRandomName();

        try {
            poolSteps.addAgent(pool.getId(), agentId);

            AgentResponse agent = agentSteps.getAgent(AGENT_NAME);
            softly.assertThat(agent.getPool().getId())
                    .as("агент в новом пуле").isEqualTo(pool.getId());
        } finally {
            poolSteps.addAgent(AgentPoolSteps.DEFAULT_POOL_ID, agentId);
        }
    }

    @Test
    @Tag("P2")
    @Story("AGT-08")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("AGT-08 Привязка проекта к пулу и отвязка")
    void shouldAttachAndDetachProject() {
        AgentPoolResponse pool = poolSteps.createWithRandomName();
        ProjectResponse project = adminProjectSteps.create(
                RandomModelGenerator.generate(CreateProjectRequest.class));

        try {
            poolSteps.addProject(pool.getId(), project.getId());

            softly.assertThat(projectIdsOf(pool.getId()))
                    .as("проект в пуле").contains(project.getId());

            poolSteps.removeProject(pool.getId(), project.getId());

            softly.assertThat(projectIdsOf(pool.getId()))
                    .as("проект отвязан").doesNotContain(project.getId());
        } finally {
            adminProjectSteps.delete(project.getId());
        }
    }

    @Test
    @Tag("P2")
    @Story("AGT-09")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("AGT-09 Негативный: пул агентов с дубликатом имени")
    void shouldRejectDuplicatePoolName() {
        AgentPoolResponse pool = poolSteps.createWithRandomName();

        poolSteps.checkDuplicateRejected(pool.getName());
    }

    @Test
    @Tag("P1")
    @Story("AGT-10")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("AGT-10 Негативный: пользователь без прав администратора не может менять авторизацию агента")
    void nonAdminCannotChangeAgentAuthorization() {
        CreateUserRequest viewer = adminSteps.createUserWithRole(
                Role.PROJECT_VIEWER, "p:_Root");

        try {
            agentSteps.setAuthorized(AGENT_NAME, true);

            agentSteps.checkChangeAuthorizationForbidden(
                    userSteps.authenticatedSpec(viewer), AGENT_NAME, false);

            softly.assertThat(agentSteps.isAuthorized(AGENT_NAME))
                    .as("авторизация агента не изменилась").isTrue();
        } finally {
            adminSteps.deleteUser(viewer);
        }
    }

    @Test
    @Tag("P1")
    @Story("AGT-11")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("AGT-11 Информация о сервере")
    void shouldReturnServerInfo() {
        ServerResponse server = serverSteps.getServerInfo();

        softly.assertThat(server.getVersion()).as("version").isNotBlank();
        softly.assertThat(server.getBuildNumber()).as("buildNumber").isNotBlank();
        softly.assertThat(server.getStartTime()).as("startTime").isNotBlank();
    }

    @Test
    @Tag("P1")
    @Story("AGT-12")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("AGT-12 Состояние сервера (health)")
    void shouldReturnHealthStatus() {
        serverSteps.checkHealth();
    }

    private List<String> projectIdsOf(int poolId) {
        AgentPoolResponse.Projects projects = poolSteps.get(poolId).getProjects();

        if (projects == null || projects.getProject() == null) {
            return List.of();
        }

        return projects.getProject().stream()
                .map(ProjectResponse::getId)
                .toList();
    }
}
