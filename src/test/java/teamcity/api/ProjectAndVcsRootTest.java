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

        softly.assertThat(createdProject.getId()).as("Generated TeamCity project id").isNotBlank();
        softly.assertThat(createdProject.getName()).isEqualTo(request.getName());
        softly.assertThat(parentIdOf(createdProject)).isEqualTo("_Root");
    }

    @Test
    @Story("PRJ-02")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PRJ-02 Получение проекта по id")
    void projectAdminShouldGetProjectById() {
        CreateProjectRequest request = RandomModelGenerator.generate(CreateProjectRequest.class);
        ProjectResponse createdProject = projectSteps.create(request);

        ProjectResponse foundProject = projectSteps.getById(createdProject.getId());

        softly.assertThat(foundProject.getId()).as("id").isEqualTo(createdProject.getId());
        softly.assertThat(foundProject.getName()).as("name").isEqualTo(createdProject.getName());
        softly.assertThat(foundProject.getHref()).as("href").isNotBlank().isEqualTo(createdProject.getHref());
        softly.assertThat(parentIdOf(foundProject)).as("parentProject.id").isNotBlank()
                .isEqualTo(parentIdOf(createdProject));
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
        softly.assertThat(created.getName()).as("имя VCS root").isEqualTo(ROOT_NAME);
        softly.assertThat(created.getVcsName()).as("тип VCS").isEqualTo("jetbrains.git");
        softly.assertThat(created.getHref()).as("ссылка на VCS root").isNotBlank();

        VcsRootResponse saved = vcsRootSteps.getById(created.getId());
        String savedProjectId = Optional.ofNullable(saved.getProject()).map(ProjectRef::getId).orElse(null);
        List<Property> savedProperties = Optional.ofNullable(saved.getProperties())
                .map(PropertiesDto::getProperty)
                .orElseGet(List::of);

        softly.assertThat(saved.getId()).as("ID VCS root из GET").isEqualTo(created.getId());
        softly.assertThat(savedProjectId).as("ID проекта-владельца").isEqualTo(project.getId());
        softly.assertThat(savedProperties).as("сохранённые настройки Git")
                .extracting(Property::getName, Property::getValue)
                .contains(tuple("url", repositoryUrl), tuple("branch", branch));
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
        softly.assertThat(attached.vcsRootId()).as("ID VCS root из POST").isEqualTo(root.getId());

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
