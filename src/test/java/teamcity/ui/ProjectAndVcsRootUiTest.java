package teamcity.ui;

import common.annotations.WithUser;
import common.assertions.JarAssertions;
import io.qameta.allure.*;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import teamcity.api.configs.Config;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.models.comparison.ModelAssertions;
import teamcity.api.models.comparison.ModelComparisonRule;
import teamcity.api.requests.steps.*;
import teamcity.ui.annotations.WithReadyBuildAgent;
import teamcity.ui.annotations.WithUiProjectData;
import teamcity.ui.pages.*;
import teamcity.ui.support.MavenBuildPreparation;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static teamcity.ui.support.UiTimeouts.PAGE_READY;

@Epic("TeamCity On-Premises")
@Feature("Projects and VCS roots UI")
@Owner("Евгений")
public class ProjectAndVcsRootUiTest extends BaseUITest {
    private static final Duration BUILD_FINISH_TIMEOUT = Duration.ofMinutes(5);
    private static final List<String> EXPECTED_TEST_METHODS = List.of("addsPositiveNumbers", "addsNegativeNumbers");
    private static final String ARTIFACT_NAME = "fixture.jar";
    private static final String ARTIFACT_CONTENT = "fixture=teamcity-ui-prj-02\nversion=1\n";

    @Test
    @WithUser(role = Role.PROJECT_ADMIN, projectId = ProjectIds.ROOT_PROJECT_ID, login = true)
    @WithUiProjectData
    @Tag("P0")
    @Story("UI-PRJ-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("UI-PRJ-01 Проектный администратор создаёт проект вручную с автоматически сгенерированным ID")
    void adminCanCreateProjectManually(CreateUserRequest user, CreateProjectRequest projectRequest) {
        String projectName = projectRequest.getName();
        String expectedProjectId = projectName;

        new ProjectsPage().open()
                .checkItIsCorrectPage()
                .header()
                .openAdministration()
                .openProjects()
                .createProject()
                .openClassicWizard()
                .chooseManually()
                .enterName(projectName)
                .checkGeneratedId(expectedProjectId)
                .create()
                .checkProjectBreadcrumb(expectedProjectId, projectName);

        ProjectResponse saved = new ProjectSteps(new UserSteps().authenticatedSpec(user)).getById(expectedProjectId);
        softly.assertThat(saved.getId()).isEqualTo(expectedProjectId);
        new ModelAssertions(softly).assertThatModels(ModelComparisonRule.PROJECT_CREATED, projectRequest, saved);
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
    void adminCanBuildProjectFromGitAndInspectResults(CreateUserRequest user, CreateProjectRequest projectRequest,
                                                     AgentResponse agent, @TempDir Path downloads) throws IOException {
        RequestSpecification userSpecification = new UserSteps().authenticatedSpec(user);
        String projectName = projectRequest.getName();
        String buildTypeName = RandomModelGenerator.generate(CreateBuildTypeRequest.class).getName();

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

        new MavenBuildPreparation(userSpecification)
                .prepareMavenArtifactBuild(buildTypeId, agent.getName(), "target/" + ARTIFACT_NAME);

        BuildResultsPage result = new BuildConfigurationPage()
                .open(buildTypeId)
                .checkItIsCorrectPage()
                .checkBuildTypeNameIs(buildTypeName)
                .runFirstBuildAndOpenResult(buildTypeId);

        int buildId = result.getBuildId();
        BuildResponse completed = new BuildSteps(userSpecification).waitForFinishedState(buildId, BUILD_FINISH_TIMEOUT);
        softly.assertThat(completed.getId()).isEqualTo(buildId);
        softly.assertThat(completed.getBuildTypeId()).isEqualTo(buildTypeId);
        softly.assertThat(completed.getState()).isEqualTo(BuildState.FINISHED.getValue());
        softly.assertThat(completed.getStatus()).isEqualTo(BuildStatus.SUCCESS.getValue());

        result.checkSuccessfulStatus()
                .openBuildLog()
                .getPage(BuildLogPage.class)
                .expandAllMessages()
                .scrollToEnd()
                .awaitOutputContaining("BUILD SUCCESS", PAGE_READY);

        result.openTests().checkPassedTests("demo.CalculatorTest", EXPECTED_TEST_METHODS);

        Path artifact = result.openArtifacts().downloadArtifact(ARTIFACT_NAME, downloads);
        JarAssertions.assertContainsTextEntry(artifact, "fixture-info.txt", ARTIFACT_CONTENT);

        BuildTypeResponse configuration = new BuildTypeSteps(userSpecification)
                .getBuildConfigurationByBuildTypeId(buildTypeId);
        ProjectResponse saved = new ProjectSteps(userSpecification).getById(configuration.getProjectId());
        ModelAssertions comparison = new ModelAssertions(softly);
        comparison.assertThatModels(ModelComparisonRule.PROJECT_CREATED, projectRequest, saved);
        comparison.assertThatModels(ModelComparisonRule.BUILD_TYPE_PROJECT, saved, configuration);

        VcsRootSteps vcsRoots = new VcsRootSteps(userSpecification);
        List<VcsRootEntry> entries = vcsRoots.getBuildTypeVcsRoots(buildTypeId).getEntries();
        assertThat(entries).as("VCS-привязка импортированной конфигурации").hasSize(1);
        VcsRootResponse root = vcsRoots.getById(entries.getFirst().vcsRootId());
        softly.assertThat(root.getProject().getId()).isEqualTo(saved.getId());
        softly.assertThat(root.getProperties().getProperty()).contains(
                new Property(GitVcsPropertyName.URL.getValue(), Config.testGitRepositoryUrl()),
                new Property(GitVcsPropertyName.BRANCH.getValue(), Config.testGitBranch()));
    }
}
