package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import teamcity.api.models.BuildQueueRequest;
import teamcity.api.models.BuildResponse;
import teamcity.api.models.BuildType;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.ResponseSpecs;

public class BuildQueueSteps {
    private final RequestSpecification userSpecification;

    public BuildQueueSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    public BuildResponse queueBuild(String buildTypeId) {
        return new ValidatedCrudRequester<BuildResponse>(
                userSpecification,
                Endpoint.BUILD_QUEUE,
                ResponseSpecs.okJson())
                .post(buildQueueRequest(buildTypeId));
    }

    public void queueBuildExpectingForbidden(String buildTypeId) {
        new CrudRequester(userSpecification, Endpoint.BUILD_QUEUE, ResponseSpecs.forbidden())
                .post(buildQueueRequest(buildTypeId));
    }

    private BuildQueueRequest buildQueueRequest(String buildTypeId) {
        return BuildQueueRequest.builder()
                .buildType(BuildType.builder()
                        .locator("id:" + buildTypeId)
                        .build())
                .build();
    }
}
