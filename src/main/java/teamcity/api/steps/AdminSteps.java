package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.models.Role;
import teamcity.api.models.RolesResponse;
import teamcity.api.models.UserResponse;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;
import teamcity.api.storage.TestDataStorage;

import java.util.Map;

public class AdminSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(AdminSteps.class);
    private static final String ROOT_SCOPE = "p:_Root";

    private final RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();

    public CreateUserRequest createProjectAdministrator() {
        return createUserWithRole(Role.PROJECT_ADMIN, ROOT_SCOPE);
    }

    public CreateUserRequest createUserWithRole(Role role, String scope) {
        CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);

        // ручной откат не нужен: createUser() уже записал пользователя в TestDataStorage,
        // поэтому он удалится после теста, даже если assignRole упадёт
        createUser(user);
        assignRole(user, role, scope);

        LOGGER.info("[SETUP] User {} is ready with role {} in {}", user.getUsername(), role, scope);
        return user;
    }

    public void assignRole(CreateUserRequest user, Role role, String scope) {
        LOGGER.info("[SETUP] Assigning role {} with scope {} to user {}", role, scope, user.getUsername());
        new CrudRequester(adminSpecification, Endpoint.USER_ROLE, ResponseSpecs.okJson())
                .putWithoutBody(Map.of(
                        "userLocator", usernameLocator(user.getUsername()),
                        "roleId", role.name(),
                        "scope", scope));
    }

    public UserResponse createUser(CreateUserRequest user) {
        LOGGER.info("[USR] Creating user: {}", user.getUsername());
        UserResponse response = new ValidatedCrudRequester<UserResponse>(
                adminSpecification, Endpoint.USERS, ResponseSpecs.okJson())
                .post(user);
        // пользователя удалит системный админ после теста
        TestDataStorage.registerDeletion(
                "user " + user.getUsername(),
                Endpoint.USER,
                Map.of("userLocator", usernameLocator(user.getUsername()))
        );
        return response;
    }

    public UserResponse getUser(String username) {
        LOGGER.info("[USR] Getting user: {}", username);
        return new ValidatedCrudRequester<UserResponse>(
                adminSpecification, Endpoint.USER, ResponseSpecs.okJson())
                .get(Map.of("userLocator", usernameLocator(username)));
    }

    public void deleteUser(CreateUserRequest user) {
        if (user == null || user.getUsername() == null) {
            return;
        }

        LOGGER.info("[CLEANUP] Deleting temporary user: {}", user.getUsername());
        new CrudRequester(adminSpecification, Endpoint.USER, ResponseSpecs.noContent())
                .delete(Map.of("userLocator", usernameLocator(user.getUsername())));

        LOGGER.info("[CLEANUP] Temporary user deleted: {}", user.getUsername());
    }

    public String updateUserField(String username, String field, String value) {
        LOGGER.info("[USR] Updating user {}: {} = '{}'", username, field, value);
        return new CrudRequester(adminSpecification, Endpoint.USER_FIELD, ResponseSpecs.ok())
                .putText(Map.of("userLocator", usernameLocator(username), "field", field), value)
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

    public String createUserAndExpectBadRequest(CreateUserRequest user) {
        LOGGER.info("[USR] Creating user, expecting 400: {}", user.getUsername());
        return new CrudRequester(adminSpecification, Endpoint.USERS, ResponseSpecs.badRequest())
                .post(user)
                .extract()
                .jsonPath()
                .getString("errors[0].message");
    }

    public void checkUserHasRole(CreateUserRequest user, Role role, String scope) {
        LOGGER.info("[USR] Checking user {} has role {} in {}", user.getUsername(), role, scope);
        new CrudRequester(adminSpecification, Endpoint.USER_ROLE, ResponseSpecs.ok())
                .get(Map.of(
                        "userLocator", usernameLocator(user.getUsername()),
                        "roleId", role.name(),
                        "scope", scope));
    }

    public void checkUserHasNoRole(CreateUserRequest user, Role role, String scope) {
        LOGGER.info("[USR] Checking user {} has no role {} in {}", user.getUsername(), role, scope);
        new CrudRequester(adminSpecification, Endpoint.USER_ROLE, ResponseSpecs.notFound())
                .get(Map.of(
                        "userLocator", usernameLocator(user.getUsername()),
                        "roleId", role.name(),
                        "scope", scope));
    }

    public void deleteRole(CreateUserRequest user, Role role, String scope) {
        LOGGER.info("[USR] Removing role {} in {} from user {}", role, scope, user.getUsername());
        new CrudRequester(adminSpecification, Endpoint.USER_ROLE, ResponseSpecs.noContent())
                .delete(Map.of(
                        "userLocator", usernameLocator(user.getUsername()),
                        "roleId", role.name(),
                        "scope", scope));
    }

    public RolesResponse getRoles() {
        LOGGER.info("[USR] Getting list of roles");
        return new ValidatedCrudRequester<RolesResponse>(adminSpecification, Endpoint.ROLES, ResponseSpecs.okJson())
                .get(Map.of());
    }
}
