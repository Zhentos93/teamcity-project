package teamcity.ui;

import common.annotations.WithUser;
import io.qameta.allure.*;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import teamcity.api.configs.Config;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.models.comparison.JarAssertions;
import teamcity.api.requests.steps.BuildSteps;
import teamcity.api.requests.steps.ProjectSteps;
import teamcity.api.requests.steps.UserSteps;
import teamcity.ui.pages.*;
import teamcity.ui.support.BuildFixtureFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

@Epic("TeamCity On-Premises")
@Feature("Projects and VCS roots UI")
@Owner("Евгений")
public class ProjectAndVcsRootUiTest extends BaseUITest {
    private static final Duration BUILD_FINISH_TIMEOUT = Duration.ofMinutes(5);
    private static final List<String> EXPECTED_TEST_METHODS = List.of("addsPositiveNumbers", "addsNegativeNumbers");
    private static final String ARTIFACT_NAME = "fixture.jar";
    private static final String ARTIFACT_CONTENT = "fixture=teamcity-ui-prj-02\nversion=1\n";
    private BuildSteps buildSteps;
    private BuildFixtureFactory buildFixtureFactory;
    private CreateProjectRequest projectRequest;

    /**
     * Авторизует проектного администратора и готовит уникальные данные с очисткой после теста.
     */
    @BeforeEach
    void prepareProjectIdentity(CreateUserRequest projectAdmin) {
        RequestSpecification userSpecification = new UserSteps().authenticatedSpec(projectAdmin);
        buildSteps = new BuildSteps(userSpecification);
        buildFixtureFactory = new BuildFixtureFactory(userSpecification);
        new LoginPage().loginBySession(userSpecification);

        projectRequest = RandomModelGenerator.generate(CreateProjectRequest.class);
        projectRequest.setName("Uiprj" + projectRequest.getName().replace(" ", "").toLowerCase(Locale.ROOT));
        new ProjectSteps(userSpecification).registerUiCreationCleanup(projectRequest.getName());
    }

    @Test
    @WithUser(role = Role.PROJECT_ADMIN, projectId = ProjectIds.ROOT_PROJECT_ID)
    @Tag("P0")
    @Story("UI-PRJ-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("UI-PRJ-01 Проектный администратор создаёт проект вручную с автоматически сгенерированным ID")
    void adminCanCreateProjectManually() {
        String projectName = projectRequest.getName();

        new ProjectsPage().open()
                .checkItIsCorrectPage()
                .header()
                .openAdministration()
                .openProjects()
                .createProject()
                .openClassicWizard()
                .chooseManually()
                .enterName(projectName)
                .checkGeneratedId(projectName)
                .create()
                .checkProjectBreadcrumb(projectName, projectName);
    }

    @Test
    @WithUser(role = Role.PROJECT_ADMIN, projectId = ProjectIds.ROOT_PROJECT_ID)
    @Tag("P0")
    @ResourceLock("teamcity-agents")
    @Story("UI-PRJ-02")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("UI-PRJ-02 Проект из Git до успешной Maven-сборки, JUnit-результатов и скачивания артефакта")
    void adminCanBuildProjectFromGitAndInspectResults(@TempDir Path downloads) throws IOException {
        String projectName = projectRequest.getName();
        String buildTypeName = RandomModelGenerator.generate(CreateBuildTypeRequest.class).getName();
        String agentName = buildFixtureFactory.requireReadyBuildAgent();

        String buildTypeId = new ProjectsPage().open()
                .checkItIsCorrectPage()
                .header()
                .openAdministration()
                .openProjects()
                .createProject()
                .openClassicWizard()
                .chooseFromRepositoryUrl()
                .connectRepository(Config.testGitRepositoryUrl())
                .confirmNamesAndBranch(projectName, buildTypeName, Config.testGitBranch())
                .proceed()
                .useDiscoveredMavenStep()
                .getPage(BuildConfigurationSettingsPage.class)
                .checkName(buildTypeName)
                .getBuildTypeId();

        buildFixtureFactory.prepareMavenArtifactBuild(buildTypeId, agentName, "target/" + ARTIFACT_NAME);

        BuildResultsPage result = new BuildConfigurationPage()
                .open(buildTypeId)
                .checkItIsCorrectPage()
                .checkBuildTypeNameIs(buildTypeName)
                .runFirstBuildAndOpenResult(buildTypeId);

        buildSteps.waitForFinishedState(result.getBuildId(), BUILD_FINISH_TIMEOUT);

        result.checkSuccessfulStatus()
                .openBuildLog()
                .getPage(BuildLogPage.class)
                .expandAllMessages()
                .scrollToEnd()
                .awaitOutputContaining("BUILD SUCCESS", Duration.ofSeconds(30));

        result.openTests().checkPassedTests("demo.CalculatorTest", EXPECTED_TEST_METHODS);

        Path artifact = result.openArtifacts().downloadArtifact(ARTIFACT_NAME, downloads);
        JarAssertions.assertContainsTextEntry(artifact, "fixture-info.txt", ARTIFACT_CONTENT);
    }
}
