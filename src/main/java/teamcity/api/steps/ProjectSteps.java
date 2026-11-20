package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.models.CreateProjectRequest;
import teamcity.api.models.ProjectResponse;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.ResponseSpecs;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ProjectSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProjectSteps.class);
    private final RequestSpecification userSpecification;
    private final List<String> createdProjects = new ArrayList<>();

    public ProjectSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    public ProjectResponse create(CreateProjectRequest project) {
        LOGGER.info("[PRJ] Creating project: {}", project.getName());
        ProjectResponse createdProject = new ValidatedCrudRequester<ProjectResponse>(
                userSpecification, Endpoint.PROJECTS, ResponseSpecs.okJson())
                .post(project);

        createdProjects.add(createdProject.getId());

        LOGGER.info("[PRJ] Project created: name='{}', id='{}'", createdProject.getName(), createdProject.getId());

        return createdProject;
    }

    public ProjectResponse getById(String projectId) {
        LOGGER.info("[PRJ] Getting project: {}", projectId);
        return new ValidatedCrudRequester<ProjectResponse>(userSpecification, Endpoint.PROJECT, ResponseSpecs.okJson())
                .get(projectLocator(projectId));
    }

    public void delete(String projectId) {
        LOGGER.info("[PRJ] Deleting project: {}", projectId);
        new CrudRequester(userSpecification, Endpoint.PROJECT, ResponseSpecs.noContent())
                .delete(Map.of("projectLocator", "id:" + projectId));

        createdProjects.remove(projectId);

        LOGGER.info("[CLEANUP] Project deleted: {}", projectId);
    }

    public void checkProjectNotFound(String projectId) {
        LOGGER.info("[PRJ] Checking project is not found: {}", projectId);
        new CrudRequester(userSpecification, Endpoint.PROJECT, ResponseSpecs.notFound())
                .get(projectLocator(projectId));
    }

    public void deleteCreatedProjects() {
        new ArrayList<>(createdProjects).forEach(this::delete);
    }

    private static Map<String, String> projectLocator(String projectId) {
        return Map.of("projectLocator", "id:" + projectId);
    }

    public void checkProjectForbidden(String projectId) {
        LOGGER.info("[PRJ] Checking access to project is forbidden: {}", projectId);
        new CrudRequester(userSpecification, Endpoint.PROJECT, ResponseSpecs.forbidden())
                .get(projectLocator(projectId));
    }
}
