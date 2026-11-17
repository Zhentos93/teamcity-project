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

    AGENT(
            "/agents/{agentLocator}",
            BaseModel.class,
            AgentResponse.class),

    AGENT_AUTHORIZED_INFO(
            "/agents/{agentLocator}/authorizedInfo",
            AgentStatus.class,
            AgentStatus.class);

    private final String url;
    private final Class<? extends BaseModel> requestModel;
    private final Class<? extends BaseModel> responseModel;
}
