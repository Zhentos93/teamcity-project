package teamcity.ui.scenarios;

import common.assertions.JarAssertions;
import io.qameta.allure.Allure;
import io.restassured.specification.RequestSpecification;
import org.assertj.core.api.SoftAssertions;
import teamcity.api.models.*;
import teamcity.api.models.comparison.ModelAssertions;
import teamcity.api.models.comparison.ModelComparisonRule;
import teamcity.api.requests.steps.BuildSteps;
import teamcity.api.requests.steps.BuildTypeSteps;
import teamcity.api.requests.steps.ProjectSteps;
import teamcity.api.requests.steps.VcsRootSteps;
import teamcity.ui.pages.*;
import teamcity.ui.support.MavenBuildPreparation;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static teamcity.ui.support.UiTimeouts.PAGE_READY;

/**
 * Объединяет UI-действия и независимые API-проверки создания проекта.
 * Каждый экземпляр хранит данные только одного запуска теста.
 */
public final class ProjectCreationScenario {
    private static final String CREATED_PROJECT_ID_LABEL = "ID созданного проекта";

    private static final String BUILD_ID_LABEL = "ID запущенной сборки";
    private static final String BUILD_TYPE_ID_LABEL = "ID конфигурации запущенной сборки";
    private static final String BUILD_STATE_LABEL = "Состояние сборки";
    private static final String BUILD_STATUS_LABEL = "Результат сборки";

    private static final String CONFIGURATION_PROJECT_ID_LABEL = "ID проекта конфигурации";
    private static final String VCS_ATTACHMENT_LABEL = "VCS-привязка импортированной конфигурации";

    private static final String ATTACHED_VCS_ROOT_ID_LABEL = "ID привязанного VCS Root";
    private static final String VCS_ROOT_PROJECT_LABEL = "Проект VCS Root %s";
    private static final String VCS_ROOT_PROPERTIES_LABEL = "Свойства VCS Root %s";
    private static final String IMPORTED_CONFIGURATION_ID_LABEL = "ID импортированной конфигурации";
    private static final String RETURNED_VCS_ROOT_ID_LABEL = "ID полученного VCS Root";
    private static final String VCS_ROOT_PROJECT_ID_LABEL = "ID проекта VCS Root";
    private static final String VCS_ROOT_URL_AND_BRANCH_LABEL = "URL и ветка VCS Root %s";

    private final RequestSpecification userSpecification;
    private final SoftAssertions softly;

    private CreateProjectRequest projectRequest;
    private CreateBuildTypeRequest buildTypeRequest;
    private ClassicProjectCreationPage manualForm;
    private ProjectSettingsPage projectSettings;
    private BuildResultsPage buildResult;
    private String projectId;
    private String buildTypeId;
    private int buildId;
    private String repositoryUrl;
    private String branch;

    public ProjectCreationScenario(RequestSpecification userSpecification, SoftAssertions softly) {
        this.userSpecification = userSpecification;
        this.softly = softly;
    }

    public ProjectCreationScenario enterManualProjectName(CreateProjectRequest request) {
        Allure.step(
                "Открыть ручное создание проекта и ввести имя",
                () -> {
                    projectRequest = request;
                    // Формат имени из UiProjectDataGenerator даёт такой же автоматически сформированный ID.
                    projectId = request.getName();
                    manualForm = openClassicWizard().chooseManually().enterName(request.getName());
                }
        );
        return this;
    }

    public ProjectCreationScenario checkGeneratedProjectId() {
        Allure.step(
                "Проверить автоматически сформированный ID проекта",
                () -> manualForm.checkGeneratedId(projectId)
        );
        return this;
    }

    public ProjectCreationScenario createProject() {
        Allure.step("Создать проект через UI", () -> {
            projectSettings = manualForm.create();
        });
        return this;
    }

    public ProjectCreationScenario checkProjectBreadcrumb() {
        Allure.step(
                "Проверить проект в хлебных крошках",
                () -> projectSettings.checkProjectBreadcrumb(projectId, projectRequest.getName())
        );
        return this;
    }

