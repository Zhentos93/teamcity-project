package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.Map;

public class UserSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserSteps.class);

    public RequestSpecification authenticatedSpec(CreateUserRequest user) {
        if (user == null) {
            throw new IllegalArgumentException("User must be created first");
        }

        LOGGER.info("[AUTH] Configuring Basic Auth for user: {}", user.getUsername());
        return RequestSpecs.basicAuth(user.getUsername(), user.getPassword());
    }

    public void checkUnauthorized(RequestSpecification spec) {
        LOGGER.info("[USR] Checking request is unauthorized (401)");
        new CrudRequester(spec, Endpoint.PROJECTS, ResponseSpecs.unauthorized()).get(Map.of());
    }

    public void performProjectAction(RequestSpecification spec, ProjectAction action,
                                     String projectId, String buildTypeId,
                                     ResponseSpecification expected) {
        LOGGER.info("[USR] Performing action {} in project {}", action, projectId);
        Map<String, String> project = Map.of("projectLocator", "id:" + projectId);

        switch (action) {
            case CREATE_BUILD_CONFIG -> new CrudRequester(spec, Endpoint.PROJECT_BUILD_TYPES, expected)
                    .post(project, RandomModelGenerator.generate(CreateBuildTypeRequest.class));
            case RUN_BUILD -> new CrudRequester(spec, Endpoint.BUILD_QUEUE, expected)
                    .post(BuildQueueRequest.builder()
                            .buildType(BuildType.builder().locator("id:" + buildTypeId).build())
                            .build());
            case UPDATE_SETTINGS -> new CrudRequester(spec, Endpoint.PROJECT_PARAMETERS, expected)
                    .post(project, RandomModelGenerator.generate(ProjectParameterRequest.class));
            case DELETE_PROJECT -> new CrudRequester(spec, Endpoint.PROJECT, expected)
                    .delete(project);
        }
    }

    public void deleteProjectIfExists(String projectId) {
        LOGGER.info("[CLEANUP] Deleting project {} if it still exists", projectId);
        new CrudRequester(RequestSpecs.systemAdminSpec(), Endpoint.PROJECT, ResponseSpecs.noContentOrNotFound())
                .delete(Map.of("projectLocator", "id:" + projectId));
    }
}