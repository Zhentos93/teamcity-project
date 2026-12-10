package teamcity.api;

import io.qameta.allure.*;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.ResourceLock;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.models.comparison.ModelAssertions;
import teamcity.api.requests.steps.*;
import teamcity.api.specs.RequestSpecs;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@Epic("TeamCity On-Premises")
@Feature("Builds and queue")
@Owner("Мария")
public class BuildsAndQueueApiTest extends BaseApiTest {
    private static final String REQUIRES_READY_AGENT = "requires-ready-agent";
    private static final String FAILURE_STATUS_TEXT_PATTERN = "(?is).*(exit|fail|error).*";
    private static final Duration BUILD_FINISH_TIMEOUT = Duration.ofMinutes(2);
    private final AgentSteps agentSteps = new AgentSteps();

    @BeforeEach
    void prepareAgentWhenRequired(TestInfo testInfo) {
        if (testInfo.getTags().contains(REQUIRES_READY_AGENT)) {
            agentSteps.registerAgentStateRestore(AgentSteps.BUILD_AGENT_NAME);
            agentSteps.getReadyAgent();
        }
    }

    @Test
    @Tag("P0")
    @Story("BLD-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-01 Администратор может поставить сборку в очередь")
    void shouldQueueBuild() {
        BuildScenarioSteps.BuildFixture fixture = Allure.step(
                "Создание тестовой конфигурации сборки (проект, конфигурация и шаг)",
                buildScenarioSteps::createBuildWithSuccessfulStep
        );

        RequestSpecification adminSpec = Allure.step(
                "Подготовка запроса системного администратора и требования к агенту", () -> {
                    RequestSpecification spec = RequestSpecs.systemAdminSpec();
                    new BuildTypeSteps(spec).addAgentRequirementWithUnavailableName(fixture.buildTypeId());
                    return spec;
                }
        );
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);

        BuildResponse queuedBuild = Allure.step("Отправка сборки в очередь",
                () -> buildQueueSteps.queueBuild(fixture.buildTypeId())
        );

        Allure.step("Проверка ответа о постановке сборки в очередь", () -> {
            softly.assertThat(queuedBuild.getBuildTypeId()).as("сборка создана для нужной конфигурации")
                    .isEqualTo(fixture.buildTypeId());
            softly.assertThat(queuedBuild.getState()).as("состояние сборки сразу после постановки в очередь")
                    .isEqualTo(BuildState.QUEUED.getValue());
            assertNotNull(queuedBuild.getId());
        });

