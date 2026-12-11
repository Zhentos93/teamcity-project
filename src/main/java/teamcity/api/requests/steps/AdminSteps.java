package teamcity.api.requests.steps;

import common.storage.CleanupResource;
import common.storage.TestDataStorage;
import io.qameta.allure.Allure;
import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.PathParam;
import teamcity.api.requests.skeleton.requesters.CrudRequester;
import teamcity.api.requests.skeleton.requesters.ValidatedCrudRequester;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.Map;

public class AdminSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(AdminSteps.class);
    private static final String ROOT_SCOPE = Locator.PROJECT.of(ProjectIds.ROOT_PROJECT_ID);

    private final RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();

    public CreateUserRequest createProjectAdministrator() {
        return createUserWithRole(Role.PROJECT_ADMIN, ROOT_SCOPE);
    }

    public CreateUserRequest createUserWithRole(Role role, String scope) {
        return Allure.step("Подготовить пользователя с ролью " + role + " в области " + scope, () -> {
            CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);
            // ручной откат не нужен: createUser() уже записал пользователя в TestDataStorage,
            // поэтому он удалится после теста, даже если assignRole упадёт
            createUser(user);
            assignRole(user, role, scope);
            LOGGER.info("[SETUP] User {} is ready with role {} in {}", user.getUsername(), role, scope);
            return user;
        });
    }

    public void assignRole(CreateUserRequest user, Role role, String scope) {
        Allure.step("Назначить пользователю " + user.getUsername() + " роль " + role + " в области " + scope, () -> {
            LOGGER.info("[SETUP] Assigning role {} with scope {} to user {}", role, scope, user.getUsername());
            new CrudRequester(adminSpecification, Endpoint.USER_ROLE, ResponseSpecs.okJson())
                    .putWithoutBody(Map.of(
                            PathParam.USER_LOCATOR.getValue(), Locator.USERNAME.of(user.getUsername()),
                            PathParam.ROLE_ID.getValue(), role.name(),
                            PathParam.SCOPE.getValue(), scope
                    ));
        });
    }

    public UserResponse createUser(CreateUserRequest user) {
        return Allure.step("Создать пользователя " + user.getUsername(), () -> {
            LOGGER.info("[USR] Creating user: {}", user.getUsername());
            UserResponse response = new ValidatedCrudRequester<UserResponse>(
                    adminSpecification, Endpoint.USERS, ResponseSpecs.okJson())
                    .post(user);
            // пользователя удалит системный админ после теста
            TestDataStorage.registerDeletion(
                    "user " + user.getUsername(),
                    Endpoint.USER,
                    Map.of(PathParam.USER_LOCATOR.getValue(), Locator.USERNAME.of(user.getUsername()))
            );
            return response;
        });
    }

    public UserResponse getUser(String username) {
        return Allure.step("Получить пользователя " + username, () -> {
            LOGGER.info("[USR] Getting user: {}", username);
            return new ValidatedCrudRequester<UserResponse>(
                    adminSpecification, Endpoint.USER, ResponseSpecs.okJson())
                    .get(Map.of(PathParam.USER_LOCATOR.getValue(), Locator.USERNAME.of(username)));
        });
    }

    public void deleteUser(CreateUserRequest user) {
        if (user == null || user.getUsername() == null) {
            return;
        }
        Allure.step("Удалить пользователя " + user.getUsername(), () -> {
            LOGGER.info("[CLEANUP] Deleting temporary user: {}", user.getUsername());
            new CrudRequester(adminSpecification, Endpoint.USER, ResponseSpecs.noContent())
                    .delete(Map.of(PathParam.USER_LOCATOR.getValue(), Locator.USERNAME.of(user.getUsername())));
            LOGGER.info("[CLEANUP] Temporary user deleted: {}", user.getUsername());
        });
    }

    public String updateUserField(String username, UserField field, String value) {
        return Allure.step("Изменить поле " + field.getValue() + " пользователя " + username, () -> {
            LOGGER.info("[USR] Updating user {}: {} = '{}'", username, field.getValue(), value);
            return new CrudRequester(adminSpecification, Endpoint.USER_FIELD, ResponseSpecs.ok())
                    .putText(
                            Map.of(
                                    PathParam.USER_LOCATOR.getValue(), Locator.USERNAME.of(username),
                                    PathParam.FIELD.getValue(), field.getValue()
                            ), value
                    )
                    .extract()
                    .asString();
        });
    }

    public void checkUserNotFound(String username) {
        Allure.step("Проверить отсутствие пользователя " + username, () -> {
            LOGGER.info("[USR] Checking user is not found: {}", username);
            new CrudRequester(adminSpecification, Endpoint.USER, ResponseSpecs.notFound())
                    .get(Map.of(PathParam.USER_LOCATOR.getValue(), Locator.USERNAME.of(username)));
        });
    }

    public ErrorResponse createUserAndExpectBadRequest(CreateUserRequest user) {
        return Allure.step("Проверить отклонение создания пользователя с некорректными данными", () -> {
            LOGGER.info("[USR] Creating user, expecting 400: {}", user.getUsername());
            return new CrudRequester(adminSpecification, Endpoint.USERS, ResponseSpecs.badRequest())
                    .post(user)
                    .extract()
                    .as(ErrorResponse.class);
        });
    }

    public void checkUserHasRole(CreateUserRequest user, Role role, String scope) {
        Allure.step("Проверить роль " + role + " пользователя " + user.getUsername() + " в области " + scope, () -> {
            LOGGER.info("[USR] Checking user {} has role {} in {}", user.getUsername(), role, scope);
            new CrudRequester(adminSpecification, Endpoint.USER_ROLE, ResponseSpecs.ok())
                    .get(Map.of(
                            PathParam.USER_LOCATOR.getValue(), Locator.USERNAME.of(user.getUsername()),
                            PathParam.ROLE_ID.getValue(), role.name(),
                            PathParam.SCOPE.getValue(), scope
                    ));
        });
    }

    public void checkUserHasNoRole(CreateUserRequest user, Role role, String scope) {
        Allure.step("Проверить отсутствие роли " + role + " у пользователя " + user.getUsername()
                + " в области " + scope, () -> {
            LOGGER.info("[USR] Checking user {} has no role {} in {}", user.getUsername(), role, scope);
            new CrudRequester(adminSpecification, Endpoint.USER_ROLE, ResponseSpecs.notFound())
                    .get(Map.of(
                            PathParam.USER_LOCATOR.getValue(), Locator.USERNAME.of(user.getUsername()),
                            PathParam.ROLE_ID.getValue(), role.name(),
                            PathParam.SCOPE.getValue(), scope
                    ));
        });
    }

    public void deleteRole(CreateUserRequest user, Role role, String scope) {
        Allure.step("Удалить роль " + role + " пользователя " + user.getUsername() + " в области " + scope, () -> {
            LOGGER.info("[USR] Removing role {} in {} from user {}", role, scope, user.getUsername());
            new CrudRequester(adminSpecification, Endpoint.USER_ROLE, ResponseSpecs.noContent())
                    .delete(Map.of(
                            PathParam.USER_LOCATOR.getValue(), Locator.USERNAME.of(user.getUsername()),
                            PathParam.ROLE_ID.getValue(), role.name(),
                            PathParam.SCOPE.getValue(), scope
                    ));
        });
    }

    public RolesResponse getRoles() {
        return Allure.step("Получить список ролей", () -> {
            LOGGER.info("[USR] Getting list of roles");
            return new ValidatedCrudRequester<RolesResponse>(adminSpecification, Endpoint.ROLES, ResponseSpecs.okJson())
                    .get(Map.of());
        });
    }

    public void registerUserForCleanup(CreateUserRequest user) {
        LOGGER.info("[CLEANUP] Registering user for deletion: {}", user.getUsername());
        TestDataStorage.registerDeletion(
                CleanupResource.USER.describe(user.getUsername()),
                Endpoint.USER,
                Map.of(PathParam.USER_LOCATOR.getValue(), Locator.USERNAME.of(user.getUsername()))
        );
    }
}
