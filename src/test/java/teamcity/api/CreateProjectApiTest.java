package teamcity.api;

import io.qameta.allure.*;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.CreateProjectRequest;
import teamcity.api.models.ProjectResponse;

@Epic("TeamCity On-Premises")
@Feature("Projects")
@Owner("Женя")
@Tag("P0")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class CreateProjectApiTest extends BaseApiTest {
    private static final Logger LOGGER = LoggerFactory.getLogger(CreateProjectApiTest.class);

    @Test
    @Story("PRJ-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("PRJ-01 Создание проекта с корректным именем")
    void shouldCreateProjectInRootProject() {
        LOGGER.info("[PRJ-01] Test started");
        CreateProjectRequest request = RandomModelGenerator.generate(CreateProjectRequest.class);

        ProjectResponse createdProject = projectSteps.create(request);
        registerProjectForCleanup(createdProject.getId());

        String parentProjectId = createdProject.getParentProject() == null
                ? null
                : createdProject.getParentProject().getId();

        SoftAssertions softly = new SoftAssertions();

        softly.assertThat(createdProject.getId()).as("Generated TeamCity project id").isNotBlank();
        softly.assertThat(createdProject.getName()).isEqualTo(request.getName());
        softly.assertThat(parentProjectId).isEqualTo("_Root");
        softly.assertAll();
        LOGGER.info("[PRJ-01] Response assertions passed");
    }
}
