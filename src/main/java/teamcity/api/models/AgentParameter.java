package teamcity.api.models;

/** Параметры агента, по которым задаются требования. */
public enum AgentParameter {
    AGENT_NAME("teamcity.agent.name");

    private final String key;

    AgentParameter(String key) {
        this.key = key;
    }

    public String getKey() {
        return key;
    }
}
