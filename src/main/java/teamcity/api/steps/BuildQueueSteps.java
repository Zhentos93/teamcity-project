package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;
import teamcity.api.models.BuildCancelRequest;
import teamcity.api.models.BuildQueueRequest;
import teamcity.api.models.BuildResponse;
import teamcity.api.models.BuildState;
import teamcity.api.models.BuildType;
import teamcity.api.models.BuildsResponse;
import teamcity.api.models.Locator;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;
import teamcity.api.storage.TestDataStorage;

import java.util.Map;

public class BuildQueueSteps {
    private final RequestSpecification userSpecification;

    public BuildQueueSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    public BuildResponse queueBuild(String buildTypeId) {
        BuildResponse queuedBuild = new ValidatedCrudRequester<BuildResponse>(
                userSpecification, Endpoint.BUILD_QUEUE, ResponseSpecs.okJson())
                .post(buildQueueRequest(buildTypeId));

        registerQueuedBuildCleanup(queuedBuild);
        return queuedBuild;
    }

    /** Queues a build using the supplied response specification; used by permission tests. */
    public void queueBuild(String buildTypeId, ResponseSpecification responseSpecification) {
        var response = new CrudRequester(userSpecification, Endpoint.BUILD_QUEUE, responseSpecification)
                .post(buildQueueRequest(buildTypeId));

        int statusCode = response.extract().statusCode();

        if (statusCode >= 200 && statusCode < 300) {
            registerQueuedBuildCleanup(response.extract().as(BuildResponse.class));
        }
    }

    public void queueBuildExpectingNotFound(String buildTypeId) {
        new CrudRequester(userSpecification, Endpoint.BUILD_QUEUE, ResponseSpecs.notFound())
                .post(buildQueueRequest(buildTypeId));
    }

    public BuildsResponse getQueuedBuilds() {
        return new ValidatedCrudRequester<BuildsResponse>(
                userSpecification, Endpoint.BUILD_QUEUE_ITEMS, ResponseSpecs.okJson())
                .get(Map.of(), Map.of("fields", "count,build(id,buildTypeId,state)"));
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

    private void cancelIfStillQueued(int buildId) {
        RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();
        BuildResponse build = new ValidatedCrudRequester<BuildResponse>(
                adminSpecification, Endpoint.BUILD, ResponseSpecs.okJson())
                .get(Map.of("buildLocator", "id:" + buildId));

        if (BuildState.QUEUED.getValue().equalsIgnoreCase(build.getState())) {
            new ValidatedCrudRequester<BuildResponse>(
                    adminSpecification, Endpoint.QUEUED_BUILD, ResponseSpecs.okJson())
                    .post(
                            Map.of("queuedBuildLocator", "id:" + buildId),
                            BuildCancelRequest.builder()
                                    .comment("Test cleanup: remove queued build")
                                    .readdIntoQueue(false)
                                    .build());
        }
    }

    private void registerQueuedBuildCleanup(BuildResponse queuedBuild) {
        if (queuedBuild.getId() != null) {
            int buildId = queuedBuild.getId();
            TestDataStorage.register("queued build " + buildId, () -> cancelIfStillQueued(buildId));
        }
    }

    private BuildQueueRequest buildQueueRequest(String buildTypeId) {
        return BuildQueueRequest.builder()
                .buildType(BuildType.builder().locator(Locator.ID.of(buildTypeId)).build())
                .build();
    }
}
