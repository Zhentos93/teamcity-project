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
        LOGGER.info("[PRJ-01] Creating project: {}", project.getName());
        ProjectResponse createdProject = new ValidatedCrudRequester<ProjectResponse>(
                userSpecification,
                Endpoint.PROJECTS,
                ResponseSpecs.okJson())
                .post(project);

        LOGGER.info(
                "[PRJ-01] Project created: name='{}', id='{}'",
                createdProject.getName(),
                createdProject.getId());

        createdProjects.add(createdProject.getId());

        return createdProject;
    }

    public void delete(String projectId) {
        LOGGER.info("[CLEANUP] Deleting project: {}", projectId);
        new CrudRequester(userSpecification, Endpoint.PROJECT, ResponseSpecs.noContent())
                .delete(Map.of(
                        "projectLocator", "id:" + projectId));
        createdProjects.remove(projectId);
        LOGGER.info("[CLEANUP] Project deleted: {}", projectId);
    }

    public void deleteCreatedProjects() {
        new ArrayList<>(createdProjects).forEach(this::delete);
    }
}
