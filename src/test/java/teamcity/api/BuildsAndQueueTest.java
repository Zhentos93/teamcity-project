package teamcity.api;

import io.qameta.allure.*;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.ResourceLock;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.models.comparison.ModelAssertions;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.steps.*;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Epic("TeamCity On-Premises")
@Feature("Builds and queue")
@Owner("Мария")
public class BuildsAndQueueTest extends BaseApiTest {
    private static final String REQUIRES_READY_AGENT = "requires-ready-agent";
    private final AgentSteps agentSteps = new AgentSteps();

    @BeforeEach
    void prepareAgentWhenRequired(TestInfo testInfo) {
        if (testInfo.getTags().contains(REQUIRES_READY_AGENT)) {
            agentSteps.getReadyAgent();
        }
    }

    @Test
    @Tag("P0")
    @Story("BLD-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-01 Администратор может поставить сборку в очередь")
    void shouldQueueBuild() {
        // Шаг 1: Создание тестовой конфигурация сборки (проект + конф сборки + шаг)
        // fixture — объект с ID проекта и конфигурацией.
        BuildScenarioSteps.BuildFixture fixture = buildScenarioSteps.createBuildWithSuccessfulStep();

        // Шаг 2: подготовка запроса от имени системного администратора
        RequestSpecification adminSpec = RequestSpecs.systemAdminSpec();
        // Проверка только про очередь: агент не должен успеть запустить билд до очистки фикстуры.
        new BuildTypeSteps(adminSpec).addAgentRequirementWithUnavailableName(fixture.buildTypeId());
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);

