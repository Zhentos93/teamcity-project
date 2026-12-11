package teamcity.api.requests.steps;

import common.storage.TestDataStorage;
import io.qameta.allure.Allure;
import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;
import teamcity.api.models.*;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.PathParam;
import teamcity.api.requests.skeleton.QueryParam;
import teamcity.api.requests.skeleton.requesters.CrudRequester;
import teamcity.api.requests.skeleton.requesters.ValidatedCrudRequester;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.Map;

public class BuildQueueSteps {
    private static final int SUCCESS_STATUS_CODE_MIN = 200;
    private static final int REDIRECTION_STATUS_CODE_MIN = 300;

    private final RequestSpecification userSpecification;

    public BuildQueueSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    public BuildResponse queueBuild(String buildTypeId) {
        return Allure.step("Поставить сборку конфигурации " + buildTypeId + " в очередь", () -> {
            BuildResponse queuedBuild = new ValidatedCrudRequester<BuildResponse>(
                    userSpecification, Endpoint.BUILD_QUEUE, ResponseSpecs.okJson())
                    .post(buildQueueRequest(buildTypeId));

            registerQueuedBuildCleanup(queuedBuild);
            return queuedBuild;
        });
    }

    /**
     * Queues a build using the supplied response specification; used by permission tests.
     */
    public void queueBuild(String buildTypeId, ResponseSpecification responseSpecification) {
        Allure.step("Поставить сборку конфигурации " + buildTypeId + " в очередь", () -> {
            var response = new CrudRequester(userSpecification, Endpoint.BUILD_QUEUE, responseSpecification)
                    .post(buildQueueRequest(buildTypeId));

            int statusCode = response.extract().statusCode();

            if (statusCode >= SUCCESS_STATUS_CODE_MIN && statusCode < REDIRECTION_STATUS_CODE_MIN) {
                registerQueuedBuildCleanup(response.extract().as(BuildResponse.class));
            }
        });
    }

    public void queueBuildExpectingNotFound(String buildTypeId) {
        Allure.step("Проверить отказ в запуске несуществующей конфигурации " + buildTypeId, () -> {
            new CrudRequester(userSpecification, Endpoint.BUILD_QUEUE, ResponseSpecs.notFound())
                    .post(buildQueueRequest(buildTypeId));
        });
    }

    public BuildsResponse getQueuedBuilds() {
        return Allure.step("Получить очередь сборок", () -> {
            return new ValidatedCrudRequester<BuildsResponse>(
                    userSpecification, Endpoint.BUILD_QUEUE_ITEMS, ResponseSpecs.okJson())
                    .get(Map.of(), Map.of(QueryParam.FIELDS.getValue(), BuildFieldSet.QUEUE_ITEMS.getValue()));
        });
    }

    public BuildResponse getQueuedBuild(int buildId) {
        return Allure.step("Получить сборку " + buildId + " из очереди", () -> {
            return new ValidatedCrudRequester<BuildResponse>(
                    userSpecification, Endpoint.QUEUED_BUILD, ResponseSpecs.okJson())
                    .get(
                            PathParam.QUEUED_BUILD_LOCATOR.of(Locator.ID.of(String.valueOf(buildId))),
                            Map.of(QueryParam.FIELDS.getValue(), BuildFieldSet.QUEUED_BUILD.getValue())
                    );
        });
    }

    public BuildResponse cancelQueuedBuild(int buildId, BuildCancelRequest cancelRequest) {
        return Allure.step("Отменить сборку " + buildId + " в очереди", () -> {
            return new ValidatedCrudRequester<BuildResponse>(
                    userSpecification, Endpoint.QUEUED_BUILD, ResponseSpecs.okJson())
                    .post(PathParam.QUEUED_BUILD_LOCATOR.of(Locator.ID.of(String.valueOf(buildId))), cancelRequest);
        });
    }

    private void cancelIfStillQueued(int buildId) {
        RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();
        BuildResponse build = Allure.step("Проверить состояние сборки " + buildId + " перед очисткой очереди",
                () -> new ValidatedCrudRequester<BuildResponse>(
                        adminSpecification, Endpoint.BUILD, ResponseSpecs.okJson())
                        .get(PathParam.BUILD_LOCATOR.of(Locator.ID.of(String.valueOf(buildId)))));

        if (BuildState.QUEUED.getValue().equalsIgnoreCase(build.getState())) {
            Allure.step("Отменить сборку " + buildId + " в очереди при очистке", () -> {
                new ValidatedCrudRequester<BuildResponse>(
                        adminSpecification, Endpoint.QUEUED_BUILD, ResponseSpecs.okJson())
                        .post(
                                PathParam.QUEUED_BUILD_LOCATOR.of(Locator.ID.of(String.valueOf(buildId))),
                                BuildCancelRequest.builder()
                                        .comment("Test cleanup: remove queued build")
                                        .readdIntoQueue(false)
                                        .build()
                        );
            });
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
