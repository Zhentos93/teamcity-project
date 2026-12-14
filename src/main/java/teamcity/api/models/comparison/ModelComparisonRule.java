package teamcity.api.models.comparison;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ModelComparisonRule {

    // Projects
    PROJECT_CREATED("project.created"),
    PROJECT_PARENT("project.parent"),
    PROJECT_SAVED("project.saved"),
    PROJECT_ACCESSIBLE("project.accessible"),

    // VCS roots
    VCS_ROOT_CREATED("vcsRoot.created"),
    VCS_ROOT_SAVED("vcsRoot.saved"),
    VCS_ROOT_ATTACHED("vcsRoot.attached"),

    // Build configurations and steps
    BUILD_TYPE_CREATED("buildType.created"),
    BUILD_TYPE_PROJECT("buildType.project"),
    BUILD_TYPE_SAVED("buildType.saved"),
    BUILD_STEP_SAVED("buildStep.saved"),

    // Builds
    BUILD_QUEUED("build.queued"),
    BUILD_SAVED("build.saved"),
    BUILD_QUEUE_ENTRY("build.queueEntry"),
    BUILD_STATE("build.state"),
    BUILD_FINISHED("build.finished"),
    BUILD_IDENTITY("build.identity"),
    BUILD_CANCEL_COMMENT("build.cancelComment"),

    // Agents and pools
    AGENT_READY("agent.ready"),
    AGENT_AUTHORIZED("agent.authorized"),
    AGENT_AUTHORIZATION("agent.authorization"),
    AGENT_ENABLED("agent.enabled"),
    AGENT_STATUS("agent.status"),
    AGENT_POOL("agent.pool"),
    POOL_SAVED("pool.saved"),

    // Users and tokens
    USER_CREATED("user.created"),
    USER_IDENTITY("user.identity"),
    USER_NAME("user.name"),
    TOKEN_CREATED("token.created");

    private final String value;
}