        Allure.step("Подтверждение через GET, что сборка сохранена", () -> {
            BuildResponse storedBuild = new BuildSteps(adminSpec).getBuild(queuedBuild.getId());
            softly.assertThat(storedBuild.getId()).as("GET вернул поставленную в очередь сборку")
                    .isEqualTo(queuedBuild.getId());
            softly.assertThat(storedBuild.getBuildTypeId()).as(
                    "сохранённая сборка привязана к нужной конфигурации").isEqualTo(fixture.buildTypeId());
        });
    }

    @Test
    @Tag("P0")
    @Tag(REQUIRES_READY_AGENT)
    @Story("BLD-02")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-02 Сборка успешно завершается")
    @ResourceLock("teamcity-agents")
    void shouldFinishBuildSuccessfully() {
        BuildScenarioSteps.BuildFixture fixture = Allure.step(
                "Создание тестовой конфигурации сборки (проект, конфигурация и успешный шаг)",
                buildScenarioSteps::createBuildWithSuccessfulStep
        );

        RequestSpecification adminSpec = Allure.step("Подготовка запроса администратора и требования к агенту",
                () -> {
                    RequestSpecification spec = RequestSpecs.systemAdminSpec();
                    new BuildTypeSteps(spec).addAgentRequirementForAgentName(
                            fixture.buildTypeId(), AgentSteps.BUILD_AGENT_NAME);
                    return spec;
                }
        );
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);

        BuildResponse queuedBuild = Allure.step("Отправка сборки в очередь",
                () -> buildQueueSteps.queueBuild(fixture.buildTypeId())
        );

        Allure.step("Проверка, что сборка получила ID", () -> assertNotNull(queuedBuild.getId()));

        BuildResponse finishedBuild = Allure.step("Ожидание завершения сборки",
                () -> new BuildSteps(adminSpec).waitForFinishedState(queuedBuild.getId(), BUILD_FINISH_TIMEOUT)
        );

        Allure.step("Проверка успешного завершения сборки через get", () -> {
            softly.assertThat(finishedBuild.getState()).as("сборка завершилась")
                    .isEqualTo(BuildState.FINISHED.getValue());
            softly.assertThat(finishedBuild.getStatus()).as("статус завершившейся сборки")
                    .isEqualTo(BuildStatus.SUCCESS.getValue());
        });
    }

    @Test
    @Tag("P0")
    @Tag(REQUIRES_READY_AGENT)
    @Story("BLD-03")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-03 Сборка с падающим шагом завершается с ошибкой")
    @ResourceLock("teamcity-agents")
    void shouldFinishBuildWithFailure() {
        BuildScenarioSteps.BuildFixture fixture = Allure.step(
                "Создание тестовой конфигурации сборки с падающим шагом",
                buildScenarioSteps::createBuildWithFailingStep
        );

        RequestSpecification adminSpec = Allure.step("Подготовка запроса администратора и требования к агенту",
                () -> {
                    RequestSpecification spec = RequestSpecs.systemAdminSpec();
                    new BuildTypeSteps(spec).addAgentRequirementForAgentName(
                            fixture.buildTypeId(), AgentSteps.BUILD_AGENT_NAME);
                    return spec;
                }
        );
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);

        BuildResponse queuedBuild = Allure.step("Отправка сборки в очередь",
                () -> buildQueueSteps.queueBuild(fixture.buildTypeId())
        );

        Allure.step("Проверка, что сборка получила ID", () -> assertNotNull(queuedBuild.getId()));

        BuildResponse finishedBuild = Allure.step("Ожидание завершения сборки",
                () -> new BuildSteps(adminSpec).waitForFinishedState(queuedBuild.getId(), BUILD_FINISH_TIMEOUT)
        );

        Allure.step("Проверка завершения сборки с ошибкой через get", () -> {
            softly.assertThat(finishedBuild.getState()).as("сборка завершилась")
                    .isEqualTo(BuildState.FINISHED.getValue());
            softly.assertThat(finishedBuild.getStatus()).as("статус завершившейся сборки")
                    .isEqualTo(BuildStatus.FAILURE.getValue());
            softly.assertThat(finishedBuild.getStatusText()).as("причина ошибки сборки указана в ответе")
                    .matches(FAILURE_STATUS_TEXT_PATTERN);
        });
    }

    @Test
    @Tag("P1")
    @Story("BLD-04")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-04 Поставленную в очередь сборку можно получить по ID")
    void shouldGetQueuedBuildById() {
        BuildScenarioSteps.BuildFixture fixture = Allure.step(
                "Создание тестовой конфигурации сборки (проект, конфигурация и шаг)",
                buildScenarioSteps::createBuildWithSuccessfulStep
        );

        RequestSpecification adminSpec = Allure.step("Подготовка запроса администратора и требования к агенту",
                () -> {
                    RequestSpecification spec = RequestSpecs.systemAdminSpec();
                    new BuildTypeSteps(spec).addAgentRequirementWithUnavailableName(fixture.buildTypeId());
                    return spec;
                }
        );

        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);

        BuildResponse queuedBuild = Allure.step("Отправка сборки в очередь",
                () -> buildQueueSteps.queueBuild(fixture.buildTypeId())
        );

        Allure.step("Проверка, что сборка получила ID", () -> assertNotNull(queuedBuild.getId()));

        BuildResponse responseFromBuild = Allure.step("Получение сборки из очереди по ID",
                () -> buildQueueSteps.getQueuedBuild(queuedBuild.getId())
        );

        Allure.step("Проверка полученной сборки", () -> {
            softly.assertThat(responseFromBuild.getId()).as(
                            "GET вернул ту же сборку, которая была поставлена в очередь")
                    .isEqualTo(queuedBuild.getId());
            softly.assertThat(responseFromBuild.getBuildTypeId()).as("сборка принадлежит нужной конфигурации")
                    .isEqualTo(fixture.buildTypeId());
            softly.assertThat(responseFromBuild.getState()).as("сборка всё ещё находится в очереди")
                    .isEqualTo(BuildState.QUEUED.getValue());
        });
    }

    @Test
    @Tag("P1")
    @Story("BLD-05")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-05 Поставленную в очередь сборку можно отменить")
    void shouldCancelQueuedBuild() {
        BuildScenarioSteps.BuildFixture fixture = Allure.step(
                "Создание тестовой конфигурации сборки (проект, конфигурация и шаг)",
                buildScenarioSteps::createBuildWithSuccessfulStep
        );

        RequestSpecification adminSpec = Allure.step("Подготовка запроса администратора и требования к агенту",
                () -> {
                    RequestSpecification spec = RequestSpecs.systemAdminSpec();
                    new BuildTypeSteps(spec).addAgentRequirementWithUnavailableName(fixture.buildTypeId());
                    return spec;
                }
        );

        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);
        BuildResponse queuedBuild = Allure.step("Отправка сборки в очередь",
                () -> buildQueueSteps.queueBuild(fixture.buildTypeId())
        );

        Allure.step("Проверка, что сборка получила ID", () -> assertNotNull(queuedBuild.getId()));

        BuildCancelRequest cancelRequest = RandomModelGenerator.generate(BuildCancelRequest.class);

        BuildResponse cancellationResponse = Allure.step("Отмена сборки в очереди",
                () -> buildQueueSteps.cancelQueuedBuild(queuedBuild.getId(), cancelRequest)
        );

        ModelAssertions comparison = new ModelAssertions(softly);
        Allure.step("Проверка ответа об отмене", () ->
                comparison.assertThatModels("build.identity", queuedBuild, cancellationResponse)
        );

        BuildResponse canceledBuild = Allure.step("Получение сохранённой отменённой сборки через get",
                () -> new BuildSteps(adminSpec).getBuildWithCancellationInfo(queuedBuild.getId())
        );

        Allure.step("Проверка состояния отменённой сборки и удаления из очереди", () -> {
            softly.assertThat(canceledBuild.getState()).as("отменённая сборка завершена")
                    .isEqualTo(BuildState.FINISHED.getValue());
            softly.assertThat(canceledBuild.getStatus()).as("статус отменённой сборки")
                    .isEqualTo(BuildStatus.UNKNOWN.getValue());
            comparison.assertThatModels("build.cancelComment", cancelRequest, canceledBuild);

            BuildsResponse queuedBuilds = buildQueueSteps.getQueuedBuilds();
            List<BuildResponse> buildsInQueue = queuedBuilds.getBuild() == null ? List.of() : queuedBuilds.getBuild();
            softly.assertThat(buildsInQueue).as("отменённой сборки больше нет в очереди")
                    .noneMatch(build -> queuedBuild.getId().equals(build.getId()));
        });
    }

    @Test
    @Tag("P1")
    @Story("BLD-08")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-08 Нельзя поставить в очередь несуществующую конфигурацию")
    void shouldRejectQueueingBuildForMissingConfiguration() {
        String missingBuildTypeId = Allure.step("Генерация ID несуществующей конфигурации",
                () -> UUID.randomUUID().toString()
        );
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(RequestSpecs.systemAdminSpec());

        Allure.step("Попытка поставить в очередь несуществующую конфигурацию (ожидается 404)",
                () -> buildQueueSteps.queueBuildExpectingNotFound(missingBuildTypeId)
        );

        Allure.step("Проверка get, что несуществующая конфигурация не попала в очередь", () -> {
            BuildsResponse queuedBuilds = buildQueueSteps.getQueuedBuilds();
            List<BuildResponse> buildsInQueue = queuedBuilds.getBuild() == null ? List.of() : queuedBuilds.getBuild();
            softly.assertThat(buildsInQueue).as("несуществующая конфигурация не появилась в очереди")
                    .noneMatch(build -> missingBuildTypeId.equals(build.getBuildTypeId()));
        });
    }
}
