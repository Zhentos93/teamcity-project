package teamcity.api;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.InjectSoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.steps.AdminSteps;
import teamcity.api.steps.AgentPoolSteps;
import teamcity.api.steps.BuildScenarioSteps;
import teamcity.api.steps.ProjectSteps;

@ExtendWith(SoftAssertionsExtension.class)
public abstract class BaseApiTest {

    protected final AdminSteps adminSteps = new AdminSteps();
    protected final AgentPoolSteps poolSteps = new AgentPoolSteps();
    protected final BuildScenarioSteps buildScenarioSteps = new BuildScenarioSteps();

    @InjectSoftAssertions
    protected SoftAssertions softly;

    @AfterEach
    void cleanUpTestData() {
        try {
            buildScenarioSteps.cleanupCreatedBuilds();
            //
            ProjectSteps adminProjectsSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
            adminProjectsSteps.deleteCreatedProjects();
            poolSteps.deleteCreatedPools();
        } finally {
            adminSteps.deleteCreatedUsers();
        }
    }
}
