package teamcity.api;

import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Owner;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.configs.Config;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.steps.AgentSteps;
import teamcity.api.steps.BuildQueueSteps;
import teamcity.api.steps.BuildScenarioSteps;
import teamcity.api.steps.BuildSteps;
import teamcity.api.steps.ProjectSteps;
import teamcity.api.steps.ServerSteps;
import teamcity.api.steps.UserSteps;

import java.time.Duration;
import java.util.List;

@Epic("TeamCity On-Premises")
@Feature("Agents and server")
@Owner("Khava")
@ResourceLock("teamcity-agents")
public class AgentAndServerTest extends BaseApiTest {
    private static final Logger LOGGER = LoggerFactory.getLogger(AgentAndServerTest.class);
    // песочница для тестов, меняющих состояние агента; build-агент (agent.build.name) под билды
    private static final String AGENT_NAME = Config.agentName();

    private final AgentSteps agentSteps = new AgentSteps();
    private final ServerSteps serverSteps = new ServerSteps();
    private final UserSteps userSteps = new UserSteps();
    private final ProjectSteps adminProjectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());

    private record AgentState(boolean authorized, boolean enabled) {}

    private AgentState initialAgentState;

    @BeforeEach
    void rememberAgentState() {
        initialAgentState = null;
        initialAgentState = new AgentState(
                agentSteps.isAuthorized(AGENT_NAME),
                agentSteps.isEnabled(AGENT_NAME));
    }

    @AfterEach
    void restoreAgentState() {
        if (initialAgentState == null) {
            return;
        }

        LOGGER.info("[CLEANUP] Restoring agent: authorized={}, enabled={}",
                initialAgentState.authorized(), initialAgentState.enabled());

        // enabled меняем только у авторизованного агента, поэтому порядок именно такой
        agentSteps.setAuthorized(AGENT_NAME, true);
        try {
            agentSteps.setEnabled(AGENT_NAME, initialAgentState.enabled());
        } finally {
            agentSteps.setAuthorized(AGENT_NAME, initialAgentState.authorized());
        }
    }

    @Test
    @Tag("P0")
    @Story("AGT-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("AGT-01 Есть агент, готовый выполнить тестовую конфигурацию")
    void shouldFindReadyAgent() {
        AgentResponse readyAgent = agentSteps.getReadyAgent();
        BuildScenarioSteps.BuildFixture fixture = buildScenarioSteps.createBuildWithSuccessfulStep();

        List<AgentResponse> readyAgents = agentSteps.findReadyAgents();

        softly.assertThat(readyAgents).as("список готовых агентов").isNotEmpty();
        softly.assertThat(readyAgents).as("build-агент в списке готовых")
                .extracting(AgentResponse::getName).contains(readyAgent.getName());
        readyAgents.forEach(agent -> {
            softly.assertThat(agent.getConnected()).as("connected").isTrue();
            softly.assertThat(agent.getAuthorized()).as("authorized").isTrue();
            softly.assertThat(agent.getEnabled()).as("enabled").isTrue();
        });
        softly.assertThat(agentSteps.waitForCompatibleBuildType(
                        AgentSteps.BUILD_AGENT_NAME, fixture.buildTypeId(), 20))
                .as("тестовая конфигурация в списке совместимых для build-агента")
                .isTrue();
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
    }

    @Test
    @Tag("P2")
    @Story("AGT-03")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("AGT-03 Снятие авторизации с агента")
    void shouldUnauthorizeAgent() {
        agentSteps.setAuthorized(AGENT_NAME, true);

        agentSteps.setAuthorized(AGENT_NAME, false);

        softly.assertThat(agentSteps.getAgent(AGENT_NAME).getAuthorized()).as("authorized в JSON агента").isFalse();
        softly.assertThat(agentSteps.isAuthorized(AGENT_NAME)).as("GET .../authorizedInfo").isFalse();
    }

    @Test
    @Tag("P1")
    @Story("AGT-04")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("AGT-04 Выключенный агент не берёт билды, сборка остаётся в очереди")
    void disabledAgentDoesNotTakeBuilds() throws InterruptedException {
        Duration queueObservation = Duration.ofSeconds(15);
        Duration queuePollInterval = Duration.ofSeconds(1);
        Duration buildFinishTimeout = Duration.ofMinutes(2);

        RequestSpecification adminSpec = RequestSpecs.systemAdminSpec();
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);
        BuildSteps buildSteps = new BuildSteps(adminSpec);
        String buildAgent = AgentSteps.BUILD_AGENT_NAME;

        agentSteps.setAuthorized(AGENT_NAME, false); // песочница не должна подхватить сборку
        BuildScenarioSteps.BuildFixture fixture =
                buildScenarioSteps.createBuildWithSuccessfulStep();

        boolean initiallyEnabled = agentSteps.isEnabled(buildAgent);
        Assertions.assertTrue(initiallyEnabled, "Build-агент должен быть включён до теста");
        Assertions.assertTrue(
                agentSteps.waitForCompatibleBuildType(buildAgent, fixture.buildTypeId(), 20),
                "Тестовая конфигурация должна быть совместима с build-агентом");

        int buildId;
        try {
            agentSteps.setEnabled(buildAgent, false);
            Assertions.assertFalse(agentSteps.isEnabled(buildAgent), "Build-агент должен быть выключен");

            buildId = buildQueueSteps.queueBuild(fixture.buildTypeId()).getId();

            long deadline = System.nanoTime() + queueObservation.toNanos();
            String state = buildSteps.getBuild(buildId).getState();

            while ("queued".equals(state) && System.nanoTime() < deadline) {
                Thread.sleep(queuePollInterval.toMillis());
                state = buildSteps.getBuild(buildId).getState();
            }

            softly.assertThat(state)
                    .as("состояние сборки %s при выключенном build-агенте", buildId)
                    .isEqualTo("queued");
        } finally {
            agentSteps.setEnabled(buildAgent, initiallyEnabled);
        }

        BuildResponse finished = buildSteps.waitForFinish(buildId, buildFinishTimeout);
        softly.assertThat(finished.getStatus())
                .as("результат сборки %s после включения build-агента", buildId)
                .isEqualTo("SUCCESS");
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

        softly.assertThat(agentSteps.getAgent(AGENT_NAME).getEnabled()).as("enabled в JSON агента").isTrue();
        softly.assertThat(agentSteps.isEnabled(AGENT_NAME)).as("GET .../enabledInfo").isTrue();
    }

    @Test
    @Tag("P2")
    @Story("AGT-06")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("AGT-06 Создание и удаление пула агентов")
    void shouldCreateAndDeleteAgentPool() {
        AgentPoolResponse pool = poolSteps.createWithRandomName();
        Integer poolId = pool.getId();
        Assertions.assertNotNull(poolId, "В ответе на создание пула должен быть ID");

        AgentPoolResponse savedPool = poolSteps.get(poolId);
        softly.assertThat(savedPool.getName())
                .as("имя созданного пула")
                .isEqualTo(pool.getName());

        poolSteps.delete(poolId);
        poolSteps.checkNotFound(poolId);
    }

    @Test
    @Tag("P2")
    @Story("AGT-07")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("AGT-07 Перенос агента в пул")
    void shouldMoveAgentToPool() {
        agentSteps.setAuthorized(AGENT_NAME, true);
        AgentResponse originalAgent = agentSteps.getAgent(AGENT_NAME);
        int agentId = originalAgent.getId();
        int originalPoolId = originalAgent.getPool().getId();

        AgentPoolResponse pool = poolSteps.createWithRandomName();
        try {
            poolSteps.addAgent(pool.getId(), agentId);

            AgentResponse agent = agentSteps.getAgent(AGENT_NAME);
            softly.assertThat(agent.getPool().getId()).as("агент в новом пуле").isEqualTo(pool.getId());
        } finally {
            poolSteps.addAgent(originalPoolId, agentId);
        }
    }

    @Test
    @Tag("P2")
    @Story("AGT-08")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("AGT-08 Привязка проекта к пулу и отвязка")
    void shouldAttachAndDetachProject() {
        AgentPoolResponse pool = poolSteps.createWithRandomName();
        ProjectResponse project = adminProjectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));
        try {
            poolSteps.addProject(pool.getId(), project.getId());
            softly.assertThat(projectIdsOf(pool.getId())).as("проект в пуле").contains(project.getId());

            poolSteps.removeProject(pool.getId(), project.getId());
            softly.assertThat(projectIdsOf(pool.getId())).as("проект отвязан").doesNotContain(project.getId());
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
        CreateUserRequest viewer = adminSteps.createUserWithRole(Role.PROJECT_VIEWER, "p:_Root");
        agentSteps.setAuthorized(AGENT_NAME, true);

        agentSteps.checkChangeAuthorizationForbidden(
                userSteps.authenticatedSpec(viewer), AGENT_NAME, false);

        softly.assertThat(agentSteps.isAuthorized(AGENT_NAME))
                .as("авторизация агента не изменилась").isTrue();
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
        return projects.getProject().stream().map(ProjectResponse::getId).toList();
    }
}
