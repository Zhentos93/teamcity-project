package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.models.UserResponse;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.Map;

public class AdminSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(AdminSteps.class);
    private static final String PROJECT_ADMIN_ROLE = "PROJECT_ADMIN";
    private static final String PROJECT_VIEWER_ROLE = "PROJECT_VIEWER";
    private static final String ROOT_SCOPE = "p:_Root";

    private final RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();

    public CreateUserRequest createProjectAdministrator() {
        return createUserWithRole(PROJECT_ADMIN_ROLE, ROOT_SCOPE);
    }

    public CreateUserRequest createProjectViewer() {
        return createUserWithRole(PROJECT_VIEWER_ROLE, ROOT_SCOPE);
    }

    public CreateUserRequest createUserWithRole(String roleId, String scope) {
        CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);
        boolean userCreated = false;

        try {
            LOGGER.info("[SETUP] Creating temporary user: {}", user.getUsername());
            new CrudRequester(adminSpecification, Endpoint.USERS, ResponseSpecs.okJson())
                    .post(user);
            userCreated = true;
            LOGGER.info("[SETUP] User created: {}", user.getUsername());

            assignRole(user, roleId, scope);
            LOGGER.info("[SETUP] User {} is ready with role {} in {}", user.getUsername(), roleId, scope);

            return user;
        } catch (RuntimeException setupFailure) {
            LOGGER.error(
                    "[SETUP] Failed to prepare user {} with role {}",
                    user.getUsername(),
                    roleId,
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

    public void assignRole(CreateUserRequest user, String roleId, String scope) {
        LOGGER.info("[SETUP] Assigning role {} with scope {} to user {}", roleId, scope, user.getUsername());
        new CrudRequester(adminSpecification, Endpoint.USER_ROLE, ResponseSpecs.okJson())
                .putWithoutBody(Map.of(
                        "userLocator", usernameLocator(user.getUsername()),
                        "roleId", roleId,
                        "scope", scope));
    }

    public UserResponse createUser(CreateUserRequest user) {
        LOGGER.info("[USR] Creating user: {}", user.getUsername());
        return new ValidatedCrudRequester<UserResponse>(adminSpecification,
                Endpoint.USERS, ResponseSpecs.okJson())
                .post(user);
    }

    public UserResponse getUser(String username) {
        LOGGER.info("[USR] Getting user: {}", username);
        return new ValidatedCrudRequester<UserResponse>(adminSpecification,
                Endpoint.USER, ResponseSpecs.okJson())
                .get(Map.of("userLocator", usernameLocator(username)));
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

    public String updateUserField(String username, String field, String value) {
        LOGGER.info("[USR] Updating user {}: {} = '{}'", username, field, value);
        return new CrudRequester(adminSpecification, Endpoint.USER_FIELD, ResponseSpecs.ok())
                .putText(Map.of(
                        "userLocator", usernameLocator(username),
                        "field", field), value)
                .extract()
                .asString();
    }

    public void checkUserNotFound(String username) {
        LOGGER.info("[USR] Checking user is not found: {}", username);
        new CrudRequester(adminSpecification, Endpoint.USER, ResponseSpecs.notFound())
                .get(Map.of("userLocator", usernameLocator(username)));
    }

    private String usernameLocator(String username) {
        return "username:" + username;
    }
}
