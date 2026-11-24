package teamcity.api.requests.skeleton;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum PathParam {
    USER_LOCATOR("userLocator"),
    ROLE_ID("roleId"),
    SCOPE("scope"),
    FIELD("field"),
    TOKEN_NAME("tokenName"),
    PROJECT_LOCATOR("projectLocator"),
    VCS_ROOT_LOCATOR("vcsRootLocator"),
    BUILD_TYPE_LOCATOR("btLocator");

    private final String value;
}
