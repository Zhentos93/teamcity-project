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
    private static final String MAVEN_GOALS = "clean test";

    @Test
    @Story("BT-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BT-01 Системный админ может создать Build Configuration")
    public void adminCanCreateBuildConfigurationTest() {
        ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
        BuildTypeSteps buildTypeSteps = new BuildTypeSteps(RequestSpecs.systemAdminSpec());

        CreateProjectRequest projectRequest = RandomModelGenerator.generate(CreateProjectRequest.class);
        ProjectResponse createdProject = projectSteps.create(projectRequest);

        CreateBuildTypeRequest buildTypeRequest = RandomModelGenerator.generate(CreateBuildTypeRequest.class);
        BuildTypeResponse createdBuildConfiguration =
                buildTypeSteps.createBuildConfiguration(createdProject.getId(), buildTypeRequest);

        BuildTypeResponse expected = BuildTypeResponse.builder()
                .id(createdBuildConfiguration.getId())
                .name(buildTypeRequest.getName())
                .projectId(createdProject.getId())
                .projectName(createdProject.getName())
                .build();
        softly.assertThat(createdBuildConfiguration.getId()).as("id билд конфигурации").isNotBlank();
        ModelAssertions comparison = new ModelAssertions(softly);
        comparison.assertThatModels("buildType.created", expected, createdBuildConfiguration);

        BuildTypeResponse fromServer =
                buildTypeSteps.getBuildConfigurationByBuildTypeId(createdBuildConfiguration.getId());
        comparison.assertThatModels("buildType.saved", expected, fromServer);
    }

    @Test
    @Story("BT-08")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BT-08 Системный админ может добавить Maven шаг в билд-конфигурацию")
    void shouldAddMavenStepToBuildConfiguration() {
        ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
        BuildTypeSteps buildTypeSteps = new BuildTypeSteps(RequestSpecs.systemAdminSpec());

        CreateProjectRequest projectRequest = RandomModelGenerator.generate(CreateProjectRequest.class);
        ProjectResponse createdProject = projectSteps.create(projectRequest);

        CreateBuildTypeRequest buildTypeRequest = RandomModelGenerator.generate(CreateBuildTypeRequest.class);
        BuildTypeResponse createdBuildConfiguration =
                buildTypeSteps.createBuildConfiguration(createdProject.getId(), buildTypeRequest);

        BuildStepResponse created = buildTypeSteps.createBuildStep(
                BuildStepType.MAVEN,
                createdBuildConfiguration.getId(),
                List.of(StepProperty.GOALS.with(MAVEN_GOALS))
        );

        softly.assertThat(created.getId()).as("Generated step id").isNotBlank();
        CreateBuildStepRequest expected = CreateBuildStepRequest.builder().type(BuildStepType.MAVEN).build();
        ModelAssertions comparison = new ModelAssertions(softly);
        comparison.assertThatModels("buildStep.created", expected, created);
        softly.assertThat(created.getProperties().getProperty())
                .filteredOn(p -> StepProperty.GOALS.getKey().equals(p.getName()))
                .extracting(Property::getValue)
                .containsExactly(MAVEN_GOALS);

        BuildStepsResponse steps = buildTypeSteps.getSteps(createdBuildConfiguration.getId());

        comparison.assertThatModels("buildStep.saved", BuildStepsResponse.builder().count(1).build(), steps);
        softly.assertThat(steps.getStep()).extracting(BuildStepResponse::getId).contains(created.getId());
    }
}
