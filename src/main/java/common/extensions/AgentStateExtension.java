package common.extensions;

import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import teamcity.api.configs.Config;
import teamcity.api.requests.steps.AgentSteps;

public class AgentStateExtension implements BeforeEachCallback {
    @Override
    public void beforeEach(ExtensionContext context) {
        new AgentSteps().registerAgentStateRestore(Config.agentName());
    }
}
