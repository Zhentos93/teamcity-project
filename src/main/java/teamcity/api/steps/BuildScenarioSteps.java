package teamcity.api.steps;

import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.BuildTypeResponse;
import teamcity.api.models.CreateBuildTypeRequest;
import teamcity.api.models.CreateProjectRequest;
import teamcity.api.models.ProjectResponse;
import teamcity.api.specs.RequestSpecs;

public class BuildScenarioSteps {
    private final ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
    private final BuildTypeSteps buildTypeSteps = new BuildTypeSteps(RequestSpecs.systemAdminSpec());

    //Создание тестовой конфигурация сборки (проект + конф сборки + шаг)
    public BuildFixture createBuildWithSuccessfulStep() {
        return createBuild(true);
    }

    public BuildFixture createBuildWithFailingStep() {
        return createBuild(false);
    }

    //создание проекта+ конфиг + шаг (успешный/нет)
    // проект и билд конфигурация сами попадают в TestDataStorage (через ProjectSteps / BuildTypeSteps)
    private BuildFixture createBuild(boolean successful) {
        ProjectResponse project = projectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));
        BuildTypeResponse buildType = buildTypeSteps.createBuildConfiguration(project.getId(),
                RandomModelGenerator.generate(CreateBuildTypeRequest.class));

        if (successful) {
            buildTypeSteps.createSuccessfulCommandLineStep(buildType.getId());
        } else {
            buildTypeSteps.createFailedBuildStep(buildType.getId());
        }

        return new BuildFixture(project.getId(), buildType.getId());
    }

    //fixture — объект с ID проекта и конфигурацией.
    public record BuildFixture(String projectId, String buildTypeId) {
    }
}