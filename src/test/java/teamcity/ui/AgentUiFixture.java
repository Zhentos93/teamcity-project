package teamcity.ui;

import teamcity.api.configs.Config;
import teamcity.api.steps.AgentSteps;

final class AgentUiFixture {
    private final String agentName = Config.agentName();
    private final AgentSteps agentSteps = new AgentSteps();

    String prepareUnauthorizedAgent() {
        agentSteps.registerAgentStateRestore(agentName);
        agentSteps.setAuthorized(agentName, false);
        return agentName;
    }

    String prepareAuthorizedAndEnabledAgent() {
        agentSteps.registerAgentStateRestore(agentName);
        agentSteps.setAuthorized(agentName, true);
        agentSteps.setEnabled(agentName, true);
        return agentName;
    }
}
