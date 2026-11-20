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
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;
import teamcity.api.steps.BuildTypeSteps;
import teamcity.api.steps.ProjectSteps;
import teamcity.api.steps.UserSteps;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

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
        softly.assertThat(created.getUsername()).as("username в ответе").isEqualTo(request.getUsername());
        softly.assertThat(fromServer.getId()).as("пользователь найден по username").isEqualTo(created.getId());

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

        softly.assertThat(fromServer.getUsername()).as("username из GET").isEqualTo(request.getUsername());
        softly.assertThat(fromServer.getId()).as("id из GET совпадает с созданным").isEqualTo(created.getId());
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
        String newName = RandomModelGenerator.generate(UpdateUserNameRequest.class).getName();

        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);
        adminSteps.createUser(request);

        String updatedValue = adminSteps.updateUserField(request.getUsername(), "name", newName);

        UserResponse fromServer = adminSteps.getUser(request.getUsername());

        softly.assertThat(updatedValue).as("ответ PUT").isEqualTo(newName);
        softly.assertThat(fromServer.getName()).as("name после изменения").isEqualTo(newName);
    }

    @Test
    @Tag("P1")
    @Story("USR-03")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-03 Негативный: дубликат username")
    void adminCannotCreateUserWithTheSameName() {
        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);

        adminSteps.createUser(request);

        String errorMessage = adminSteps.createUserAndExpectBadRequest(request);

        softly.assertThat(errorMessage)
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

        String errorMessage = adminSteps.createUserAndExpectBadRequest(request);

        softly.assertThat(errorMessage)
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
        try {
            String scope = "p:" + project.getId();
            CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);
            adminSteps.createUser(request);

            adminSteps.assignRole(request, Role.PROJECT_VIEWER, scope);

            adminSteps.checkUserHasRole(request, Role.PROJECT_VIEWER, scope);
        } finally {
            projectSteps.delete(project.getId());
        }
    }

    @Test
    @Tag("P1")
    @Story("USR-09")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-09 Снятие роли с пользователя")
    void adminCanRemoveRoleFromUser() {
        ProjectSteps projectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
        ProjectResponse project = projectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));
        try {
            String scope = "p:" + project.getId();
            CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);
            adminSteps.createUser(request);
            adminSteps.assignRole(request, Role.PROJECT_VIEWER, scope);

            adminSteps.deleteRole(request, Role.PROJECT_VIEWER, scope);

            adminSteps.checkUserHasNoRole(request, Role.PROJECT_VIEWER, scope);
        } finally {
            projectSteps.delete(project.getId());
        }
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
        try {
            String buildTypeId = new BuildTypeSteps(RequestSpecs.systemAdminSpec())
                    .createBuildConfiguration(project.getId(),
                            RandomModelGenerator.generate(CreateBuildTypeRequest.class))
                    .getId();

            CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);

            adminSteps.createUser(user);

            adminSteps.assignRole(user, role, "p:" + project.getId());

            userSteps.performProjectAction(
                    RequestSpecs.basicAuth(user.getUsername(), user.getPassword()),
                    action, project.getId(), buildTypeId, expected);
        } finally {
            userSteps.deleteProjectIfExists(project.getId());
        }
    }

    @Test
    @Tag("P1")
    @Story("USR-16")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-16 Пользователь с ролью в проекте A не видит проект B")
    void userWithRoleInProjectACannotAccessProjectB() {
        ProjectSteps adminProjectSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
        ProjectResponse projectA = adminProjectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));
        try {
            ProjectResponse projectB = adminProjectSteps.create(RandomModelGenerator.generate(CreateProjectRequest.class));
            try {
                CreateUserRequest user = RandomModelGenerator.generate(CreateUserRequest.class);
                adminSteps.createUser(user);
                adminSteps.assignRole(user, Role.PROJECT_VIEWER, "p:" + projectA.getId());
                ProjectSteps userProjectSteps = new ProjectSteps(
                        RequestSpecs.basicAuth(user.getUsername(), user.getPassword()));
                userProjectSteps.getById(projectA.getId());
                userProjectSteps.checkProjectForbidden(projectB.getId());
            } finally {
                adminProjectSteps.delete(projectB.getId());
            }
        } finally {
            adminProjectSteps.delete(projectA.getId());
        }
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

        softly.assertThat(token.getName()).as("имя токена в ответе").isEqualTo(tokenRequest.getName());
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
