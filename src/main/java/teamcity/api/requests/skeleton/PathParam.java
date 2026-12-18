package teamcity.api.requests.skeleton;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Map;

@Getter
@AllArgsConstructor
public enum PathParam {
    AGENT_LOCATOR("agentLocator"),
    USER_LOCATOR("userLocator"),
    ROLE_ID("roleId"),
    SCOPE("scope"),
    FIELD("field"),
    TOKEN_NAME("tokenName"),
    PROJECT_LOCATOR("projectLocator"),
    VCS_ROOT_LOCATOR("vcsRootLocator"),
    BT_LOCATOR("btLocator"),
    STEP_ID("stepId"),
    BUILD_LOCATOR("buildLocator"),
    QUEUED_BUILD_LOCATOR("queuedBuildLocator"),
    POOL_LOCATOR("poolLocator");

    private final String value;

    // PathParam.PROJECT_LOCATOR.of(Locator.ID.of("MyProject")) -> {projectLocator = "id:MyProject"}
    public Map<String, String> of(String locator) {
        return Map.of(value, locator);
    }
}
