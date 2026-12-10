package teamcity.ui;

import common.annotations.AdminSession;
import io.qameta.allure.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import teamcity.api.models.BuildResponse;
import teamcity.api.models.BuildState;
import teamcity.api.requests.steps.BuildScenarioSteps;
import teamcity.api.requests.steps.BuildSteps;
import teamcity.api.specs.RequestSpecs;
import teamcity.ui.pages.BuildConfigurationPage;
import teamcity.ui.pages.BuildLogPage;
import teamcity.ui.pages.BuildResultsPage;
import teamcity.ui.support.BuildFixtureFactory;
import teamcity.ui.support.BuildStatus;
import teamcity.ui.support.CompletedBuildFixture;

@Epic("TeamCity On-Premises")
@Feature("Builds and queue UI")
@Owner("Мария")
@ResourceLock("teamcity-agents")
public class BuildsAndQueueUiTest extends BaseUITest {
    private static final String EXPECTED_BUILD_LOG_OUTPUT = "hello";

    @Test
    @AdminSession
    @Tag("P0")
    @Story("UI-BLD-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("UI-BLD-01 Пользователь запускает сборку и видит статус Success")
    void userCanRunBuildAndSeeSuccessStatus() {
        BuildScenarioSteps.BuildFixture fixture = new BuildFixtureFactory()
                .create(BuildFixtureFactory.StepOutcome.PASSING);

        new BuildConfigurationPage()
                .open(fixture.buildTypeId())
                .runBuild()
                .awaitStatus(BuildStatus.SUCCESS, BuildFixtureFactory.BUILD_FINISH_TIMEOUT);

        assertLatestBuildState(fixture.buildTypeId(), teamcity.api.models.BuildStatus.SUCCESS);
    }

    @Test
    @AdminSession
    @Tag("P1")
    @Story("UI-BLD-02")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("UI-BLD-02 Падающая сборка отображается со статусом Failure и причиной")
    void failingBuildShowsFailureStatusAndReason() {
        BuildScenarioSteps.BuildFixture fixture = new BuildFixtureFactory()
                .create(BuildFixtureFactory.StepOutcome.FAILING);

        new BuildConfigurationPage()
                .open(fixture.buildTypeId())
                .runBuild()
                .awaitFailureReason(BuildFixtureFactory.BUILD_FINISH_TIMEOUT)
                .openBuild()
                .awaitStatusBadge(BuildStatus.FAILURE, BuildFixtureFactory.BUILD_FINISH_TIMEOUT);

        assertLatestBuildState(fixture.buildTypeId(), teamcity.api.models.BuildStatus.FAILURE);
    }

    @Test
    @AdminSession
    @Tag("P1")
    @Story("UI-BLD-03")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("UI-BLD-03 Build Log показывает вывод шага")
    void completedBuildLogShowsStepOutput() {
        CompletedBuildFixture fixture = new BuildFixtureFactory()
                .createCompletedBuild(BuildFixtureFactory.StepOutcome.PASSING);

        new BuildResultsPage()
                .open(fixture.buildTypeId(), fixture.buildId())
                .openBuildLog()
                .getPage(BuildLogPage.class)
                .expandAllMessages()
                .awaitOutput(EXPECTED_BUILD_LOG_OUTPUT, BuildFixtureFactory.BUILD_FINISH_TIMEOUT);

        Allure.step("GET: проверка завершённой сборки", () -> {
            BuildResponse build = new BuildSteps(RequestSpecs.systemAdminSpec()).getBuild(fixture.buildId());

            softly.assertThat(build.getBuildTypeId()).isEqualTo(fixture.buildTypeId());
            softly.assertThat(build.getState()).isEqualTo(BuildState.FINISHED.getValue());
            softly.assertThat(build.getStatus()).isEqualTo(teamcity.api.models.BuildStatus.SUCCESS.getValue());
        });
    }

    private void assertLatestBuildState(String buildTypeId, teamcity.api.models.BuildStatus expectedStatus) {
        Allure.step("GET: проверка состояния последней сборки", () -> {
            BuildResponse build = new BuildSteps(RequestSpecs.systemAdminSpec())
                    .waitForLatestBuildToFinish(buildTypeId, BuildFixtureFactory.BUILD_FINISH_TIMEOUT);

            softly.assertThat(build.getBuildTypeId()).isEqualTo(buildTypeId);
            softly.assertThat(build.getState()).isEqualTo(BuildState.FINISHED.getValue());
            softly.assertThat(build.getStatus()).isEqualTo(expectedStatus.getValue());
        });
    }
}
