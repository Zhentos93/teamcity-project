package teamcity.ui.support;

import io.restassured.specification.RequestSpecification;
import teamcity.api.models.BuildResponse;
import teamcity.api.requests.steps.*;
import teamcity.api.specs.RequestSpecs;

import java.time.Duration;

public class BuildFixtureFactory {
    public static final Duration BUILD_FINISH_TIMEOUT = Duration.ofMinutes(3);

    private final BuildScenarioSteps buildScenarioSteps;
    private final RequestSpecification userSpecification;
    private final BuildTypeSteps buildTypeSteps;

    public BuildFixtureFactory() {
        this(RequestSpecs.systemAdminSpec());
    }

    public BuildFixtureFactory(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
        buildScenarioSteps = new BuildScenarioSteps(userSpecification);
        buildTypeSteps = new BuildTypeSteps(userSpecification);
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
