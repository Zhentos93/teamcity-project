package teamcity.ui;

import common.annotations.WithUser;
import io.qameta.allure.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import teamcity.api.configs.Config;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.requests.steps.UserSteps;
import teamcity.ui.annotations.WithReadyBuildAgent;
import teamcity.ui.annotations.WithUiProjectData;
import teamcity.ui.scenarios.ProjectCreationScenario;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

@Epic("TeamCity On-Premises")
@Feature("Projects and VCS roots UI")
@Owner("Евгений")
public class ProjectAndVcsRootUiTest extends BaseUITest {
    private static final Duration BUILD_FINISH_TIMEOUT = Duration.ofMinutes(5);
    private static final String BUILD_SUCCESS_MARKER = "BUILD SUCCESS";
    private static final String EXPECTED_TEST_CLASS = "demo.CalculatorTest";
    private static final List<String> EXPECTED_TEST_METHODS = List.of("addsPositiveNumbers", "addsNegativeNumbers");
    private static final String ARTIFACT_NAME = "fixture.jar";
    private static final String ARTIFACT_PATH = "target/" + ARTIFACT_NAME;
    private static final String ARTIFACT_ENTRY_NAME = "fixture-info.txt";
    private static final String ARTIFACT_CONTENT = "fixture=teamcity-ui-prj-02\nversion=1\n";

    @Test
    @WithUser(role = Role.PROJECT_ADMIN, projectId = ProjectIds.ROOT_PROJECT_ID, login = true)
    @WithUiProjectData
    @Tag("P0")
    @Story("UI-PRJ-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("UI-PRJ-01 Проектный администратор создаёт проект вручную с автоматически сгенерированным ID")
    void adminCanCreateProjectManually(CreateUserRequest user, CreateProjectRequest projectRequest) {
        new ProjectCreationScenario(new UserSteps().authenticatedSpec(user), softly)
                .enterManualProjectName(projectRequest)
                .checkGeneratedProjectId()
                .createProject()
                .checkProjectBreadcrumb()
                .checkSavedProjectViaApi();
    }

    @Test
    @WithUser(role = Role.PROJECT_ADMIN, projectId = ProjectIds.ROOT_PROJECT_ID, login = true)
    @WithUiProjectData
    @Tag("P0")
    @WithReadyBuildAgent
    @ResourceLock("teamcity-agents")
    @Story("UI-PRJ-02")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("UI-PRJ-02 Проект из Git до успешной Maven-сборки, JUnit-результатов и скачивания артефакта")
    void adminCanBuildProjectFromGitAndInspectResults(
            CreateUserRequest user, CreateProjectRequest projectRequest, AgentResponse agent, @TempDir Path downloads)
            throws IOException {
        CreateBuildTypeRequest buildTypeRequest = RandomModelGenerator.generate(CreateBuildTypeRequest.class);

        new ProjectCreationScenario(new UserSteps().authenticatedSpec(user), softly)
                .importProjectFromGit(
                        projectRequest,
                        buildTypeRequest,
                        Config.testGitRepositoryUrl(),
                        Config.testGitBranch()
                )
                .prepareMavenBuild(agent.getName(), ARTIFACT_PATH)
                .runFirstBuild()
                .checkFinishedBuildViaApi(BUILD_FINISH_TIMEOUT)
                .checkSuccessfulBuildInUi()
                .checkBuildLogContains(BUILD_SUCCESS_MARKER)
                .checkPassedTests(EXPECTED_TEST_CLASS, EXPECTED_TEST_METHODS)
                .downloadAndCheckArtifact(ARTIFACT_NAME, ARTIFACT_ENTRY_NAME, ARTIFACT_CONTENT, downloads)
                .checkImportedProjectViaApi();
    }
}
