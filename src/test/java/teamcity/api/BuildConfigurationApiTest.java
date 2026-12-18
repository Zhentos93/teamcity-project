package teamcity.api;

import common.annotations.WithBuildType;
import common.annotations.WithProject;
import io.qameta.allure.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.models.comparison.ModelAssertions;
import teamcity.api.models.comparison.ModelComparisonRule;
import teamcity.api.requests.steps.BuildTypeSteps;
import teamcity.api.specs.RequestSpecs;

import java.util.List;

@Epic("TeamCity On-Premises")
@Feature("BuildConfiguration")
@Owner("Валерия")
@Tag("P0")
public class BuildConfigurationApiTest extends BaseApiTest {
    private static final String MAVEN_GOALS = "clean test";

    @Test
    @WithProject
    @Story("BT-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BT-01 Системный админ может создать Build Configuration")
    public void adminCanCreateBuildConfigurationTest(ProjectResponse createdProject) {
        BuildTypeSteps buildTypeSteps = new BuildTypeSteps(RequestSpecs.systemAdminSpec());

        CreateBuildTypeRequest buildTypeRequest = RandomModelGenerator.generate(CreateBuildTypeRequest.class);
        BuildTypeResponse createdBuildConfiguration =
                buildTypeSteps.createBuildConfiguration(createdProject.getId(), buildTypeRequest);

        softly.assertThat(createdBuildConfiguration.getId()).as("id билд конфигурации").isNotBlank();
        ModelAssertions comparison = new ModelAssertions(softly);
        // ответ на создание: то, что отправили, и проект из предусловия
        comparison.assertThatModels(ModelComparisonRule.BUILD_TYPE_CREATED, buildTypeRequest, createdBuildConfiguration);
        comparison.assertThatModels(ModelComparisonRule.BUILD_TYPE_PROJECT, createdProject, createdBuildConfiguration);

        // сохранённое на сервере совпадает с ответом на создание
        BuildTypeResponse fromServer =
                buildTypeSteps.getBuildConfigurationByBuildTypeId(createdBuildConfiguration.getId());
        comparison.assertThatModels(ModelComparisonRule.BUILD_TYPE_SAVED, createdBuildConfiguration, fromServer);
    }

    @Test
    @WithProject
    @WithBuildType
    @Story("BT-08")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("BT-08 Системный админ может добавить Maven шаг в билд-конфигурацию")
    void shouldAddMavenStepToBuildConfiguration(BuildTypeResponse createdBuildConfiguration) {
        BuildTypeSteps buildTypeSteps = new BuildTypeSteps(RequestSpecs.systemAdminSpec());

        BuildStepResponse created = buildTypeSteps.createBuildStep(
                BuildStepType.MAVEN,
                createdBuildConfiguration.getId(),
                List.of(StepProperty.GOALS.with(MAVEN_GOALS))
        );

        softly.assertThat(created.getId()).as("Generated step id").isNotBlank();
        softly.assertThat(created.getType()).as("тип шага").isEqualTo(BuildStepType.MAVEN);
        softly.assertThat(created.getProperties().getProperty())
                .filteredOn(p -> StepProperty.GOALS.getKey().equals(p.getName()))
                .extracting(Property::getValue)
                .containsExactly(MAVEN_GOALS);

        BuildStepsResponse steps = buildTypeSteps.getSteps(createdBuildConfiguration.getId());

        softly.assertThat(steps.getCount()).as("количество шагов").isEqualTo(1);

        // сохранённый на сервере шаг совпадает с ответом на создание
        BuildStepResponse fromServer = steps.getStep().stream()
                .filter(step -> created.getId().equals(step.getId()))
                .findFirst()
                .orElse(null);
        new ModelAssertions(softly).assertThatModels(ModelComparisonRule.BUILD_STEP_SAVED, created, fromServer);
    }
}
