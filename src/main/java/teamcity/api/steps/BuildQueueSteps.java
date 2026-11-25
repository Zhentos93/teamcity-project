package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;
import teamcity.api.models.BuildCancelRequest;
import teamcity.api.models.BuildFieldSet;
import teamcity.api.models.BuildQueueRequest;
import teamcity.api.models.BuildResponse;
import teamcity.api.models.BuildState;
import teamcity.api.models.BuildType;
import teamcity.api.models.BuildsResponse;
import teamcity.api.models.Locator;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.PathParam;
import teamcity.api.requests.skeleton.QueryParam;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;
import teamcity.api.storage.TestDataStorage;

import java.util.Map;

public class BuildQueueSteps {
    private static final int SUCCESS_STATUS_CODE_MIN = 200;
    private static final int REDIRECTION_STATUS_CODE_MIN = 300;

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

        if (statusCode >= SUCCESS_STATUS_CODE_MIN && statusCode < REDIRECTION_STATUS_CODE_MIN) {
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
                .get(Map.of(), Map.of(QueryParam.FIELDS.getValue(), BuildFieldSet.QUEUE_ITEMS.getValue()));
    }

    public BuildResponse getQueuedBuild(int buildId) {
        return new ValidatedCrudRequester<BuildResponse>(
                userSpecification, Endpoint.QUEUED_BUILD, ResponseSpecs.okJson())
                .getWithPathAndQueryResponse(
                        PathParam.QUEUED_BUILD_LOCATOR.of(Locator.ID.of(String.valueOf(buildId))),
                        Map.of(QueryParam.FIELDS.getValue(), BuildFieldSet.QUEUED_BUILD.getValue()));
    }

    public BuildResponse cancelQueuedBuild(int buildId, BuildCancelRequest cancelRequest) {
        return new ValidatedCrudRequester<BuildResponse>(
                userSpecification, Endpoint.QUEUED_BUILD, ResponseSpecs.okJson())
                .post(PathParam.QUEUED_BUILD_LOCATOR.of(Locator.ID.of(String.valueOf(buildId))), cancelRequest);
    }

    private void cancelIfStillQueued(int buildId) {
        RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();
        BuildResponse build = new ValidatedCrudRequester<BuildResponse>(
                adminSpecification, Endpoint.BUILD, ResponseSpecs.okJson())
                .get(PathParam.BUILD_LOCATOR.of(Locator.ID.of(String.valueOf(buildId))));

        if (BuildState.QUEUED.getValue().equalsIgnoreCase(build.getState())) {
            new ValidatedCrudRequester<BuildResponse>(
                    adminSpecification, Endpoint.QUEUED_BUILD, ResponseSpecs.okJson())
                    .post(
                            PathParam.QUEUED_BUILD_LOCATOR.of(Locator.ID.of(String.valueOf(buildId))),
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
