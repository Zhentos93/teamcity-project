package teamcity.ui.support;

import teamcity.api.configs.Config;
import teamcity.api.requests.steps.AgentSteps;

public class AgentUiFixture {
    private final String agentName = Config.agentName();
    private final AgentSteps agentSteps = new AgentSteps();

    public String prepareUnauthorizedAgent() {
        agentSteps.registerAgentStateRestore(agentName);
        agentSteps.setAuthorized(agentName, false);
        return agentName;
    }

    public String prepareAuthorizedAndEnabledAgent() {
        agentSteps.registerAgentStateRestore(agentName);
        agentSteps.setAuthorized(agentName, true);
        agentSteps.setEnabled(agentName, true);
        return agentName;
    }
}
