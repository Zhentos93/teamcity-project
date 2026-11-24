package teamcity.api;

import io.qameta.allure.*;
import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.models.comparison.ModelAssertions;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;
import teamcity.api.steps.BuildTypeSteps;
import teamcity.api.steps.ProjectSteps;
import teamcity.api.steps.UserSteps;

import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("TeamCity On-Premises")
@Feature("Users and access")
@Owner("Виктория")
public class UserAndAccessTest extends BaseApiTest {

    private final UserSteps userSteps = new UserSteps();

    @Test
    @Tag("P0")
    @Story("USR-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("USR-01 Создание пользователя")
    void adminCanCreateUser() {
        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);

        UserResponse created = adminSteps.createUser(request);

        UserResponse fromServer = adminSteps.getUser(request.getUsername());

        softly.assertThat(created.getId()).as("id созданного пользователя").isNotNull();
        ModelAssertions comparison = new ModelAssertions(softly);
        comparison.assertThatModels("user.created", request, created);
        comparison.assertThatModels("user.identity", created, fromServer);

    }

    @Test
    @Tag("P1")
    @Story("USR-02a")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-02a Получение пользователя по username")
    void adminCanGetUser() {
        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);

        UserResponse created = adminSteps.createUser(request);

        UserResponse fromServer = adminSteps.getUser(request.getUsername());

