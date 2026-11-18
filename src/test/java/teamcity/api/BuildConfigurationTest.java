package teamcity.api;

import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.steps.BuildTypeSteps;
import teamcity.api.steps.ProjectSteps;

import java.util.List;

public class BuildConfigurationTest extends BaseApiTest {

    @Test
    @Story("BT-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BT-01 Системный админ может создать Build Configuration")
    public void adminCanCreateBuildConfigurationTest() {
        // TODO - Лере подумать
        ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
        BuildTypeSteps buildTypeSteps = new BuildTypeSteps(RequestSpecs.systemAdminSpec());

        // 1 - админ создает проект
        CreateProjectRequest projectRequest = RandomModelGenerator.generate(CreateProjectRequest.class);
        ProjectResponse createdProject = projectSteps.create(projectRequest);
        registerProjectForCleanup(createdProject.getId()); // конфигурация удалится каскадно

        // 2 - админ создает билд конфигурацию
        CreateBuildTypeRequest buildTypeRequest = RandomModelGenerator.generate(CreateBuildTypeRequest.class);
        BuildTypeResponse createdBuildConfiguration =
                buildTypeSteps.createBuildConfiguration(createdProject.getId(), buildTypeRequest);

        //3 - ответ POST соответствует запросу и проекту
        softly.assertThat(createdBuildConfiguration.getId()).as("id билд конфигурации").isNotBlank();
        softly.assertThat(createdBuildConfiguration.getName()).as("name").isEqualTo(buildTypeRequest.getName());
        softly.assertThat(createdBuildConfiguration.getProjectId()).as("projectId").isEqualTo(createdProject.getId());
        softly.assertThat(createdBuildConfiguration.getProjectName()).as("projectName").isEqualTo(createdProject.getName());

        // 4 - контрольный GET: конфигурация реально сохранена
        BuildTypeResponse fromServer =
                buildTypeSteps.getBuildConfigurationByBuildTypeId(createdBuildConfiguration.getId());
        softly.assertThat(fromServer.getId()).as("id").isEqualTo(createdBuildConfiguration.getId());
        softly.assertThat(fromServer.getName()).as("name").isEqualTo(buildTypeRequest.getName());
        softly.assertThat(fromServer.getProjectId()).as("projectId").isEqualTo(createdProject.getId());
        softly.assertThat(fromServer.getProjectName()).as("projectName").isEqualTo(createdProject.getName());
    }

    @Test
    @Story("BT-08")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BT-08 Системный админ может добавить Maven шаг в билд-конфигурацию")
    void shouldAddMavenStepToBuildConfiguration() {

        String EXPECTED_PROPERTY_VALUE = "clean test";

        // 0 - Лере подумать
        ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
        BuildTypeSteps buildTypeSteps = new BuildTypeSteps(RequestSpecs.systemAdminSpec());

        // 1 - админ создает проект
        CreateProjectRequest projectRequest = RandomModelGenerator.generate(CreateProjectRequest.class);
        ProjectResponse createdProject = projectSteps.create(projectRequest);
        registerProjectForCleanup(createdProject.getId()); // конфигурация удалится каскадно

        // 2 - админ создает билд конфигурацию
        CreateBuildTypeRequest buildTypeRequest = RandomModelGenerator.generate(CreateBuildTypeRequest.class);
        BuildTypeResponse createdBuildConfiguration =
                buildTypeSteps.createBuildConfiguration(createdProject.getId(), buildTypeRequest);

        // 3 - админ создает билд степ с типом Maven
        BuildStepResponse created = buildTypeSteps.createBuildStepByType(
                BuildStepType.MAVEN,
                createdBuildConfiguration.getId(),
                List.of(new Property("goals", "clean test")));

        // TODO Лере - обновить
        softly.assertThat(created.getId()).as("Generated step id").isNotBlank();
        softly.assertThat(created.getType()).isEqualTo(BuildStepType.MAVEN);
        softly.assertThat(created.getProperties().getProperty())
                .filteredOn(p -> "goals".equals(p.getName()))
                .extracting(Property::getValue)
                .containsExactly(EXPECTED_PROPERTY_VALUE);

        // контроль через GET: шаг реально сохранён в конфигурации
        BuildStepsResponse steps = buildTypeSteps.getSteps(createdBuildConfiguration.getId());

        softly.assertThat(steps.getCount()).isEqualTo(1);
        softly.assertThat(steps.getStep())
                .extracting(BuildStepResponse::getId)
                .contains(created.getId());
    }
}
