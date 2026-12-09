package teamcity.ui.support;

import io.restassured.specification.RequestSpecification;
import teamcity.api.models.BuildStepResponse;
import teamcity.api.models.Property;
import teamcity.api.models.StepProperty;
import teamcity.api.requests.steps.AgentSteps;
import teamcity.api.requests.steps.BuildSteps;
import teamcity.api.requests.steps.BuildTypeSteps;

import java.util.HashSet;
import java.util.List;

public class MavenBuildPreparation {
    private static final int AGENT_COMPATIBILITY_TIMEOUT_SECONDS = 45;
    private static final String STEP_PROPERTIES_FIELDS = "count,step(id,properties(property(name,value)))";

    private final RequestSpecification userSpecification;
    private final BuildTypeSteps buildTypeSteps;

    public MavenBuildPreparation(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
        buildTypeSteps = new BuildTypeSteps(userSpecification);
    }

    /**
     * Настраивает импортированную конфигурацию и выбранного агента, регистрирует очистку до Run.
     */
    public void prepareMavenArtifactBuild(String buildTypeId, String agentName, String artifactRules) {
        configureMavenArtifactBuild(buildTypeId, artifactRules);
        buildTypeSteps.addAgentRequirementForAgentName(buildTypeId, agentName);
        if (!new AgentSteps(userSpecification).waitForCompatibleBuildType(
                agentName, buildTypeId, AGENT_COMPATIBILITY_TIMEOUT_SECONDS)) {
            throw new IllegalStateException("Агент " + agentName + " несовместим с конфигурацией " + buildTypeId);
        }
        new BuildSteps(userSpecification).registerUnfinishedBuildCleanup(buildTypeId);
    }

    private void configureMavenArtifactBuild(String buildTypeId, String artifactRules) {
        BuildStepResponse maven = requireSingleBuildStep(buildTypeId);
        List<Property> properties = List.of(
                StepProperty.GOALS.with("clean package"),
                StepProperty.RUNNER_ARGS.with("-Dmaven.test.failure.ignore=false"));
        properties.forEach(property -> buildTypeSteps.setBuildStepProperty(buildTypeId, maven.getId(), property));
        buildTypeSteps.setArtifactRules(buildTypeId, artifactRules);

        BuildStepResponse saved = requireSingleBuildStep(buildTypeId);
        if (!maven.getId().equals(saved.getId()) || !containsProperties(saved, properties)) {
            throw new IllegalStateException("Не сохранены настройки обнаруженного Maven-шага: " + buildTypeId);
        }
    }

    private boolean containsProperties(BuildStepResponse step, List<Property> expected) {
        return step.getProperties() != null
                && step.getProperties().getProperty() != null
                && new HashSet<>(step.getProperties().getProperty()).containsAll(expected);
    }

    private BuildStepResponse requireSingleBuildStep(String buildTypeId) {
        List<BuildStepResponse> steps = buildTypeSteps.getSteps(buildTypeId, STEP_PROPERTIES_FIELDS).getStep();
        if (steps == null || steps.size() != 1) {
            throw new IllegalStateException("Ожидался один выбранный через UI шаг: " + buildTypeId);
        }
        BuildStepResponse step = steps.getFirst();
        if (step.getId() == null || step.getId().isBlank()) {
            throw new IllegalStateException("У выбранного через UI шага отсутствует ID: " + buildTypeId);
        }
        return step;
    }
}