        ModelAssertions comparison = new ModelAssertions(softly);
        comparison.assertThatModels("user.created", request, fromServer);
        comparison.assertThatModels("user.identity", created, fromServer);
    }

    @Test
    @Tag("P1")
    @Story("USR-02c")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-02c Удаление пользователя, после удаления GET возвращает 404")
    void adminCanDeleteUser() {
        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);

        adminSteps.createUser(request);
        adminSteps.deleteUser(request);

        adminSteps.checkUserNotFound(request.getUsername());
    }

    @Test
    @Tag("P1")
    @Story("USR-02b")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-02b Изменение имени пользователя")
    void adminCanUpdateUserName() {
        UpdateUserNameRequest newName = RandomModelGenerator.generate(UpdateUserNameRequest.class);

        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);
        adminSteps.createUser(request);

        String updatedValue = adminSteps.updateUserField(request.getUsername(), UserField.NAME, newName.getName());

        UserResponse fromServer = adminSteps.getUser(request.getUsername());

        softly.assertThat(updatedValue).as("ответ PUT").isEqualTo(newName.getName());
        new ModelAssertions(softly).assertThatModels("user.name", newName, fromServer);
    }

    @Test
    @Tag("P1")
    @Story("USR-03")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-03 Негативный: дубликат username")
    void adminCannotCreateUserWithTheSameName() {
        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);

        adminSteps.createUser(request);

        ErrorResponse error = adminSteps.createUserAndExpectBadRequest(request);

        softly.assertThat(error.getErrors().get(0).getMessage())
                .as("текст ошибки при дубликате username")
                .isEqualTo("Cannot create user as user with the same username already exists");
    }

    @Test
    @Tag("P1")
    @Story("USR-04")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-04 Негативный: пустой username")
    void adminCannotCreateUserWithEmptyUsername() {
        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);

        request.setUsername("");

        ErrorResponse error = adminSteps.createUserAndExpectBadRequest(request);

        softly.assertThat(error.getErrors().get(0).getMessage())
                .as("текст ошибки при пустом username")
                .isEqualTo("Username must not be empty when creating user.");
    }

    @Test
    @Tag("P0")
    @Story("USR-13")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("USR-13 Негативный: запрос без авторизации")
    void requestWithoutAuthenticationIsRejected() {

        userSteps.checkUnauthorized(RequestSpecs.unauthenticatedSpec());
    }

    static Stream<Arguments> wrongPasswords() {
        return Stream.of(
                Arguments.of("чужой пароль", (UnaryOperator<String>) password -> "wrongPassword"),
                Arguments.of("пустой пароль", (UnaryOperator<String>) password -> ""),
                Arguments.of("пробел вместо пароля", (UnaryOperator<String>) password -> " "),
                Arguments.of("правильный пароль в верхнем регистре", (UnaryOperator<String>)
                        String::toUpperCase),
                Arguments.of("правильный пароль с пробелом в конце", (UnaryOperator<String>)
                        password -> password + " "));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("wrongPasswords")
    @Tag("P0")
    @Story("USR-14")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("USR-14 Негативный: неверный пароль")
    void requestWithWrongPasswordIsRejected(String caseName, UnaryOperator<String> makeWrongPassword) {
        CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);

        adminSteps.createUser(user);

        String wrongPassword = makeWrongPassword.apply(user.getPassword());

        userSteps.checkUnauthorized(RequestSpecs.basicAuth(user.getUsername(), wrongPassword));
    }

    @Test
    @Tag("P0")
    @Story("USR-08")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("USR-08 Назначение пользователю роли на проекте")
    void adminCanAssignRoleOnProject() {
        ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());

        ProjectResponse project = projectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));

        String scope = Locator.PROJECT.of(project.getId());

        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);
        adminSteps.createUser(request);

        adminSteps.assignRole(request, Role.PROJECT_VIEWER, scope);

        adminSteps.checkUserHasRole(request, Role.PROJECT_VIEWER, scope);
    }

    @Test
    @Tag("P1")
    @Story("USR-09")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-09 Снятие роли с пользователя")
    void adminCanRemoveRoleFromUser() {
        ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());

        ProjectResponse project = projectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));

        String scope = Locator.PROJECT.of(project.getId());

        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);

        adminSteps.createUser(request);
        adminSteps.assignRole(request, Role.PROJECT_VIEWER, scope);

        adminSteps.deleteRole(request, Role.PROJECT_VIEWER, scope);

        adminSteps.checkUserHasNoRole(request, Role.PROJECT_VIEWER, scope);
    }

    static Stream<Arguments> rolePermissions() {
        return Stream.of(
                // VIEWER: может только смотреть
                Arguments.of("viewer не может запустить билд",
                        Role.PROJECT_VIEWER, ProjectAction.RUN_BUILD, ResponseSpecs.forbidden()),
                Arguments.of("viewer не может создать конфигурацию",
                        Role.PROJECT_VIEWER, ProjectAction.CREATE_BUILD_CONFIG, ResponseSpecs.forbidden()),
                Arguments.of("viewer не может изменить настройки",
                        Role.PROJECT_VIEWER, ProjectAction.UPDATE_SETTINGS, ResponseSpecs.forbidden()),
                Arguments.of("viewer не может удалить проект",
                        Role.PROJECT_VIEWER, ProjectAction.DELETE_PROJECT, ResponseSpecs.forbidden()),

                // DEVELOPER: запускает билды, но не меняет проект
                Arguments.of("developer может запустить билд",
                        Role.PROJECT_DEVELOPER, ProjectAction.RUN_BUILD, ResponseSpecs.ok()),
                Arguments.of("developer не может создать конфигурацию",
                        Role.PROJECT_DEVELOPER, ProjectAction.CREATE_BUILD_CONFIG, ResponseSpecs.forbidden()),
                Arguments.of("developer не может изменить настройки",
                        Role.PROJECT_DEVELOPER, ProjectAction.UPDATE_SETTINGS, ResponseSpecs.forbidden()),
                Arguments.of("developer не может удалить проект",
                        Role.PROJECT_DEVELOPER, ProjectAction.DELETE_PROJECT, ResponseSpecs.forbidden()),

                // ADMIN проекта: может всё внутри проекта
                Arguments.of("admin может запустить билд",
                        Role.PROJECT_ADMIN, ProjectAction.RUN_BUILD, ResponseSpecs.ok()),
                Arguments.of("admin может создать конфигурацию",
                        Role.PROJECT_ADMIN, ProjectAction.CREATE_BUILD_CONFIG, ResponseSpecs.ok()),
                Arguments.of("admin может изменить настройки",
                        Role.PROJECT_ADMIN, ProjectAction.UPDATE_SETTINGS, ResponseSpecs.ok()),
                Arguments.of("admin может удалить проект",
                        Role.PROJECT_ADMIN, ProjectAction.DELETE_PROJECT, ResponseSpecs.noContent())
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rolePermissions")
    @Tag("P0")
    @Story("USR-15")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("USR-15 Матрица прав: роль × действие")
    void roleHasExpectedPermissions(String caseName, Role role, ProjectAction action,
                                    ResponseSpecification expected) {
        ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
        ProjectResponse project = projectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));

        String buildTypeId = new BuildTypeSteps(RequestSpecs.systemAdminSpec())
                .createBuildConfiguration(project.getId(),
                        RandomModelGenerator.generate(CreateBuildTypeRequest.class))
                .getId();

        CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);
        adminSteps.createUser(user);

        adminSteps.assignRole(user, role, Locator.PROJECT.of(project.getId()));

        // Конфигурация не должна запускаться агентом до очистки теста!
        new BuildTypeSteps(RequestSpecs.systemAdminSpec()).addAgentRequirementWithUnavailableName(buildTypeId);

        userSteps.performProjectAction(
                RequestSpecs.basicAuth(user.getUsername(), user.getPassword()),
                action, project.getId(), buildTypeId, expected);
    }

    @Test
    @Tag("P1")
    @Story("USR-16")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-16 Пользователь с ролью в проекте A не видит проект B")
    void userWithRoleInProjectACannotAccessProjectB() {
        ProjectSteps adminProjectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
        ProjectResponse projectA = adminProjectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));
        ProjectResponse projectB = adminProjectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));

        CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);
        adminSteps.createUser(user);

        adminSteps.assignRole(user, Role.PROJECT_VIEWER, Locator.PROJECT.of(projectA.getId()));

        ProjectSteps userProjectSteps = new ProjectSteps(
                RequestSpecs.basicAuth(user.getUsername(), user.getPassword()));
        ProjectResponse accessibleProject = userProjectSteps.getById(projectA.getId());
        new ModelAssertions(softly).assertThatModels("project.accessible", projectA, accessibleProject);
        userProjectSteps.checkProjectForbidden(projectB.getId());
    }

    @Test
    @Tag("P1")
    @Story("USR-11")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-11 Создание токена доступа для пользователя")
    void adminCanCreateTokenForUser() {
        CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);
        adminSteps.createUser(user);

        TokenRequest tokenRequest = RandomModelGenerator.generate(TokenRequest.class);

        TokenResponse token = userSteps.createToken(user, tokenRequest);

        new ModelAssertions(softly).assertThatModels("token.created", tokenRequest, token);
        softly.assertThat(token.getValue()).as("значение токена").isNotBlank();
        softly.assertThat(token.getCreationTime()).as("время создания").isNotNull();
    }

    @Test
    @Tag("P1")
    @Story("USR-12")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-12 Запрос с токеном работает, после удаления токена — 401")
    void requestWithDeletedTokenIsRejected() {
        CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);
        adminSteps.createUser(user);

        TokenRequest tokenRequest = RandomModelGenerator.generate(TokenRequest.class);
        TokenResponse token = userSteps.createToken(user, tokenRequest);

        RequestSpecification tokenSpec = RequestSpecs.tokenAuth(token.getValue());

        userSteps.checkAuthorized(tokenSpec);

        userSteps.deleteToken(user, tokenRequest.getName());

        userSteps.checkUnauthorized(tokenSpec);
    }

    @Test
    @Tag("P2")
    @Story("USR-07")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("USR-07 Список ролей содержит проектные роли")
    void rolesListContainsProjectRoles() {
        RolesResponse roles = adminSteps.getRoles();

        List<String> roleIds = roles.getRole().stream()
                .map(RoleResponse::getId)
                .toList();

        assertThat(roleIds).as("id ролей").contains(
                Role.PROJECT_ADMIN.name(),
                Role.PROJECT_DEVELOPER.name(),
                Role.PROJECT_VIEWER.name());
    }
}
