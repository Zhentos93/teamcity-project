package teamcity.api.models;

import lombok.Getter;

/**
 * Параметры агента, по которым задаются требования.
 */
@Getter
public enum AgentParameter {
    AGENT_NAME("teamcity.agent.name");

    private final String key;

    AgentParameter(String key) {
        this.key = key;
    }
}
