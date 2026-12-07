package teamcity.ui.support;

import io.restassured.specification.RequestSpecification;
import teamcity.api.configs.Config;
import teamcity.api.models.BuildResponse;
import teamcity.api.models.BuildStepResponse;
import teamcity.api.models.Property;
import teamcity.api.models.StepProperty;
import teamcity.api.requests.steps.*;
import teamcity.api.specs.RequestSpecs;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;

public class BuildFixtureFactory {
    public static final Duration BUILD_FINISH_TIMEOUT = Duration.ofMinutes(3);
    private static final int AGENT_COMPATIBILITY_TIMEOUT_SECONDS = 45;
    private static final String STEP_PROPERTIES_FIELDS = "count,step(id,properties(property(name,value)))";

    private final BuildScenarioSteps buildScenarioSteps;
    private final RequestSpecification userSpecification;
    private final BuildTypeSteps buildTypeSteps;
    private final AgentSteps agentSteps;

    public BuildFixtureFactory() {
        this(RequestSpecs.systemAdminSpec());
    }

    public BuildFixtureFactory(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
        buildScenarioSteps = new BuildScenarioSteps(userSpecification);
        buildTypeSteps = new BuildTypeSteps(userSpecification);
        agentSteps = new AgentSteps(userSpecification);
    }

    public BuildScenarioSteps.BuildFixture create(StepOutcome outcome) {
        BuildScenarioSteps.BuildFixture fixture = switch (outcome) {
            case PASSING -> buildScenarioSteps.createBuildWithSuccessfulStep();
            case FAILING -> buildScenarioSteps.createBuildWithFailingStep();
        };

        prepareBuildAgent(fixture.buildTypeId());
        return fixture;
    }

    public CompletedBuildFixture createCompletedBuild(StepOutcome outcome) {
        BuildScenarioSteps.BuildFixture fixture = create(outcome);
        BuildResponse completedBuild = queueAndWait(fixture.buildTypeId());
        return new CompletedBuildFixture(fixture.projectId(), fixture.buildTypeId(), completedBuild.getId());
    }

    /**
     * Проверяет готовность выбранного агента сборки, не меняя его состояние.
     */
    public String requireReadyBuildAgent() {
        String agentName = Config.buildAgentName();
        boolean ready = agentSteps.findReadyAgents().stream()
                .anyMatch(agent -> agentName.equals(agent.getName()));
        if (!ready) {
            throw new IllegalStateException("Агент сборки должен быть подключён, авторизован и включён: " + agentName);
        }
        return agentName;
    }

    /**
     * Настраивает импортированную Maven-конфигурацию через API и регистрирует очистку до запуска через UI.
     */
    public void prepareMavenArtifactBuild(String buildTypeId, String agentName, String artifactRules) {
        configureMavenArtifactBuild(buildTypeId, artifactRules);
        if (!agentSteps.waitForCompatibleBuildType(
                agentName,
                buildTypeId,
                AGENT_COMPATIBILITY_TIMEOUT_SECONDS
        )) {
            throw new IllegalStateException("Агент " + agentName + " несовместим с конфигурацией " + buildTypeId);
        }
        new BuildSteps(userSpecification).registerUnfinishedBuildCleanup(buildTypeId);
    }

    /**
     * Готовит к сборке артефакта Maven-шаг, созданный через UI, сохраняя его ID.
     */
    public void configureMavenArtifactBuild(String buildTypeId, String artifactRules) {
        BuildStepResponse maven = requireSingleBuildStep(buildTypeId);
        List<Property> properties = List.of(
                StepProperty.GOALS.with("clean package"),
                StepProperty.RUNNER_ARGS.with("-Dmaven.test.failure.ignore=false")
        );
        properties.forEach(property -> buildTypeSteps.setBuildStepProperty(buildTypeId, maven.getId(), property));
        buildTypeSteps.setArtifactRules(buildTypeId, artifactRules);

        BuildStepResponse saved = requireSingleBuildStep(buildTypeId);
        if (!maven.getId()
                .equals(saved.getId()) || saved.getProperties() == null || saved.getProperties()
                .getProperty() == null || !new HashSet<>(saved.getProperties()
                .getProperty())
                .containsAll(properties)) {
            throw new IllegalStateException("Не сохранены настройки обнаруженного Maven-шага: " + buildTypeId);
        }
    }

    private BuildStepResponse requireSingleBuildStep(String buildTypeId) {
        List<BuildStepResponse> steps = buildTypeSteps.getSteps(buildTypeId, STEP_PROPERTIES_FIELDS)
                .getStep();
        if (steps == null || steps.size() != 1 || steps.getFirst()
                .getId() == null || steps.getFirst()
                .getId()
                .isBlank()
        ) {
            throw new IllegalStateException("Ожидался один выбранный через UI шаг: " + buildTypeId);
        }
        return steps.getFirst();
    }

    private void prepareBuildAgent(String buildTypeId) {
        AgentSteps agentSteps = new AgentSteps();
        agentSteps.registerAgentStateRestore(AgentSteps.BUILD_AGENT_NAME);
        agentSteps.getReadyAgent();
        buildTypeSteps.addAgentRequirementForAgentName(buildTypeId, AgentSteps.BUILD_AGENT_NAME);
    }

    private BuildResponse queueAndWait(String buildTypeId) {
        BuildResponse queuedBuild = new BuildQueueSteps(userSpecification).queueBuild(buildTypeId);
        if (queuedBuild.getId() == null) {
            throw new IllegalStateException("Queued build did not return an ID for " + buildTypeId);
        }
        return new BuildSteps(userSpecification).waitForFinishedState(queuedBuild.getId(), BUILD_FINISH_TIMEOUT);
    }

    public enum StepOutcome {
        PASSING,
        FAILING
    }
}
