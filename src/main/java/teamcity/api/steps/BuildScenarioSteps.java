package teamcity.api.steps;

import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.BuildTypeResponse;
import teamcity.api.models.CreateBuildTypeRequest;
import teamcity.api.models.CreateProjectRequest;
import teamcity.api.models.ProjectResponse;
import teamcity.api.specs.RequestSpecs;

import java.util.ArrayList;
import java.util.List;

public class BuildScenarioSteps {
    private final ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
    private final BuildTypeSteps buildTypeSteps = new BuildTypeSteps(RequestSpecs.systemAdminSpec());
    private final List<String> createdBuildTypeIds = new ArrayList<>();

    //Создание тестовой конфигурация сборки (проект + конф сборки + шаг)
    public BuildFixture createBuildWithSuccessfulStep() {
        return createBuildScenario(true);
    }

    public BuildFixture createBuildWithFailingStep() {
        return createBuildScenario(false);
    }

    //удаляет конфигурации, сборки и проекты
    public void cleanupCreatedBuilds() {
        RuntimeException cleanupFailure = null;

        for (int index = createdBuildTypeIds.size() - 1; index >= 0; index--) {
            String buildTypeId = createdBuildTypeIds.get(index);
            try {
                buildTypeSteps.deleteBuildConfiguration(buildTypeId);
                createdBuildTypeIds.remove(index);
            } catch (RuntimeException exception) {
                cleanupFailure = addCleanupFailure(cleanupFailure, exception);
            }
        }

        try {
            projectSteps.deleteCreatedProjects();
        } catch (RuntimeException exception) {
            cleanupFailure = addCleanupFailure(cleanupFailure, exception);
        }

        if (cleanupFailure != null) {
            throw cleanupFailure;
        }
    }

    //создание проекта+ конфиг + шаг (успешный/нет)
    private BuildFixture createBuildScenario(boolean successful) {
        ProjectResponse project = projectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));
        BuildTypeResponse buildType = buildTypeSteps.createBuildConfiguration(
                project.getId(),
                RandomModelGenerator.generate(CreateBuildTypeRequest.class));
        createdBuildTypeIds.add(buildType.getId());

        if (successful) {
            buildTypeSteps.createSuccessfulCommandLineStep(buildType.getId());
        } else {
            buildTypeSteps.createFailedBuildStep(buildType.getId());
        }

        return new BuildFixture(project.getId(), buildType.getId());
    }

    private RuntimeException addCleanupFailure(RuntimeException current, RuntimeException next) {
        if (current == null) {
            return next;
        }
        current.addSuppressed(next); //добавляется как доп ошибка
        return current;
    }

    //fixture — объект с ID проекта и конфигурацией.
    public record BuildFixture(String projectId, String buildTypeId) {
    }
}
