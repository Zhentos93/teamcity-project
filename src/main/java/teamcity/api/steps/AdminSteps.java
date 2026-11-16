package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.Map;

public class AdminSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(AdminSteps.class);
    private static final String PROJECT_ADMIN_ROLE = "PROJECT_ADMIN";
    private static final String ROOT_SCOPE = "p:_Root";

    private final RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();

    public CreateUserRequest createProjectAdministrator() {
        CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);
        boolean userCreated = false;

        try {
            LOGGER.info("[SETUP] Creating temporary user: {}", user.getUsername());
            new CrudRequester(adminSpecification, Endpoint.USERS, ResponseSpecs.okJson())
                    .post(user);
            userCreated = true;
            LOGGER.info("[SETUP] User created: {}", user.getUsername());

            LOGGER.info(
                    "[SETUP] Assigning role {} with scope {} to user {}",
                    PROJECT_ADMIN_ROLE,
                    ROOT_SCOPE,
                    user.getUsername());
            new CrudRequester(adminSpecification, Endpoint.USER_ROLE, ResponseSpecs.okJson())
                    .putWithoutBody(Map.of(
                            "userLocator", usernameLocator(user.getUsername()),
                            "roleId", PROJECT_ADMIN_ROLE,
                            "scope", ROOT_SCOPE));
            LOGGER.info("[SETUP] Project Administrator is ready: {}", user.getUsername());

            return user;
        } catch (RuntimeException setupFailure) {
            LOGGER.error(
                    "[SETUP] Failed to prepare Project Administrator: {}",
                    user.getUsername(),
                    setupFailure);
            if (userCreated) {
                try {
                    deleteUser(user);
                } catch (RuntimeException cleanupFailure) {
                    setupFailure.addSuppressed(cleanupFailure);
                }
            }
            throw setupFailure;
        }
    }

    public void deleteUser(CreateUserRequest user) {
        if (user == null || user.getUsername() == null) {
            return;
        }

        LOGGER.info("[CLEANUP] Deleting temporary user: {}", user.getUsername());
        new CrudRequester(adminSpecification, Endpoint.USER, ResponseSpecs.noContent())
                .delete(Map.of(
                        "userLocator", usernameLocator(user.getUsername())));
        LOGGER.info("[CLEANUP] Temporary user deleted: {}", user.getUsername());
    }

    private String usernameLocator(String username) {
        return "username:" + username;
    }
}
