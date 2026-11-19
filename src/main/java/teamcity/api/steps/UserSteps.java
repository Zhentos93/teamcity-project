package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.models.CreateUserRequest;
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
        new CrudRequester(spec, Endpoint.PROJECTS, ResponseSpecs.unauthorized())
                .get(Map.of());
    }
}