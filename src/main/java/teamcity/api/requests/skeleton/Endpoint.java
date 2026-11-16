package teamcity.api.requests.skeleton;

import lombok.AllArgsConstructor;
import lombok.Getter;
import teamcity.api.models.BaseModel;
import teamcity.api.models.CreateProjectRequest;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.models.ProjectResponse;

@Getter
@AllArgsConstructor
public enum Endpoint {
    USERS(
            "/users",
            CreateUserRequest.class,
            BaseModel.class),

    USER(
            "/users/{userLocator}",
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
            ProjectResponse.class);

    private final String url;
    private final Class<? extends BaseModel> requestModel;
    private final Class<? extends BaseModel> responseModel;
}
