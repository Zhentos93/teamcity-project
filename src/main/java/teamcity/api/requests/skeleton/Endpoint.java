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
            UserResponse.class),

    USER(
            "/users/{userLocator}",
            BaseModel.class,
            UserResponse.class),

    USER_FIELD(
            "/users/{userLocator}/{field}",
            BaseModel.class,
            BaseModel.class),

    USER_ROLE(
            "/users/{userLocator}/roles/{roleId}/{scope}",
            BaseModel.class,
            BaseModel.class),

    PROJECTS(
            "/projects",
            CreateProjectRequest.class,
            ProjectResponse.class),

    PROJECT(
            "/projects/{projectLocator}",
            BaseModel.class,
            ProjectResponse.class),

    BUILD_TYPES(
        "/buildTypes",
        CreateBuildTypeRequest.class,
        BuildTypeResponse.class),

    PROJECT_BUILD_TYPES(
        "/projects/{projectLocator}/buildTypes",
        CreateBuildTypeRequest .class,
        BuildTypeResponse.class),

    BUILD_TYPE(
            "/buildTypes/{btLocator}",
            BaseModel.class,
            BuildTypeResponse.class),

    // для post
    BUILD_TYPE_STEPS(
            "/buildTypes/{buildTypeLocator}/steps",
            CreateBuildStepRequest.class,
            BuildStepResponse.class),

    AGENT_REQUIREMENTS(
        "/buildTypes/{btLocator}/agent-requirements",
        AgentRequirementRequest.class,
        AgentRequirementResponse.class);

    private final String url;
    private final Class<? extends BaseModel> requestModel;
    private final Class<? extends BaseModel> responseModel;
}
