package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import teamcity.api.models.CreateProjectRequest;
import teamcity.api.models.ProjectResponse;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.ResponseSpecs;

import java.util.Map;

public class ProjectSteps {

    private final RequestSpecification userSpecification;
    public ProjectSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    public ProjectResponse create(CreateProjectRequest project) {
        ProjectResponse createdProject = new ValidatedCrudRequester<ProjectResponse>(
                userSpecification,
                Endpoint.PROJECTS,
                ResponseSpecs.okJson())
                .post(project);

        return createdProject;
    }

    public void delete(String projectId) {
        new CrudRequester(userSpecification, Endpoint.PROJECT, ResponseSpecs.noContent())
                .delete(Map.of(
                        "projectLocator", "id:" + projectId));
    }
}
