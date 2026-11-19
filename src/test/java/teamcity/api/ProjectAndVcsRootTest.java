package teamcity.api;

import io.qameta.allure.*;
import org.junit.jupiter.api.*;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.CreateProjectRequest;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.models.ProjectResponse;
import teamcity.api.steps.ProjectSteps;
import teamcity.api.steps.UserSteps;

@Epic("TeamCity On-Premises")
@Feature("Projects")
@Owner("Евгений")
@Tag("P0")
public class ProjectAndVcsRootTest extends BaseApiTest {

    private ProjectSteps projectSteps;

    @BeforeEach
    void prepareProjectAdministrator() {
        CreateUserRequest projectAdmin = adminSteps.createProjectAdministrator();
        projectSteps = new ProjectSteps(new UserSteps().authenticatedSpec(projectAdmin));
    }

    @AfterEach
    void deleteTestProjects() {
        if (projectSteps != null) {
            projectSteps.deleteCreatedProjects();
        }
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

    private static String parentIdOf(ProjectResponse project) {
        ProjectResponse.ParentProject parent = project.getParentProject();
        return parent == null ? null : parent.getId();
    }
}
