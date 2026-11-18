package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.models.Role;
import teamcity.api.models.UserResponse;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.Map;

public class AdminSteps {
    private static final String ROOT_SCOPE = "p:_Root";

    private final RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();

    public CreateUserRequest createProjectAdministrator() {
        return createUserWithRole(Role.PROJECT_ADMIN, ROOT_SCOPE);
    }

    public CreateUserRequest createUserWithRole(Role role, String scope) {
        CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);
        boolean userCreated = false;

        try {
            new CrudRequester(adminSpecification, Endpoint.USERS, ResponseSpecs.okJson())
                    .post(user);
            userCreated = true;

            assignRole(user, role, scope);

            return user;
        } catch (RuntimeException setupFailure) {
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

    public void assignRole(CreateUserRequest user, Role role, String scope) {
        new CrudRequester(adminSpecification, Endpoint.USER_ROLE, ResponseSpecs.okJson())
                .putWithoutBody(Map.of(
                        "userLocator", usernameLocator(user.getUsername()),
                        "roleId", role.name(),
                        "scope", scope));
    }

    public UserResponse createUser(CreateUserRequest user) {
        return new ValidatedCrudRequester<UserResponse>(adminSpecification,
                Endpoint.USERS, ResponseSpecs.okJson())
                .post(user);
    }

    public UserResponse getUser(String username) {
        return new ValidatedCrudRequester<UserResponse>(adminSpecification,
                Endpoint.USER, ResponseSpecs.okJson())
                .get(Map.of("userLocator", usernameLocator(username)));
    }

    public void deleteUser(CreateUserRequest user) {
        if (user == null || user.getUsername() == null) {
            return;
        }

        new CrudRequester(adminSpecification, Endpoint.USER, ResponseSpecs.noContent())
                .delete(Map.of(
                        "userLocator", usernameLocator(user.getUsername())));
    }

    public String updateUserField(String username, String field, String value) {
        return new CrudRequester(adminSpecification, Endpoint.USER_FIELD, ResponseSpecs.ok())
                .putText(Map.of(
                        "userLocator", usernameLocator(username),
                        "field", field), value)
                .extract()
                .asString();
    }

    public void checkUserNotFound(String username) {
        new CrudRequester(adminSpecification, Endpoint.USER, ResponseSpecs.notFound())
                .get(Map.of("userLocator", usernameLocator(username)));
    }

    private String usernameLocator(String username) {
        return "username:" + username;
    }
}
