package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import teamcity.api.models.BuildCancelRequest;
import teamcity.api.models.BuildQueueRequest;
import teamcity.api.models.BuildResponse;
import teamcity.api.models.BuildType;
import teamcity.api.models.BuildsResponse;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.ResponseSpecs;

import java.util.Map;

public class BuildQueueSteps {
    private final RequestSpecification userSpecification;

    public BuildQueueSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    public BuildResponse queueBuild(String buildTypeId) {
        return new ValidatedCrudRequester<BuildResponse>(
                userSpecification, Endpoint.BUILD_QUEUE, ResponseSpecs.okJson())
                .post(buildQueueRequest(buildTypeId));
    }

    public void queueBuildExpectingNotFound(String buildTypeId) {
        new CrudRequester(userSpecification, Endpoint.BUILD_QUEUE, ResponseSpecs.notFound())
                .post(buildQueueRequest(buildTypeId));
    }

    public BuildsResponse getQueuedBuilds() {
        return new ValidatedCrudRequester<BuildsResponse>(
                userSpecification, Endpoint.BUILD_QUEUE_ITEMS, ResponseSpecs.okJson())
                .getWithQueryResponse(Map.of(
                        "fields", "count,build(id,buildTypeId,state)"));
    }

    public BuildResponse getQueuedBuild(int buildId) {
        return new ValidatedCrudRequester<BuildResponse>(
                userSpecification, Endpoint.QUEUED_BUILD, ResponseSpecs.okJson())
                .getWithPathAndQueryResponse(
                        Map.of("queuedBuildLocator", "id:" + buildId),
                        Map.of("fields", "id,buildTypeId,state"));
    }

    public BuildResponse cancelQueuedBuild(int buildId, BuildCancelRequest cancelRequest) {
        return new ValidatedCrudRequester<BuildResponse>(
                userSpecification, Endpoint.QUEUED_BUILD, ResponseSpecs.okJson())
                .post(Map.of("queuedBuildLocator", "id:" + buildId), cancelRequest);
    }

    private BuildQueueRequest buildQueueRequest(String buildTypeId) {
        return BuildQueueRequest.builder()
                .buildType(BuildType.builder().locator("id:" + buildTypeId).build())
                .build();
    }
}