        // Шаг 3: Сборка отправляется в очередь
        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());

        // Шаг 4: Проверяется ответ от TeamCity
        softly.assertThat(queuedBuild.getId()).as("TeamCity вернул ID поставленной в очередь сборки")
                .isNotNull();
        BuildResponse expectedQueued = BuildResponse.builder()
                .buildTypeId(fixture.buildTypeId())
                .state(BuildState.QUEUED.getValue())
                .build();
        ModelAssertions comparison = new ModelAssertions(softly);
        comparison.assertThatModels("build.queued", expectedQueued, queuedBuild);

        if (queuedBuild.getId() == null) {
            throw new AssertionError("TeamCity did not return the queued build ID");
        }

        // Шаг 5: GET подтверждение, что сборка сохранена
        BuildResponse storedBuild = new BuildSteps(adminSpec).getBuild(queuedBuild.getId());

        BuildResponse expectedSaved = BuildResponse.builder()
                .id(queuedBuild.getId())
                .buildTypeId(fixture.buildTypeId())
                .build();
        comparison.assertThatModels("build.saved", expectedSaved, storedBuild);
    }

    @Test
    @Disabled("Временно отключён: TeamCity отменяет сборку как unknown build; разбираемся с агентом")
    @Tag("P0")
    @Tag(REQUIRES_READY_AGENT)
    @Story("BLD-02")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-02 Сборка успешно завершается")
    @ResourceLock("teamcity-agents")
    void shouldFinishBuildSuccessfully() {
        // Шаг 1: Создание тестовой конфигурация сборки (проект + конф сборки + шаг)
        BuildScenarioSteps.BuildFixture fixture = buildScenarioSteps.createBuildWithSuccessfulStep();
        RequestSpecification adminSpec = RequestSpecs.systemAdminSpec();
        new BuildTypeSteps(adminSpec).addAgentRequirementForAgentName(fixture.buildTypeId(), AgentSteps.BUILD_AGENT_NAME);

        //Шаг 2: подготовка запроса от имени системного администратора
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);

        // Шаг 3: Сборка отправляется в очередь
        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());

        if (queuedBuild.getId() == null) {
            throw new AssertionError("TeamCity did not return the queued build ID");
        }

        // Шаг 4: Ожидание состояния finished (GET-прооверка достигнутого состояния реализована внутри)
        BuildSteps buildSteps = new BuildSteps(adminSpec);
        BuildResponse finishedBuild = buildSteps.waitForFinishedState(queuedBuild.getId(), Duration.ofMinutes(2));

        BuildResponse expectedFinished = BuildResponse.builder()
                .state(BuildState.FINISHED.getValue())
                .status(BuildStatus.SUCCESS.getValue())
                .build();
        new ModelAssertions(softly).assertThatModels("build.finished", expectedFinished, finishedBuild);
    }

    @Test
    @Tag("P0")
    @Tag(REQUIRES_READY_AGENT)
    @Story("BLD-03")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-03 Сборка с падающим шагом завершается с ошибкой")
    @ResourceLock("teamcity-agents")
    void shouldFinishBuildWithFailure() {
        // Шаг 1: Создание тестовой конфигурация сборки (проект + конф сборки + шаг)
        BuildScenarioSteps.BuildFixture fixture = buildScenarioSteps.createBuildWithFailingStep();
        RequestSpecification adminSpec = RequestSpecs.systemAdminSpec();
        new BuildTypeSteps(adminSpec).addAgentRequirementForAgentName(fixture.buildTypeId(), AgentSteps.BUILD_AGENT_NAME);

        //Шаг 2: подготовка запроса от имени системного администратора
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);

        // Шаг 3: Сборка отправляется в очередь
        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());

        if (queuedBuild.getId() == null) {
            throw new AssertionError("TeamCity did not return the queued build ID");
        }

        // Шаг 4: Ожидание состояния finished (GET-прооверка достигнутого состояния реализована внутри)
        BuildSteps buildSteps = new BuildSteps(adminSpec);
        BuildResponse finishedBuild = buildSteps.waitForFinishedState(queuedBuild.getId(), Duration.ofMinutes(2));

        BuildResponse expectedFinished = BuildResponse.builder()
                .state(BuildState.FINISHED.getValue())
                .status(BuildStatus.FAILURE.getValue())
                .build();
        new ModelAssertions(softly).assertThatModels("build.finished", expectedFinished, finishedBuild);
        softly.assertThat(finishedBuild.getStatusText()).as("причина ошибки сборки указана в ответе")
                .matches("(?is).*(exit|fail|error).*");
    }

    @Test
    @Tag("P1")
    @Story("BLD-04")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-04 Поставленную в очередь сборку можно получить по ID")
    void shouldGetQueuedBuildById() {
        // Шаг 1: Создание тестовой конфигурация сборки (проект + конф сборки + шаг)
        BuildScenarioSteps.BuildFixture fixture = buildScenarioSteps.createBuildWithSuccessfulStep();

        // Шаг 2: Добавить agentRequirement
        RequestSpecification adminSpec = RequestSpecs.systemAdminSpec();
        BuildTypeSteps buildTypeSteps = new BuildTypeSteps(adminSpec);
        buildTypeSteps.addAgentRequirementWithUnavailableName(fixture.buildTypeId());

        // Шаг 3: Сборка отправляется в очередь
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);
        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());

        if (queuedBuild.getId() == null) {
            throw new AssertionError("TeamCity did not return the queued build ID");
        }

        // Шаг 4: Получение билда из очереди
        BuildResponse responseFromBuild = buildQueueSteps.getQueuedBuild(queuedBuild.getId());

        // Шаг 5: ассерты
        BuildResponse expected = BuildResponse.builder()
                .id(queuedBuild.getId())
                .buildTypeId(fixture.buildTypeId())
                .state(BuildState.QUEUED.getValue())
                .build();
        new ModelAssertions(softly).assertThatModels("build.queueEntry", expected, responseFromBuild);
    }

    @Test
    @Tag("P1")
    @Story("BLD-05")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-05 Поставленную в очередь сборку можно отменить")
    void shouldCancelQueuedBuild() {
        // Шаг 1: Создание тестовой конфигурация сборки (проект + конф сборки + шаг)
        BuildScenarioSteps.BuildFixture fixture = buildScenarioSteps.createBuildWithSuccessfulStep();

        // Шаг 2: Добавить agentRequirement
        RequestSpecification adminSpec = RequestSpecs.systemAdminSpec();
        BuildTypeSteps buildTypeSteps = new BuildTypeSteps(adminSpec);
        buildTypeSteps.addAgentRequirementWithUnavailableName(fixture.buildTypeId());

        // Шаг 3: Сборка отправляется в очередь
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);
        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());
        if (queuedBuild.getId() == null) {
            throw new AssertionError("TeamCity did not return the queued build ID");
        }

        // Шаг 4: Отменить билд в очереди
        BuildCancelRequest cancelRequest = RandomModelGenerator.generate(BuildCancelRequest.class);
        BuildResponse cancellationResponse = buildQueueSteps.cancelQueuedBuild(queuedBuild.getId(), cancelRequest);

        // Шаг 5: ассерты
        ModelAssertions comparison = new ModelAssertions(softly);
        comparison.assertThatModels("build.identity", queuedBuild, cancellationResponse);

        // Шаг 6: GET-проверка сохранённого состояния и удаления из очереди
        BuildResponse canceledBuild = new BuildSteps(adminSpec).getBuildWithCancellationInfo(queuedBuild.getId());

        BuildResponse expectedCanceled = BuildResponse.builder()
                .state(BuildState.FINISHED.getValue())
                .status(BuildStatus.UNKNOWN.getValue())
                .build();
        comparison.assertThatModels("build.finished", expectedCanceled, canceledBuild);
        comparison.assertThatModels("build.cancelComment", cancelRequest, canceledBuild);

        BuildsResponse queuedBuilds = buildQueueSteps.getQueuedBuilds();
        List<BuildResponse> buildsInQueue = queuedBuilds.getBuild() == null ? List.of() : queuedBuilds.getBuild();
        softly.assertThat(buildsInQueue).as("отменённой сборки больше нет в очереди")
                .noneMatch(build -> queuedBuild.getId().equals(build.getId()));
    }

    @Test
    @Tag("P1")
    @Story("BLD-08")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-08 Нельзя поставить в очередь несуществующую конфигурацию")
    void shouldRejectQueueingBuildForMissingConfiguration() {
        // Шаг 1: Генерация несуществующей конфигурации
        String missingBuildTypeId = UUID.randomUUID().toString();
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(RequestSpecs.systemAdminSpec());

        // Шаг 2: Попытка поставить в очередь возвращает 404
        buildQueueSteps.queueBuildExpectingNotFound(missingBuildTypeId);

        // Шаг 3: Проверка через get
        BuildsResponse queuedBuilds = buildQueueSteps.getQueuedBuilds();
        List<BuildResponse> buildsInQueue = queuedBuilds.getBuild() == null ? List.of() : queuedBuilds.getBuild();

        softly.assertThat(buildsInQueue).as("несуществующая конфигурация не появилась в очереди")
                .noneMatch(build -> missingBuildTypeId.equals(build.getBuildTypeId()));
    }

}
