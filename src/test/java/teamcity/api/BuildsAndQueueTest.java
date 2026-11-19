package teamcity.api;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Owner;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.parallel.ResourceLock;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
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
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);

        // Шаг 3: Сборка отправляется в очередь
        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());

        // Шаг 4: Проверяется ответ от TeamCity
        softly.assertThat(queuedBuild.getId()).as("TeamCity вернул ID поставленной в очередь сборки")
                .isNotNull();
        softly.assertThat(queuedBuild.getBuildTypeId()).as("сборка создана для нужной конфигурации")
                .isEqualTo(fixture.buildTypeId());
        softly.assertThat(queuedBuild.getState()).as("состояние сборки сразу после постановки в очередь")
                .isEqualTo(BuildState.QUEUED.getValue());

        if (queuedBuild.getId() == null) {
            throw new AssertionError("TeamCity did not return the queued build ID");
        }

        // Шаг 5: GET подтверждение, что сборка сохранена
        BuildResponse storedBuild = new BuildSteps(adminSpec).getBuild(queuedBuild.getId());

        softly.assertThat(storedBuild.getId()).as("GET вернул поставленную в очередь сборку")
                .isEqualTo(queuedBuild.getId());
        softly.assertThat(storedBuild.getBuildTypeId()).as("сохранённая сборка привязана к нужной конфигурации")
                .isEqualTo(fixture.buildTypeId());
    }

    @Test
    @Tag("P0")
    @Tag(REQUIRES_READY_AGENT)
    @Story("BLD-02")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-02 Сборка успешно завершается")
    @ResourceLock("teamcity-agents")
    void shouldFinishBuildSuccessfully() {
        // Шаг 1: Создание тестовой конфигурация сборки (проект + конф сборки + шаг)
        BuildScenarioSteps.BuildFixture fixture = buildScenarioSteps.createBuildWithSuccessfulStep();

        //Шаг 2: подготовка запроса от имени системного администратора
        RequestSpecification adminSpec = RequestSpecs.systemAdminSpec();
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);
        BuildSteps buildSteps = new BuildSteps(adminSpec);

        // Шаг 3: Сборка отправляется в очередь
        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());

        if (queuedBuild.getId() == null) {
            throw new AssertionError("TeamCity did not return the queued build ID");
        }

        // Шаг 4: Ожидание состояния finished (GET-прооверка достигнутого состояния реализована внутри)
        BuildResponse finishedBuild = buildSteps.waitForFinishedState(queuedBuild.getId(), Duration.ofMinutes(2));

        softly.assertThat(finishedBuild.getState()).as("сборка завершилась")
                .isEqualTo(BuildState.FINISHED.getValue());
        softly.assertThat(finishedBuild.getStatus()).as("статус завершившейся сборки")
                .isEqualTo(BuildStatus.SUCCESS.getValue());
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

        //Шаг 2: подготовка запроса от имени системного администратора
        RequestSpecification adminSpec = RequestSpecs.systemAdminSpec();
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);
        BuildSteps buildSteps = new BuildSteps(adminSpec);

        // Шаг 3: Сборка отправляется в очередь
        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());

        if (queuedBuild.getId() == null) {
            throw new AssertionError("TeamCity did not return the queued build ID");
        }

        // Шаг 4: Ожидание состояния finished (GET-прооверка достигнутого состояния реализована внутри)
        BuildResponse finishedBuild = buildSteps.waitForFinishedState(queuedBuild.getId(), Duration.ofMinutes(2));

        softly.assertThat(finishedBuild.getState()).as("сборка завершилась")
                .isEqualTo(BuildState.FINISHED.getValue());
        softly.assertThat(finishedBuild.getStatus()).as("статус завершившейся сборки")
                .isEqualTo(BuildStatus.FAILURE.getValue());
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
        String unavailableAgentName = UUID.randomUUID().toString();
        AgentRequirementRequest agentRequirement = AgentRequirementRequest.builder()
                .type("equals")
                .properties(PropertiesDto.builder()
                        .property(List.of(
                                new Property("property-name", "teamcity.agent.name"),
                                new Property("property-value", unavailableAgentName)))
                        .build())
                .build();
        new BuildTypeSteps(adminSpec).addAgentRequirement(fixture.buildTypeId(), agentRequirement);

        // Шаг 3: Сборка отправляется в очередь
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);
        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());
        if (queuedBuild.getId() == null) {
            throw new AssertionError("TeamCity did not return the queued build ID");
        }

        // Шаг 4: Получение билда из очереди
        BuildResponse responseFromBuild = buildQueueSteps.getQueuedBuild(queuedBuild.getId());

        // Шаг 5: ассерты
        softly.assertThat(responseFromBuild.getId()).as("GET вернул ту же сборку, которая была поставлена в очередь")
                .isEqualTo(queuedBuild.getId());
        softly.assertThat(responseFromBuild.getBuildTypeId()).as("сборка принадлежит нужной конфигурации")
                .isEqualTo(fixture.buildTypeId());
        softly.assertThat(responseFromBuild.getState()).as("сборка всё ещё находится в очереди")
                .isEqualTo(BuildState.QUEUED.getValue());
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
        String unavailableAgentName = UUID.randomUUID().toString();
        AgentRequirementRequest agentRequirement = AgentRequirementRequest.builder()
                .type("equals")
                .properties(PropertiesDto.builder()
                        .property(List.of(
                                new Property("property-name", "teamcity.agent.name"),
                                new Property("property-value", unavailableAgentName)))
                        .build())
                .build();
        new BuildTypeSteps(adminSpec).addAgentRequirement(fixture.buildTypeId(), agentRequirement);

        // Шаг 3: Сборка отправляется в очередь
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);
        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());
        if (queuedBuild.getId() == null) {
            throw new AssertionError("TeamCity did not return the queued build ID");
        }

        // Шаг 4: Отменить билд в очереди
        BuildCancelRequest cancelRequest = RandomModelGenerator.generate(BuildCancelRequest.class);
        BuildResponse cancellationResponse = buildQueueSteps.cancelQueuedBuild(
                queuedBuild.getId(), cancelRequest);

        // Шаг 5: Проверить ответ на отмену
        softly.assertThat(cancellationResponse.getId()).as("TeamCity вернул ту же сборку, которую отменили")
                .isEqualTo(queuedBuild.getId());

        // Шаг 6: GET-проверка сохранённого состояния и удаления из очереди
        BuildResponse canceledBuild = new BuildSteps(adminSpec).getBuildWithCancellationInfo(queuedBuild.getId());

        softly.assertThat(canceledBuild.getState()).as("отменённая сборка завершена")
                .isEqualTo(BuildState.FINISHED.getValue());
        softly.assertThat(canceledBuild.getStatus()).as("статус отменённой сборки")
                .isEqualTo(BuildStatus.UNKNOWN.getValue());
        softly.assertThat(canceledBuild.getCanceledInfo()).as("у отменённой сборки есть canceledInfo")
                .isNotNull();
        softly.assertThat(canceledBuild.getCanceledInfo().getText()).as("canceledInfo содержит переданный комментарий")
                .isEqualTo(cancelRequest.getComment());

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
