package teamcity.api;

import common.extensions.AgentStateExtension;
import io.qameta.allure.*;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import teamcity.api.configs.Config;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.models.comparison.ModelAssertions;
import teamcity.api.models.comparison.ModelComparisonRule;
import teamcity.api.requests.steps.*;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.time.Duration;
import java.util.List;

@Epic("TeamCity On-Premises")
@Feature("Agents and server")
@Owner("Khava")
@ResourceLock("teamcity-agents")
public class AgentAndServerApiTest extends BaseApiTest {
    private static final String AGENT_NAME = Config.agentName();
    private static final String AUTHORIZED_INFO_LABEL = "GET .../authorizedInfo";
    private static final String ENABLED_INFO_LABEL = "GET .../enabledInfo";
    private static final int COMPATIBILITY_TIMEOUT_SECONDS = 20;
    private static final Duration QUEUE_OBSERVATION_WINDOW = Duration.ofSeconds(15);
    private static final Duration BUILD_FINISH_TIMEOUT = Duration.ofMinutes(2);

    private final RequestSpecification adminSpec = RequestSpecs.systemAdminSpec();

    private final AgentSteps agentSteps = new AgentSteps();
    private final ServerSteps serverSteps = new ServerSteps();
    private final UserSteps userSteps = new UserSteps();
    private final ProjectSteps adminProjectSteps = new ProjectSteps(adminSpec);
    private final BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);
    private final BuildSteps buildSteps = new BuildSteps(adminSpec);
    private final BuildTypeSteps buildTypeSteps = new BuildTypeSteps(adminSpec);

    @Test
    @Tag("P0")
    @Story("AGT-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("AGT-01 Есть агент, готовый выполнить тестовую конфигурацию")
    void shouldFindReadyAgent() {
        String buildAgentName = AgentSteps.BUILD_AGENT_NAME;
        agentSteps.registerAgentStateRestore(buildAgentName);
        agentSteps.getReadyAgent();

        BuildScenarioSteps.BuildFixture fixture =
                buildScenarioSteps.createBuildWithSuccessfulStep();
        List<AgentResponse> readyAgents = agentSteps.findReadyAgents();

        softly.assertThat(readyAgents)
                .as("build-агент %s в списке готовых", buildAgentName)
                .extracting(AgentResponse::getName)
                .contains(buildAgentName);

        AgentResponse expectedReadyAgent = new AgentResponse();
        expectedReadyAgent.setConnected(true);
        expectedReadyAgent.setAuthorized(true);
        expectedReadyAgent.setEnabled(true);

        ModelAssertions comparison = new ModelAssertions(softly);
        readyAgents.forEach(agent ->
                comparison.assertThatModels(ModelComparisonRule.AGENT_READY, expectedReadyAgent, agent));

        softly.assertThat(agentSteps.waitForCompatibleBuildType(
                        buildAgentName, fixture.buildTypeId(), COMPATIBILITY_TIMEOUT_SECONDS))
                .as("тестовая конфигурация совместима с агентом %s", buildAgentName)
                .isTrue();

        AgentResponse buildAgent = agentSteps.getAgent(buildAgentName);
        comparison.assertThatModels(ModelComparisonRule.AGENT_READY, expectedReadyAgent, buildAgent);
    }

    @Test
    @ExtendWith(AgentStateExtension.class)
    @Tag("P0")
    @Story("AGT-02")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("AGT-02 Авторизация агента")
    void shouldAuthorizeAgent() {
        Allure.step("Предусловие: снимаем авторизацию с агента", () -> {
            agentSteps.setAuthorized(AGENT_NAME, false);
            Assertions.assertFalse(agentSteps.isAuthorized(AGENT_NAME));
        });

        Allure.step("Авторизуем агента", () -> agentSteps.setAuthorized(AGENT_NAME, true));

        AgentResponse agent = agentSteps.getAgent(AGENT_NAME);
        AgentResponse expected = new AgentResponse();
        expected.setName(AGENT_NAME);
        expected.setAuthorized(true);

        new ModelAssertions(softly).assertThatModels(ModelComparisonRule.AGENT_AUTHORIZED, expected, agent);
        softly.assertThat(agentSteps.isAuthorized(AGENT_NAME))
                .as(AUTHORIZED_INFO_LABEL)
                .isTrue();
    }

    @Test
    @ExtendWith(AgentStateExtension.class)
    @Tag("P2")
    @Story("AGT-03")
    @Severity(SeverityLevel.MINOR)
    @DisplayName("AGT-03 Снятие авторизации с агента")
    void shouldUnauthorizeAgent() {
        agentSteps.setAuthorized(AGENT_NAME, true);

        agentSteps.setAuthorized(AGENT_NAME, false);

        new ModelAssertions(softly).assertThatModels(
                ModelComparisonRule.AGENT_AUTHORIZATION, new AgentStatus(false), agentSteps.getAgent(AGENT_NAME));
        softly.assertThat(agentSteps.isAuthorized(AGENT_NAME))
                .as(AUTHORIZED_INFO_LABEL)
                .isFalse();
    }

    @Test
    @ExtendWith(AgentStateExtension.class)
    @Tag("P1")
    @Story("AGT-04")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("AGT-04 Выключенный агент не берёт билды, сборка остаётся в очереди")
    void disabledAgentDoesNotTakeBuilds() throws InterruptedException {
        String buildAgent = AgentSteps.BUILD_AGENT_NAME;

        agentSteps.setAuthorized(AGENT_NAME, false); // Песочница не должна подхватить сборку.
        BuildScenarioSteps.BuildFixture fixture =
                buildScenarioSteps.createBuildWithSuccessfulStep();
        buildTypeSteps.addAgentRequirementForAgentName(fixture.buildTypeId(), buildAgent);

        boolean initiallyEnabled = agentSteps.isEnabled(buildAgent);
        Assertions.assertTrue(initiallyEnabled, "Build-агент должен быть включён до теста");
        Assertions.assertTrue(
                agentSteps.waitForCompatibleBuildType(
                        buildAgent, fixture.buildTypeId(), COMPATIBILITY_TIMEOUT_SECONDS),
                "Тестовая конфигурация должна быть совместима с build-агентом");

        agentSteps.registerEnabledRestore(buildAgent, initiallyEnabled);
        agentSteps.setEnabled(buildAgent, false);
        Assertions.assertFalse(
                agentSteps.isEnabled(buildAgent), "Build-агент должен быть выключен");

        int buildId = buildQueueSteps.queueBuild(fixture.buildTypeId()).getId();
        BuildResponse observedBuild =
                buildSteps.observeBuildInQueue(buildId, QUEUE_OBSERVATION_WINDOW);

        ModelAssertions comparison = new ModelAssertions(softly);
        BuildResponse expectedQueued = BuildResponse.builder()
                .state(BuildState.QUEUED.getValue())
                .build();
        comparison.assertThatModels(ModelComparisonRule.BUILD_STATE, expectedQueued, observedBuild);

        agentSteps.setEnabled(buildAgent, initiallyEnabled);
        BuildResponse finished = buildSteps.waitForFinishedState(buildId, BUILD_FINISH_TIMEOUT);

        BuildResponse expectedFinished = BuildResponse.builder()
                .state(BuildState.FINISHED.getValue())
                .status(BuildStatus.SUCCESS.getValue())
                .build();
        comparison.assertThatModels(ModelComparisonRule.BUILD_FINISHED, expectedFinished, finished);
    }

    @Test
    @ExtendWith(AgentStateExtension.class)
    @Tag("P1")
    @Story("AGT-05")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("AGT-05 Включение агента")
    void shouldEnableAgent() {
        agentSteps.setAuthorized(AGENT_NAME, true);
        agentSteps.setEnabled(AGENT_NAME, false);

        agentSteps.setEnabled(AGENT_NAME, true);

        new ModelAssertions(softly).assertThatModels(
                ModelComparisonRule.AGENT_ENABLED, new AgentStatus(true), agentSteps.getAgent(AGENT_NAME));
        softly.assertThat(agentSteps.isEnabled(AGENT_NAME))
                .as(ENABLED_INFO_LABEL)
                .isTrue();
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
        new ModelAssertions(softly).assertThatModels(ModelComparisonRule.POOL_SAVED, pool, savedPool);

        poolSteps.delete(poolId);
        poolSteps.checkNotFound(poolId);
    }

    @Test
    @ExtendWith(AgentStateExtension.class)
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
        poolSteps.registerAgentPoolRestore(agentId, originalPoolId);
        poolSteps.addAgent(pool.getId(), agentId);

        AgentResponse movedAgent = agentSteps.getAgent(AGENT_NAME);
        new ModelAssertions(softly).assertThatModels(ModelComparisonRule.AGENT_POOL, pool, movedAgent);
    }

    @Test
    @Tag("P2")
    @Story("AGT-08")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("AGT-08 Привязка проекта к пулу и отвязка")
    void shouldAttachAndDetachProject() {
        AgentPoolResponse pool = poolSteps.createWithRandomName();
        ProjectResponse project =
                adminProjectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));

        poolSteps.addProject(pool.getId(), project.getId());

        softly.assertThat(poolSteps.getProjectIds(pool.getId()))
                .as("проект в пуле")
                .contains(project.getId());

        poolSteps.removeProject(pool.getId(), project.getId());

        softly.assertThat(poolSteps.getProjectIds(pool.getId()))
                .as("проект отвязан")
                .doesNotContain(project.getId());
    }

    @Test
    @Tag("P2")
    @Story("AGT-09")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("AGT-09 Негативный: пул агентов с дубликатом имени")
    void shouldRejectDuplicatePoolName() {
        AgentPoolResponse pool = poolSteps.createWithRandomName();
        String poolName = pool.getName();
        List<Integer> poolIdsBefore = poolSteps.getPoolIdsByName(poolName);

        Assertions.assertEquals(
                List.of(pool.getId()),
                poolIdsBefore,
                "До запроса должен быть один пул с этим именем"
        );

        Response response = poolSteps.tryCreateDuplicate(poolName);

        List<Integer> poolIdsAfter =
                poolSteps.getPoolIdsAndRegisterUnexpectedPools(poolName, poolIdsBefore);

        softly.assertThat(poolIdsAfter)
                .as("После отклонения запроса остался только исходный пул")
                .containsExactly(pool.getId());

        ErrorResponse error = response.then()
                .spec(ResponseSpecs.badRequest())
                .extract()
                .as(ErrorResponse.class);

        softly.assertThat(error.getErrors())
                .as("TeamCity сообщает о дубликате имени пула %s", poolName)
                .extracting(ErrorItem::getMessage)
                .anyMatch(message -> ErrorMessages.isDuplicateNameError(message, poolName));
    }

    @Test
    @ExtendWith(AgentStateExtension.class)
    @Tag("P1")
    @Story("AGT-10")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("AGT-10 Негативный: пользователь без прав администратора не может менять авторизацию агента")
    void nonAdminCannotChangeAgentAuthorization() {
        CreateUserRequest viewer = adminSteps.createUserWithRole(
                Role.PROJECT_VIEWER,
                Locator.PROJECT.of(ProjectIds.ROOT_PROJECT_ID));

        agentSteps.setAuthorized(AGENT_NAME, true);

        agentSteps.checkChangeAuthorizationForbidden(
                userSteps.authenticatedSpec(viewer), AGENT_NAME, false);

        softly.assertThat(agentSteps.isAuthorized(AGENT_NAME))
                .as("авторизация агента не изменилась")
                .isTrue();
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
}
