package teamcity.api;

import io.qameta.allure.*;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import teamcity.api.configs.Config;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.models.comparison.ModelAssertions;
import teamcity.api.steps.BuildTypeSteps;
import teamcity.api.steps.ProjectSteps;
import teamcity.api.steps.UserSteps;
import teamcity.api.steps.VcsRootSteps;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@Epic("TeamCity On-Premises")
@Feature("Projects")
@Owner("Евгений")
@Tag("P0")
public class ProjectAndVcsRootTest extends BaseApiTest {
    private static final String ROOT_PROJECT_ID = "_Root";
    private static final String ROOT_NAME = "QA1 Git root";

    private ProjectSteps projectSteps;
    private BuildTypeSteps buildTypeSteps;
    private VcsRootSteps vcsRootSteps;

    @BeforeEach
    void prepareProjectAdministrator() {
        CreateUserRequest projectAdmin = adminSteps.createProjectAdministrator();
        RequestSpecification projectAdminSpec = new UserSteps().authenticatedSpec(projectAdmin);

        projectSteps = new ProjectSteps(projectAdminSpec);
        buildTypeSteps = new BuildTypeSteps(projectAdminSpec);
        vcsRootSteps = new VcsRootSteps(projectAdminSpec);
    }

    @Test
    @Story("PRJ-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PRJ-01 Создание проекта с корректным именем проектным администратором")
    void projectAdminShouldCreateProjectInRootProject() {
        CreateProjectRequest request = RandomModelGenerator.generate(CreateProjectRequest.class);
        ProjectResponse createdProject = projectSteps.create(request);

        String projectId = createdProject.getId();
        assertThat(projectId).as("ID созданного проекта").isNotBlank();

        ModelAssertions comparison = new ModelAssertions(softly);
        comparison.assertThatModels("project.created", request, createdProject);
        comparison.assertThatModels("project.parent", new ProjectRef(ROOT_PROJECT_ID), createdProject);

        ProjectResponse savedProject = projectSteps.getById(projectId);
        comparison.assertThatModels("project.saved", createdProject, savedProject);
    }

    @Test
    @Story("PRJ-02")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PRJ-02 Получение проекта по id")
    void projectAdminShouldGetProjectById() {
        CreateProjectRequest request = RandomModelGenerator.generate(CreateProjectRequest.class);
        ProjectResponse createdProject = projectSteps.create(request);

        ProjectResponse foundProject = projectSteps.getById(createdProject.getId());

        new ModelAssertions(softly).assertThatModels("project.saved", createdProject, foundProject);
        softly.assertThat(foundProject.getHref()).as("href").isNotBlank();
        softly.assertThat(parentIdOf(foundProject)).as("parentProject.id").isNotBlank();
    }

    @Test
    @Story("PRJ-06")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PRJ-06 Удаление проекта по id")
    void projectAdminShouldDeleteProjectById() {
        CreateProjectRequest request = RandomModelGenerator.generate(CreateProjectRequest.class);
        ProjectResponse createdProject = projectSteps.create(request);

        projectSteps.delete(createdProject.getId());

        projectSteps.checkProjectNotFound(createdProject.getId());
    }

    @Test
    @Story("PRJ-19")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PRJ-19 Создание Git VCS root в проекте")
    void projectAdminShouldCreateGitVcsRoot() {
        String repositoryUrl = Config.testGitRepositoryUrl();
        String branch = Config.testGitBranch();
        ProjectResponse project = projectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));

        VcsRootResponse created = vcsRootSteps.createGitRoot(project.getId(), ROOT_NAME, repositoryUrl, branch);

        assertThat(created.getId()).as("ID созданного VCS root").isNotBlank();
        VcsRootResponse expectedCreated = new VcsRootResponse();
        expectedCreated.setName(ROOT_NAME);
        expectedCreated.setVcsName(VcsRootSteps.GIT_VCS_NAME);

        ModelAssertions comparison = new ModelAssertions(softly);
        comparison.assertThatModels("vcsRoot.created", expectedCreated, created);
        softly.assertThat(created.getHref()).as("ссылка на VCS root").isNotBlank();

        VcsRootResponse saved = vcsRootSteps.getById(created.getId());
        VcsRootResponse expectedSaved = new VcsRootResponse();
        expectedSaved.setId(created.getId());
        expectedSaved.setProject(new ProjectRef(project.getId()));
        comparison.assertThatModels("vcsRoot.saved", expectedSaved, saved);

        List<Property> savedProperties = Optional.ofNullable(saved.getProperties())
                .map(PropertiesDto::getProperty)
                .orElseGet(List::of);

        softly.assertThat(savedProperties).as("сохранённые настройки Git")
                .extracting(Property::getName, Property::getValue)
                .contains(
                        tuple(GitVcsPropertyName.URL.getValue(), repositoryUrl),
                        tuple(GitVcsPropertyName.BRANCH.getValue(), branch)
                );
    }

    @Test
    @Story("PRJ-20")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PRJ-20 Подключение Git VCS root к build configuration")
    void projectAdminShouldAttachVcsRootToBuildConfiguration() {
        String repositoryUrl = Config.testGitRepositoryUrl();
        String branch = Config.testGitBranch();
        ProjectResponse project = projectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));
        VcsRootResponse root = vcsRootSteps.createGitRoot(project.getId(), ROOT_NAME, repositoryUrl, branch);
        assertThat(root.getId()).as("ID VCS root для подключения").isNotBlank();

        BuildTypeResponse buildType = buildTypeSteps.createBuildConfiguration(
                project.getId(), RandomModelGenerator.generate(CreateBuildTypeRequest.class));

        VcsRootEntry attached = vcsRootSteps.attachToBuildType(buildType.getId(), root.getId());

        softly.assertThat(attached.getId()).as("ID связи из POST").isNotBlank();
        new ModelAssertions(softly).assertThatModels("vcsRoot.attached", root, attached);

        List<VcsRootEntry> entries = Optional.ofNullable(
                vcsRootSteps.getBuildTypeVcsRoots(buildType.getId()).getEntries()).orElseGet(List::of);
        softly.assertThat(entries).as("VCS roots конфигурации из GET")
                .extracting(VcsRootEntry::vcsRootId)
                .contains(root.getId());
    }

    private static String parentIdOf(ProjectResponse project) {
        ProjectResponse.ParentProject parent = project.getParentProject();
        return parent == null ? null : parent.getId();
    }
}
