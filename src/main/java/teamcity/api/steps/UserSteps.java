package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.models.ProjectAction;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import static io.restassured.RestAssured.given;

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
        switch (action) {
            case CREATE_BUILD_CONFIG -> given().spec(spec)
                    .body(Map.of("name", "Usr15Cfg2", "project", Map.of("id", projectId)))
                    .post("/buildTypes")
                    .then().spec(expected);
            case RUN_BUILD -> given().spec(spec)
                    .body(Map.of("buildType", Map.of("id", buildTypeId)))
                    .post("/buildQueue")
                    .then().spec(expected);
            case UPDATE_SETTINGS -> given().spec(spec)
                    .body(Map.of("name", "usr15.param", "value", "changed"))
                    .post("/projects/id:" + projectId + "/parameters")
                    .then().spec(expected);
            case DELETE_PROJECT -> given().spec(spec)
                    .delete("/projects/id:" + projectId)
                    .then().spec(expected);
        }
    }

    public String createBuildConfigAsAdmin(String projectId) {
        LOGGER.info("[SETUP] Creating build config in project {}", projectId);
        return given().spec(RequestSpecs.systemAdminSpec())
                .body(Map.of("name", "Usr15Cfg", "project", Map.of("id", projectId)))
                .post("/buildTypes")
                .then().spec(ResponseSpecs.ok())
                .extract().path("id");
    }

    public void deleteProjectIfExists(String projectId) {
        LOGGER.info("[CLEANUP] Deleting project {} if it still exists", projectId);
        given().spec(RequestSpecs.systemAdminSpec())
                .delete("/projects/id:" + projectId);
    }
}