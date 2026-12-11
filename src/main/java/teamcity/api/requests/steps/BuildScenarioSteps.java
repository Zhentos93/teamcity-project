package teamcity.api.requests.steps;

import io.qameta.allure.Allure;
import io.restassured.specification.RequestSpecification;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.BuildTypeResponse;
import teamcity.api.models.CreateBuildTypeRequest;
import teamcity.api.models.CreateProjectRequest;
import teamcity.api.models.ProjectResponse;
import teamcity.api.specs.RequestSpecs;

public class BuildScenarioSteps {
    private final ProjectSteps projectSteps;
    private final BuildTypeSteps buildTypeSteps;

    public BuildScenarioSteps() {
        this(RequestSpecs.systemAdminSpec());
    }

    public BuildScenarioSteps(RequestSpecification userSpecification) {
        projectSteps = new ProjectSteps(userSpecification);
        buildTypeSteps = new BuildTypeSteps(userSpecification);
    }

    public BuildFixture createBuildWithSuccessfulStep() {
        return Allure.step("Подготовить конфигурацию с успешным шагом сборки", () -> {
            return createBuild(true);
        });
    }

    public BuildFixture createBuildWithFailingStep() {
        return Allure.step("Подготовить конфигурацию с падающим шагом сборки", () -> {
            return createBuild(false);
        });
    }

    // проект и билд конфигурация сами попадают в TestDataStorage (через ProjectSteps / BuildTypeSteps)
    private BuildFixture createBuild(boolean successful) {
        ProjectResponse project = projectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));
        BuildTypeResponse buildType = buildTypeSteps.createBuildConfiguration(
                project.getId(), RandomModelGenerator.generate(CreateBuildTypeRequest.class));

        if (successful) {
            buildTypeSteps.createSuccessfulCommandLineStep(buildType.getId());
        } else {
            buildTypeSteps.createFailedBuildStep(buildType.getId());
        }

        return new BuildFixture(project.getId(), buildType.getId());
    }

    // fixture — объект с ID проекта и конфигурацией.
    public record BuildFixture(String projectId, String buildTypeId) {
    }
}
