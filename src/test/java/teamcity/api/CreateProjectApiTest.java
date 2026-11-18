package teamcity.api;

import io.qameta.allure.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.CreateProjectRequest;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.models.ProjectResponse;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.steps.ProjectSteps;

@Epic("TeamCity On-Premises")
@Feature("Projects")
@Owner("Женя")
@Tag("P0")
public class CreateProjectApiTest extends BaseApiTest {

    @Test
    @Story("PRJ-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PRJ-01 Создание проекта с корректным именем проектным администратором")
    void projectAdminShouldCreateProjectInRootProject() {
        // Для Жени: добавила тут создание юзера с нужной ролью для теста
        CreateUserRequest projectAdmin = adminSteps.createProjectAdministrator();
        registerUserForCleanup(projectAdmin);

        ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.basicAuth(projectAdmin.getUsername(), projectAdmin.getPassword()));

        CreateProjectRequest request = RandomModelGenerator.generate(CreateProjectRequest.class);

        ProjectResponse createdProject = projectSteps.create(request);
        registerProjectForCleanup(createdProject.getId());

        String parentProjectId = createdProject.getParentProject() == null
                ? null
                : createdProject.getParentProject().getId();

        softly.assertThat(createdProject.getId()).as("Generated TeamCity project id").isNotBlank();
        softly.assertThat(createdProject.getName()).isEqualTo(request.getName());
        softly.assertThat(parentProjectId).isEqualTo("_Root");
    }
}
