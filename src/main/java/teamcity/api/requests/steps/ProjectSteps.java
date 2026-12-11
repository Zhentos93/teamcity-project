package teamcity.api.requests.steps;

import common.storage.TestDataStorage;
import io.qameta.allure.Allure;
import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.models.CreateProjectRequest;
import teamcity.api.models.Locator;
import teamcity.api.models.ProjectResponse;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.PathParam;
import teamcity.api.requests.skeleton.requesters.CrudRequester;
import teamcity.api.requests.skeleton.requesters.ValidatedCrudRequester;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.Map;

public class ProjectSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProjectSteps.class);
    private final RequestSpecification userSpecification;

    public ProjectSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    public ProjectResponse create(CreateProjectRequest project) {
        return Allure.step("Создать проект " + project.getName(), () -> {
            LOGGER.info("[PRJ] Creating project: {}", project.getName());
            ProjectResponse createdProject = new ValidatedCrudRequester<ProjectResponse>(
                    userSpecification, Endpoint.PROJECTS, ResponseSpecs.okJson())
                    .post(project);

            // проект удалит системный админ после теста (вместе с его билд конфигурациями)
            TestDataStorage.registerDeletion(
                    "project " + createdProject.getId(), Endpoint.PROJECT, projectLocator(createdProject.getId()));

            LOGGER.info("[PRJ] Project created: name='{}', id='{}'", createdProject.getName(), createdProject.getId());

            return createdProject;
        });
    }

    public ProjectResponse getById(String projectId) {
        return Allure.step("Получить проект " + projectId, () -> {
            LOGGER.info("[PRJ] Getting project: {}", projectId);
            return new ValidatedCrudRequester<ProjectResponse>(userSpecification, Endpoint.PROJECT, ResponseSpecs.okJson())
                    .get(projectLocator(projectId));
        });
    }

    /**
     * Регистрирует очистку перед созданием проекта через UI, в том числе при сбое перехода после его создания.
     * Проверку наличия и удаление выполняет системный администратор независимо от роли создателя.
     */
    public static void registerUiCreationCleanup(String projectName) {
        ProjectSteps cleanupSteps = new ProjectSteps(RequestSpecs.systemAdminSpec());
        if (cleanupSteps.findByName(projectName) != null) {
            throw new IllegalStateException("UI test project already exists: " + projectName);
        }
        TestDataStorage.register(
                "UI project " + projectName,
                () -> {
                    ProjectResponse created = cleanupSteps.findByName(projectName);
                    if (created != null) {
                        cleanupSteps.delete(created.getId());
                    }
                }
        );
    }

    private ProjectResponse findByName(String projectName) {
        return Allure.step("Найти проект по имени " + projectName, () -> {
            var response = new CrudRequester(userSpecification, Endpoint.PROJECT, ResponseSpecs.okOrNotFound())
                    .get(Map.of(PathParam.PROJECT_LOCATOR.getValue(), Locator.NAME.of(projectName)))
                    .extract();
            return response.statusCode() == 404 ? null : response.as(ProjectResponse.class);
        });
    }

    public void delete(String projectId) {
        Allure.step("Удалить проект " + projectId, () -> {
            LOGGER.info("[PRJ] Deleting project: {}", projectId);
            new CrudRequester(userSpecification, Endpoint.PROJECT, ResponseSpecs.noContent())
                    .delete(projectLocator(projectId));

            LOGGER.info("[CLEANUP] Project deleted: {}", projectId);
        });
    }

    public void checkProjectNotFound(String projectId) {
        Allure.step("Проверить отсутствие проекта " + projectId, () -> {
            LOGGER.info("[PRJ] Checking project is not found: {}", projectId);
            new CrudRequester(userSpecification, Endpoint.PROJECT, ResponseSpecs.notFound())
                    .get(projectLocator(projectId));
        });
    }

    private static Map<String, String> projectLocator(String projectId) {
        return Map.of(PathParam.PROJECT_LOCATOR.getValue(), Locator.ID.of(projectId));
    }

    public void checkProjectForbidden(String projectId) {
        Allure.step("Проверить запрет доступа к проекту " + projectId, () -> {
            LOGGER.info("[PRJ] Checking access to project is forbidden: {}", projectId);
            new CrudRequester(userSpecification, Endpoint.PROJECT, ResponseSpecs.forbidden())
                    .get(projectLocator(projectId));
        });
    }
}