    public ProjectCreationScenario checkSavedProjectViaApi() {
        Allure.step(
                "Проверить сохранённые ID, имя и родителя проекта через GET",
                () -> {
                    ProjectResponse saved = new ProjectSteps(userSpecification).getById(projectId);
                    softly.assertThat(saved.getId()).as(CREATED_PROJECT_ID_LABEL).isEqualTo(projectId);
                    checkProject(saved, new ModelAssertions(softly));
                }
        );
        return this;
    }

    public ProjectCreationScenario importProjectFromGit(
            CreateProjectRequest request, CreateBuildTypeRequest buildType, String gitRepositoryUrl, String gitBranch) {
        Allure.step(
                "Импортировать проект из Git и выбрать обнаруженный Maven-шаг",
                () -> {
                    projectRequest = request;
                    buildTypeRequest = buildType;
                    repositoryUrl = gitRepositoryUrl;
                    branch = gitBranch;
                    buildTypeId = openClassicWizard()
                            .chooseFromRepositoryUrl()
                            .connectRepository(repositoryUrl)
                            .confirmNamesAndBranch(request.getName(), buildType.getName(), branch)
                            .proceed()
                            .useDiscoveredMavenStep()
                            .getPage(BuildConfigurationSettingsPage.class)
                            .checkName(buildType.getName())
                            .getBuildTypeId();
                }
        );
        return this;
    }

    public ProjectCreationScenario prepareMavenBuild(String agentName, String artifactRules) {
        Allure.step(
                "Подготовить Maven-сборку и зарегистрировать очистку до Run",
                () -> new MavenBuildPreparation(userSpecification)
                        .prepareMavenArtifactBuild(buildTypeId, agentName, artifactRules)
        );
        return this;
    }

    public ProjectCreationScenario runFirstBuild() {
        Allure.step(
                "Запустить первую сборку через UI и открыть её результат",
                () -> {
                    buildResult = new BuildConfigurationPage()
                            .open(buildTypeId)
                            .checkItIsCorrectPage()
                            .checkBuildTypeNameIs(buildTypeRequest.getName())
                            .runFirstBuildAndOpenResult(buildTypeId);
                    buildId = buildResult.getBuildId();
                }
        );
        return this;
    }

    public ProjectCreationScenario checkFinishedBuildViaApi(Duration timeout) {
        Allure.step(
                "Дождаться конкретной сборки и проверить FINISHED/SUCCESS через GET",
                () -> {
                    BuildResponse completed = new BuildSteps(userSpecification).waitForFinishedState(buildId, timeout);
                    softly.assertThat(completed.getId()).as(BUILD_ID_LABEL).isEqualTo(buildId);
                    softly.assertThat(completed.getBuildTypeId()).as(BUILD_TYPE_ID_LABEL).isEqualTo(buildTypeId);
                    softly.assertThat(completed.getState())
                            .as(BUILD_STATE_LABEL)
                            .isEqualTo(BuildState.FINISHED.getValue());
                    softly.assertThat(completed.getStatus())
                            .as(BUILD_STATUS_LABEL)
                            .isEqualTo(BuildStatus.SUCCESS.getValue());
                }
        );
        return this;
    }

    public ProjectCreationScenario checkSuccessfulBuildInUi() {
        Allure.step("Проверить успешный статус сборки через UI", () -> buildResult.checkSuccessfulStatus());
        return this;
    }

    public ProjectCreationScenario checkBuildLogContains(String expectedOutput) {
        Allure.step(
                "Проверить результат Maven в логе сборки",
                () -> buildResult.openBuildLog()
                        .getPage(BuildLogPage.class)
                        .expandAllMessages()
                        .scrollToEnd()
                        .awaitOutputContaining(expectedOutput, PAGE_READY)
        );
        return this;
    }

