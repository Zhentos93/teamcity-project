package teamcity.api.requests.skeleton;

import lombok.AllArgsConstructor;
import lombok.Getter;
import teamcity.api.models.*;

@Getter
@AllArgsConstructor
public enum Endpoint {
    USERS(
            "/users",
            CreateUserRequest.class,
            UserResponse.class
    ),

    USER(
            "/users/{userLocator}",
            BaseModel.class,
            UserResponse.class
    ),

    CURRENT_USER(
            "/users/current",
            BaseModel.class,
            UserResponse.class
    ),

    USER_FIELD(
            "/users/{userLocator}/{field}",
            BaseModel.class,
            BaseModel.class
    ),

    USER_ROLE(
            "/users/{userLocator}/roles/{roleId}/{scope}",
            BaseModel.class,
            BaseModel.class
    ),

    PROJECTS(
            "/projects",
            CreateProjectRequest.class,
            ProjectResponse.class
    ),

    PROJECT(
            "/projects/{projectLocator}",
            BaseModel.class,
            ProjectResponse.class
    ),

    VCS_ROOTS(
            "/vcs-roots",
            CreateVcsRootRequest.class,
            VcsRootResponse.class
    ),

    VCS_ROOT(
            "/vcs-roots/{vcsRootLocator}",
            BaseModel.class,
            VcsRootResponse.class
    ),

    BUILD_TYPE_VCS_ROOT_ENTRY(
            "/buildTypes/{btLocator}/vcs-root-entries",
            VcsRootEntry.class,
            VcsRootEntry.class
    ),

    BUILD_TYPE_VCS_ROOT_ENTRIES(
            "/buildTypes/{btLocator}/vcs-root-entries",
            BaseModel.class,
            VcsRootEntriesResponse.class
    ),

    BUILD_TYPES(
            "/buildTypes",
            CreateBuildTypeRequest.class,
            BuildTypeResponse.class
    ),

    PROJECT_BUILD_TYPES(
            "/projects/{projectLocator}/buildTypes",
            CreateBuildTypeRequest.class,
            BuildTypeResponse.class
    ),

    BUILD_TYPE(
            "/buildTypes/{btLocator}",
            BaseModel.class,
            BuildTypeResponse.class
    ),

    // для post
    BUILD_TYPE_STEPS(
            "/buildTypes/{btLocator}/steps",
            CreateBuildStepRequest.class,
            BuildStepResponse.class
    ),

    // для получения списка шагов
    BUILD_TYPE_STEPS_LIST(
            "/buildTypes/{btLocator}/steps",
            BaseModel.class,
            BuildStepsResponse.class
    ),

    BUILD_TYPE_STEP_PARAMETER(
            "/buildTypes/{btLocator}/steps/{stepId}/parameters/{field}",
            BaseModel.class,
            BaseModel.class
    ),

    BUILD_TYPE_SETTING(
            "/buildTypes/{btLocator}/settings/{field}",
            BaseModel.class,
            BaseModel.class
    ),

    // для получения списка триггеров
    BUILD_TYPE_TRIGGERS_LIST(
            "/buildTypes/{btLocator}/triggers",
            BaseModel.class,
            BuildTriggersResponse.class
    ),

    AGENT_REQUIREMENTS(
            "/buildTypes/{btLocator}/agent-requirements",
            AgentRequirementRequest.class,
            AgentRequirementResponse.class
    ),

    AGENTS(
            "/agents",
            BaseModel.class,
            AgentListResponse.class
    ),

    AGENT(
            "/agents/{agentLocator}",
            BaseModel.class,
            AgentResponse.class
    ),

    AGENT_AUTHORIZED_INFO(
            "/agents/{agentLocator}/authorizedInfo",
            AgentStatus.class,
            AgentStatus.class
    ),

    AGENT_ENABLED_INFO(
            "/agents/{agentLocator}/enabledInfo",
            AgentStatus.class,
            AgentStatus.class
    ),

    AGENT_COMPATIBLE_BUILD_TYPES(
            "/agents/{agentLocator}/compatibleBuildTypes",
            BaseModel.class,
            CompatibleBuildTypesResponse.class
    ),

    AGENT_POOLS(
            "/agentPools",
            AgentPoolRequest.class,
            AgentPoolResponse.class
    ),

    AGENT_POOL_LIST(
            "/agentPools",
            BaseModel.class,
            AgentPoolsResponse.class
    ),

    AGENT_POOL(
            "/agentPools/{poolLocator}",
            BaseModel.class,
            AgentPoolResponse.class
    ),

    AGENT_POOL_AGENTS(
            "/agentPools/{poolLocator}/agents",
            AgentRef.class,
            AgentResponse.class
    ),

    AGENT_POOL_PROJECTS(
            "/agentPools/{poolLocator}/projects",
            ProjectRef.class,
            ProjectResponse.class
    ),

    AGENT_POOL_PROJECT(
            "/agentPools/{poolLocator}/projects/{projectLocator}",
            BaseModel.class,
            BaseModel.class
    ),

    SERVER(
            "/server",
            BaseModel.class,
            ServerResponse.class
    ),

    HEALTH(
            "/health",
            BaseModel.class,
            BaseModel.class
    ),

    BUILD_QUEUE(
            "/buildQueue",
            BuildQueueRequest.class,
            BuildResponse.class
    ),

    BUILD_QUEUE_ITEMS(
            "/buildQueue",
            BaseModel.class,
            BuildsResponse.class
    ),

    QUEUED_BUILD(
            "/buildQueue/{queuedBuildLocator}",
            BuildCancelRequest.class,
            BuildResponse.class
    ),

    BUILD(
            "/builds/{buildLocator}",
            BaseModel.class,
            BuildResponse.class
    ),

    BUILDS(
            "/builds",
            BaseModel.class,
            BuildsResponse.class
    ),

    PROJECT_PARAMETERS(
            "/projects/{projectLocator}/parameters",
            ProjectParameterRequest.class,
            BaseModel.class
    ),

    USER_TOKENS(
            "/users/{userLocator}/tokens",
            TokenRequest.class,
            TokenResponse.class
    ),

    USER_TOKEN_DELETE(
            "/users/{userLocator}/tokens/{tokenName}",
            BaseModel.class,
            BaseModel.class
    ),

    ROLES(
            "/roles",
            BaseModel.class,
            RolesResponse.class
    );

    private final String url;
    private final Class<? extends BaseModel> requestModel;
    private final Class<? extends BaseModel> responseModel;
}
