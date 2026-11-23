package teamcity.api;

import io.qameta.allure.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.models.comparison.ModelAssertions;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.steps.BuildTypeSteps;
import teamcity.api.steps.ProjectSteps;

import java.util.List;

@Epic("TeamCity On-Premises")
@Feature("BuildConfiguration")
@Owner("Валерия")
@Tag("P0")
public class BuildConfigurationTest extends BaseApiTest {

    @Test
    @Story("BT-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BT-01 Системный админ может создать Build Configuration")
    public void adminCanCreateBuildConfigurationTest() {
        ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
        BuildTypeSteps buildTypeSteps = new BuildTypeSteps(RequestSpecs.systemAdminSpec());

        // 1 - админ создает проект
        CreateProjectRequest projectRequest = RandomModelGenerator.generate(CreateProjectRequest.class);
        ProjectResponse createdProject = projectSteps.create(projectRequest);

        // 2 - админ создает билд конфигурацию
        CreateBuildTypeRequest buildTypeRequest = RandomModelGenerator.generate(CreateBuildTypeRequest.class);
        BuildTypeResponse createdBuildConfiguration =
                buildTypeSteps.createBuildConfiguration(createdProject.getId(), buildTypeRequest);

        // 3 - ответ POST соответствует запросу и проекту
        BuildTypeResponse expected = BuildTypeResponse.builder()
                .id(createdBuildConfiguration.getId())
                .name(buildTypeRequest.getName())
                .projectId(createdProject.getId())
                .projectName(createdProject.getName())
                .build();
        softly.assertThat(createdBuildConfiguration.getId()).as("id билд конфигурации").isNotBlank();
        ModelAssertions comparison = new ModelAssertions(softly);
        comparison.assertThatModels("buildType.created", expected, createdBuildConfiguration);

        // 4 - контрольный GET: конфигурация реально сохранена
        BuildTypeResponse fromServer =
                buildTypeSteps.getBuildConfigurationByBuildTypeId(createdBuildConfiguration.getId());
        comparison.assertThatModels("buildType.saved", expected, fromServer);
    }

    @Test
    @Story("BT-08")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BT-08 Системный админ может добавить Maven шаг в билд-конфигурацию")
    void shouldAddMavenStepToBuildConfiguration() {
        String EXPECTED_PROPERTY_VALUE = "clean test";

        ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
        BuildTypeSteps buildTypeSteps = new BuildTypeSteps(RequestSpecs.systemAdminSpec());

        // 1 - админ создает проект
        CreateProjectRequest projectRequest = RandomModelGenerator.generate(CreateProjectRequest.class);
        ProjectResponse createdProject = projectSteps.create(projectRequest);

        // 2 - админ создает билд конфигурацию
        CreateBuildTypeRequest buildTypeRequest = RandomModelGenerator.generate(CreateBuildTypeRequest.class);
        BuildTypeResponse createdBuildConfiguration =
                buildTypeSteps.createBuildConfiguration(createdProject.getId(), buildTypeRequest);

        // 3 - админ создает билд степ с типом Maven
        BuildStepResponse created = buildTypeSteps.createBuildStep(
                BuildStepType.MAVEN,
                createdBuildConfiguration.getId(),
                List.of(new Property("goals", "clean test"))
        );

        softly.assertThat(created.getId()).as("Generated step id").isNotBlank();
        CreateBuildStepRequest expected = CreateBuildStepRequest.builder().type(BuildStepType.MAVEN).build();
        ModelAssertions comparison = new ModelAssertions(softly);
        comparison.assertThatModels("buildStep.created", expected, created);
        softly.assertThat(created.getProperties().getProperty())
                .filteredOn(p -> "goals".equals(p.getName()))
                .extracting(Property::getValue)
                .containsExactly(EXPECTED_PROPERTY_VALUE);

        // контроль через GET: шаг реально сохранён в конфигурации
        BuildStepsResponse steps = buildTypeSteps.getSteps(createdBuildConfiguration.getId());

        comparison.assertThatModels("buildStep.saved", BuildStepsResponse.builder().count(1).build(), steps);
        softly.assertThat(steps.getStep()).extracting(BuildStepResponse::getId).contains(created.getId());
    }
}