    public ProjectCreationScenario checkPassedTests(String suite, List<String> methods) {
        Allure.step(
                "Проверить успешные JUnit-тесты через UI",
                () -> buildResult.openTests().checkPassedTests(suite, methods)
        );
        return this;
    }

    public ProjectCreationScenario downloadAndCheckArtifact(
            String artifactName, String entryName, String expectedContent, Path downloads) throws IOException {
        Allure.step(
                "Скачать артефакт из UI и проверить содержимое JAR",
                () -> {
                    Path artifact = buildResult.openArtifacts().downloadArtifact(artifactName, downloads);
                    JarAssertions.assertContainsTextEntry(artifact, entryName, expectedContent);
                });
        return this;
    }

    public ProjectCreationScenario checkImportedProjectViaApi() {
        Allure.step(
                "Проверить импортированные проект, конфигурацию и VCS-привязку через GET",
                () -> {
                    BuildTypeResponse configuration = new BuildTypeSteps(userSpecification)
                            .getBuildConfigurationByBuildTypeId(buildTypeId);
                    assertThat(configuration.getProjectId()).as(CONFIGURATION_PROJECT_ID_LABEL).isNotBlank();
                    ProjectResponse saved = new ProjectSteps(userSpecification).getById(configuration.getProjectId());

                    VcsRootSteps vcsRoots = new VcsRootSteps(userSpecification);
                    List<VcsRootEntry> entries = vcsRoots.getBuildTypeVcsRoots(buildTypeId).getEntries();
                    assertThat(entries).as(VCS_ATTACHMENT_LABEL).hasSize(1);
                    String rootId = entries.getFirst().vcsRootId();
                    assertThat(rootId).as(ATTACHED_VCS_ROOT_ID_LABEL).isNotBlank();
                    VcsRootResponse root = vcsRoots.getById(rootId);
                    assertThat(root.getProject()).as(VCS_ROOT_PROJECT_LABEL, rootId).isNotNull();
                    assertThat(root.getProperties()).as(VCS_ROOT_PROPERTIES_LABEL, rootId).isNotNull();

                    SoftAssertions.assertSoftly(checks -> {
                        ModelAssertions comparison = new ModelAssertions(checks);
                        checks.assertThat(configuration.getId())
                                .as(IMPORTED_CONFIGURATION_ID_LABEL)
                                .isEqualTo(buildTypeId);
                        comparison.assertThatModels(
                                ModelComparisonRule.BUILD_TYPE_CREATED,
                                buildTypeRequest,
                                configuration);
                        checkProject(saved, comparison);
                        comparison.assertThatModels(ModelComparisonRule.BUILD_TYPE_PROJECT, saved, configuration);

                        checks.assertThat(root.getId()).as(RETURNED_VCS_ROOT_ID_LABEL).isEqualTo(rootId);
                        checks.assertThat(root.getProject().getId())
                                .as(VCS_ROOT_PROJECT_ID_LABEL)
                                .isEqualTo(saved.getId());
                        checks.assertThat(root.getProperties().getProperty())
                                .as(VCS_ROOT_URL_AND_BRANCH_LABEL, rootId)
                                .contains(
                                        new Property(GitVcsPropertyName.URL.getValue(), repositoryUrl),
                                        new Property(GitVcsPropertyName.BRANCH.getValue(), branch)
                                );
                    });
                }
        );
        return this;
    }

    private ClassicProjectCreationPage openClassicWizard() {
        return new ProjectsPage().open()
                .checkItIsCorrectPage()
                .header()
                .openAdministration()
                .openProjects()
                .createProject()
                .openClassicWizard();
    }

    private void checkProject(ProjectResponse saved, ModelAssertions comparison) {
        comparison.assertThatModels(ModelComparisonRule.PROJECT_CREATED, projectRequest, saved);
        comparison.assertThatModels(
                ModelComparisonRule.PROJECT_PARENT,
                new ProjectRef(ProjectIds.ROOT_PROJECT_ID),
                saved
        );
    }
}
