package teamcity.ui.support;

import io.restassured.specification.RequestSpecification;
import teamcity.api.models.BuildResponse;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.steps.*;

import java.time.Duration;

public class BuildFixtureFactory {
    private static final Duration BUILD_FINISH_TIMEOUT = Duration.ofMinutes(5);

    private final BuildScenarioSteps buildScenarioSteps = new BuildScenarioSteps();
    private final RequestSpecification adminSpec = RequestSpecs.systemAdminSpec();
    private final BuildTypeSteps buildTypeSteps = new BuildTypeSteps(adminSpec);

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
        BuildResponse queuedBuild = new BuildQueueSteps(adminSpec).queueBuild(buildTypeId);
        if (queuedBuild.getId() == null) {
            throw new IllegalStateException("Queued build did not return an ID for " + buildTypeId);
        }
        return new BuildSteps(adminSpec).waitForFinishedState(queuedBuild.getId(), BUILD_FINISH_TIMEOUT);
    }

    public enum StepOutcome {
        PASSING,
        FAILING
    }
}
