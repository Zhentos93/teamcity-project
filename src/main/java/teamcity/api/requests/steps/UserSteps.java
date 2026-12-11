package teamcity.api.requests.steps;

import io.qameta.allure.Allure;
import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;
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

public class UserSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserSteps.class);
    public static final String SESSION_COOKIE = "TCSESSIONID";

    // Id сессии (cookie TCSESSIONID), которую TeamCity создаёт на запрос текущего пользователя.
    // Нужен CrudRequester, а не ValidatedCrudRequester: cookie лежит в ответе, а не в его теле-модели.
    public String getSessionId(RequestSpecification spec) {
        return Allure.step("Получить сессию текущего пользователя", () -> {
            return new CrudRequester(spec, Endpoint.CURRENT_USER, ResponseSpecs.okJson())
                    .get(Map.of())
                    .extract()
                    .cookie(SESSION_COOKIE);
        });
    }

    public RequestSpecification authenticatedSpec(CreateUserRequest user) {
        if (user == null) {
            throw new IllegalArgumentException("User must be created first");
        }
        LOGGER.info("[AUTH] Configuring Basic Auth for user: {}", user.getUsername());
        return RequestSpecs.basicAuth(user.getUsername(), user.getPassword());
    }

    public void checkUnauthorized(RequestSpecification spec) {
        Allure.step("Проверить отказ в доступе без авторизации", () -> {
            LOGGER.info("[USR] Checking request is unauthorized (401)");
            new CrudRequester(spec, Endpoint.PROJECTS, ResponseSpecs.unauthorized()).get(Map.of());
        });
    }

    public void performProjectAction(
            RequestSpecification spec, ProjectAction action,
            String projectId, String buildTypeId,
            ResponseSpecification expected
    ) {
        Allure.step("Выполнить действие " + action + " в проекте " + projectId, () -> {
            LOGGER.info("[USR] Performing action {} in project {}", action, projectId);
            Map<String, String> project = Map.of(PathParam.PROJECT_LOCATOR.getValue(), Locator.ID.of(projectId));
            switch (action) {
                case CREATE_BUILD_CONFIG -> new CrudRequester(spec, Endpoint.PROJECT_BUILD_TYPES, expected)
                        .post(project, RandomModelGenerator.generate(CreateBuildTypeRequest.class));
                case RUN_BUILD -> new BuildQueueSteps(spec).queueBuild(buildTypeId, expected);
                case UPDATE_SETTINGS -> new CrudRequester(spec, Endpoint.PROJECT_PARAMETERS, expected)
                        .post(project, RandomModelGenerator.generate(ProjectParameterRequest.class));
                case DELETE_PROJECT -> new CrudRequester(spec, Endpoint.PROJECT, expected)
                        .delete(project);
            }
        });
    }

    public TokenResponse createToken(CreateUserRequest user, TokenRequest token) {
        return Allure.step("Создать токен " + token.getName() + " для пользователя " + user.getUsername(), () -> {
            LOGGER.info("[USR] User {} creates token {}", user.getUsername(), token.getName());
            return new ValidatedCrudRequester<TokenResponse>(
                    authenticatedSpec(user), Endpoint.USER_TOKENS, ResponseSpecs.okJson())
                    .post(Map.of(PathParam.USER_LOCATOR.getValue(), Locator.USERNAME.of(user.getUsername())), token);
        });
    }

    public void deleteToken(CreateUserRequest user, String tokenName) {
        Allure.step("Удалить токен " + tokenName + " пользователя " + user.getUsername(), () -> {
            LOGGER.info("[USR] User {} deletes token {}", user.getUsername(), tokenName);
            new CrudRequester(authenticatedSpec(user), Endpoint.USER_TOKEN_DELETE, ResponseSpecs.noContent())
                    .delete(Map.of(
                            PathParam.USER_LOCATOR.getValue(), Locator.USERNAME.of(user.getUsername()),
                            PathParam.TOKEN_NAME.getValue(), tokenName
                    ));
        });
    }

    public void checkAuthorized(RequestSpecification spec) {
        Allure.step("Проверить доступ авторизованного пользователя", () -> {
            LOGGER.info("[USR] Checking request is authorized (200)");
            new CrudRequester(spec, Endpoint.PROJECTS, ResponseSpecs.okJson()).get(Map.of());
        });
    }
}
