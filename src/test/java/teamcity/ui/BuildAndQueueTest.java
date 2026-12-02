package teamcity.ui;

import io.qameta.allure.Epic;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import teamcity.api.configs.Config;
import teamcity.api.steps.BuildScenarioSteps;
import teamcity.ui.pages.*;
import teamcity.ui.support.BuildFixtureFactory;
import teamcity.ui.support.CompletedBuildFixture;

import java.time.Duration;

@Epic("TeamCity On-Premises")
@Tag("P0")
@ResourceLock("teamcity-agents")
public class BuildAndQueueTest extends BaseUITest {
    private static final String EXPECTED_BUILD_LOG_OUTPUT = "hello";
    private static final Duration BUILD_FINISH_TIMEOUT = Duration.ofMinutes(3);

    @Test
    @Story("UI-BLD-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("UI-BLD-01 Пользователь запускает сборку и видит статус Success")
    void userCanRunBuildAndSeeSuccessStatus() {
        //TODO: Вынести в аннотацию?
        BuildScenarioSteps.BuildFixture fixture = new BuildFixtureFactory()
                .create(BuildFixtureFactory.StepOutcome.PASSING);

        new LoginPage()
                .open()
                .login(Config.adminUsername(), Config.adminPassword())
                .getPage(BuildConfigurationPage.class)
                .open(fixture.buildTypeId())
                .runBuild()
                .awaitStatus(BuildStatus.SUCCESS, BUILD_FINISH_TIMEOUT);

        //TODO: добавить везде гет проверки
    }

    @Test
    @Story("UI-BLD-02")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("UI-BLD-02 Падающая сборка отображается со статусом Failure и причиной")
    void failingBuildShowsFailureStatusAndReason() {
        BuildScenarioSteps.BuildFixture fixture = new BuildFixtureFactory()
                .create(BuildFixtureFactory.StepOutcome.FAILING);

        new LoginPage()
                .open()
                .login(Config.adminUsername(), Config.adminPassword())
                .getPage(BuildConfigurationPage.class)
                .open(fixture.buildTypeId())
                .runBuild()
                .awaitStatus(BuildStatus.FAILURE, BUILD_FINISH_TIMEOUT)
                .awaitFailureReason(BUILD_FINISH_TIMEOUT); //добавить проверку через last finished build ? или просто через гет
    }

    @Test
    @Story("UI-BLD-03")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("UI-BLD-03 Build Log показывает вывод шага")
    void completedBuildLogShowsStepOutput() {
        CompletedBuildFixture fixture = new BuildFixtureFactory()
                .createCompletedBuild(BuildFixtureFactory.StepOutcome.PASSING);

        new LoginPage()
                .open()
                .login(Config.adminUsername(), Config.adminPassword())
                .getPage(BuildResultsPage.class)
                .open(fixture.buildTypeId(), fixture.buildId())
                .openBuildLog()
                .getPage(BuildLogPage.class)
                .expandAllMessages()
                .awaitOutput(EXPECTED_BUILD_LOG_OUTPUT, BUILD_FINISH_TIMEOUT);
    }
}
