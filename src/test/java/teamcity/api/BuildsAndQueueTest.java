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
import teamcity.api.models.BuildResponse;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.steps.AgentSteps;
import teamcity.api.steps.BuildQueueSteps;
import teamcity.api.steps.BuildScenarioSteps;
import teamcity.api.steps.BuildSteps;

import java.time.Duration;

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
        BuildScenarioSteps.BuildFixture fixture = buildScenarioSteps.createBuildWithSuccessfulStep();
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(RequestSpecs.systemAdminSpec());

        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());

        softly.assertThat(queuedBuild.getId())
                .as("TeamCity вернул ID поставленной в очередь сборки")
                .isNotNull();
        softly.assertThat(queuedBuild.getBuildTypeId())
                .as("сборка создана для нужной конфигурации")
                .isEqualTo(fixture.buildTypeId());
        softly.assertThat(queuedBuild.getState())
                .as("состояние сборки сразу после постановки в очередь")
                .isEqualTo("queued");
    }

    @Test
    @Tag("P0")
    @Tag(REQUIRES_READY_AGENT)
    @Story("BLD-02")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-02 Сборка успешно завершается")
    @ResourceLock("teamcity-agents")
    void shouldFinishBuildSuccessfully() {
        RequestSpecification adminSpec = RequestSpecs.systemAdminSpec();
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);
        BuildSteps buildSteps = new BuildSteps(adminSpec);

        BuildScenarioSteps.BuildFixture fixture = buildScenarioSteps.createBuildWithSuccessfulStep();
        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());
        if (queuedBuild.getId() == null) {
            throw new AssertionError("TeamCity did not return the queued build ID");
        }
        BuildResponse finishedBuild = buildSteps.waitForFinish(
                queuedBuild.getId(), Duration.ofMinutes(2));

        softly.assertThat(finishedBuild.getState())
                .as("сборка завершилась")
                .isEqualTo("finished");
        softly.assertThat(finishedBuild.getStatus())
                .as("статус завершившейся сборки")
                .isEqualTo("SUCCESS");
    }

    @Test
    @Tag("P0")
    @Tag(REQUIRES_READY_AGENT)
    @Story("BLD-03")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BLD-03 Сборка с падающим шагом завершается с ошибкой")
    @ResourceLock("teamcity-agents")
    void shouldFinishBuildWithFailure() {
        RequestSpecification adminSpec = RequestSpecs.systemAdminSpec();
        BuildQueueSteps buildQueueSteps = new BuildQueueSteps(adminSpec);
        BuildSteps buildSteps = new BuildSteps(adminSpec);

        BuildScenarioSteps.BuildFixture fixture = buildScenarioSteps.createBuildWithFailingStep();
        BuildResponse queuedBuild = buildQueueSteps.queueBuild(fixture.buildTypeId());
        if (queuedBuild.getId() == null) {
            throw new AssertionError("TeamCity did not return the queued build ID");
        }
        BuildResponse finishedBuild = buildSteps.waitForFinish(
                queuedBuild.getId(), Duration.ofMinutes(2));

        softly.assertThat(finishedBuild.getState())
                .as("сборка завершилась")
                .isEqualTo("finished");
        softly.assertThat(finishedBuild.getStatus())
                .as("статус завершившейся сборки")
                .isEqualTo("FAILURE");
        softly.assertThat(finishedBuild.getStatusText())
                .as("причина ошибки сборки указана в ответе")
                .matches("(?is).*(exit|fail|error).*");
    }
}
