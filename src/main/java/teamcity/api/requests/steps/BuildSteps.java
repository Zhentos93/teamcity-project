package teamcity.api.requests.steps;

import common.storage.TestDataStorage;
import io.qameta.allure.Allure;
import io.restassured.specification.RequestSpecification;
import teamcity.api.models.*;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.PathParam;
import teamcity.api.requests.skeleton.QueryParam;
import teamcity.api.requests.skeleton.requesters.CrudRequester;
import teamcity.api.requests.skeleton.requesters.ValidatedCrudRequester;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.time.Duration;
import java.util.*;
import java.util.function.Supplier;

public class BuildSteps {
    private static final Duration POLL_INTERVAL = Duration.ofSeconds(2);
    private static final Duration QUEUE_POLL_INTERVAL = Duration.ofSeconds(1);
    private static final Duration CLEANUP_FINISH_TIMEOUT = Duration.ofMinutes(1);

    private final RequestSpecification userSpecification;

    public BuildSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    // Получает билд по его ID
    public BuildResponse getBuild(int buildId) {
        return Allure.step("Получить сборку " + buildId, () -> {
            return new ValidatedCrudRequester<BuildResponse>(
                    userSpecification, Endpoint.BUILD, ResponseSpecs.okJson())
                    .get(PathParam.BUILD_LOCATOR.of(Locator.ID.of(String.valueOf(buildId))));
        });
    }

    /**
     * Регистрирует остановку незавершённых сборок до нажатия Run, чтобы сбой перехода в UI не оставил сборку в очереди
     * или на выполнении.
     */
    public void registerUnfinishedBuildCleanup(String buildTypeId) {
        TestDataStorage.register(
                "unfinished builds of " + buildTypeId,
                () -> {
                    BuildSteps cleanup = new BuildSteps(RequestSpecs.systemAdminSpec());
                    Set<Integer> ids = new LinkedHashSet<>();
                    cleanup.collectBuildIds(
                            Endpoint.BUILD_QUEUE_ITEMS,
                            Locator.BUILD_TYPE.of(Locator.ID, buildTypeId),
                            ids
                    );
                    cleanup.collectBuildIds(
                            Endpoint.BUILDS,
                            String.join(",", Locator.BUILD_TYPE.of(Locator.ID, buildTypeId),
                                    Locator.RUNNING.of("true"), Locator.DEFAULT_FILTER.of("false")),
                            ids
                    );
                    List<Throwable> failures = new ArrayList<>();
                    for (int id : ids) {
                        try {
                            cleanup.stopIfActive(id);
                        } catch (AssertionError | RuntimeException failure) {
                            failures.add(failure);
                        }
                    }
                    if (!failures.isEmpty()) {
                        IllegalStateException failure = new IllegalStateException(
                                "Could not stop builds of " + buildTypeId);
                        failures.forEach(failure::addSuppressed);
                        throw failure;
                    }
                }
        );
    }

    private void collectBuildIds(Endpoint endpoint, String locator, Set<Integer> ids) {
        BuildsResponse builds = Allure.step(
                endpoint == Endpoint.BUILD_QUEUE_ITEMS
                        ? "Найти сборки в очереди для очистки"
                        : "Найти выполняющиеся сборки для очистки", () -> {
                    return new ValidatedCrudRequester<BuildsResponse>(
                            userSpecification, endpoint, ResponseSpecs.okJson())
                            .get(
                                    Map.of(),
                                    Map.of(
                                            QueryParam.LOCATOR.getValue(),
                                            locator,
                                            QueryParam.FIELDS.getValue(),
                                            "build(id,buildTypeId,state)"
                                    )
                            );
                });
        if (builds.getBuild() != null) {
            builds.getBuild().forEach(build -> ids.add(build.getId()));
        }
    }

    private void stopIfActive(int buildId) {
        Map<String, String> locator = PathParam.BUILD_LOCATOR.of(Locator.ID.of(String.valueOf(buildId)));
        var response = Allure.step("Проверить состояние сборки " + buildId + " перед остановкой",
                () -> new CrudRequester(userSpecification, Endpoint.BUILD, ResponseSpecs.okOrNotFound())
                        .get(locator)
                        .extract());
        if (response.statusCode() == 404) {
            return;
        }
        BuildResponse build = response.as(BuildResponse.class);
        if (BuildState.FINISHED.getValue().equals(build.getState())) {
            return;
        }
        BuildCancelRequest cancel = BuildCancelRequest.builder()
                .comment("UI test cleanup: stop unfinished build")
                .readdIntoQueue(false)
                .build();
        if (BuildState.QUEUED.getValue().equals(build.getState())) {
            Allure.step("Убрать сборку " + buildId + " из очереди при очистке", () -> {
                new CrudRequester(userSpecification, Endpoint.QUEUED_BUILD, ResponseSpecs.okOrNotFound())
                        .post(PathParam.QUEUED_BUILD_LOCATOR.of(Locator.ID.of(String.valueOf(buildId))), cancel);
            });
            build = getBuild(buildId);
        }
        if (!BuildState.FINISHED.getValue().equals(build.getState())) {
            Allure.step("Остановить незавершённую сборку " + buildId + " при очистке", () -> {
                new CrudRequester(userSpecification, Endpoint.BUILD, ResponseSpecs.okOrNotFound())
                        .post(locator, cancel);
            });
        }
        waitForFinishedState(buildId, CLEANUP_FINISH_TIMEOUT);
    }

    public BuildResponse getLatestBuildForBuildType(String buildTypeId) {
        return Allure.step("Получить последнюю сборку конфигурации " + buildTypeId, () -> {
            String latestBuildLocator = Locator.BUILD_TYPE.of(Locator.ID, buildTypeId) + ",count:1";
            BuildsResponse builds = new ValidatedCrudRequester<BuildsResponse>(
                    userSpecification, Endpoint.BUILDS, ResponseSpecs.okJson())
                    .get(
                            Map.of(),
                            Map.of(
                                    QueryParam.LOCATOR.getValue(), latestBuildLocator,
                                    QueryParam.FIELDS.getValue(), BuildFieldSet.LATEST_BUILD.getValue()
                            )
                    );

            if (builds.getBuild() == null || builds.getBuild().isEmpty()) {
                return null;
            }
            return builds.getBuild().get(0);
        });
    }

    public BuildResponse waitForLatestBuildToFinish(String buildTypeId, Duration timeout) {
        return Allure.step("Дождаться завершения последней сборки конфигурации " + buildTypeId, () -> {
            return waitForBuildToFinish(() -> getLatestBuildForBuildType(buildTypeId), timeout,
                    "Последняя сборка конфигурации " + buildTypeId);
        });
    }

    public BuildResponse getBuildWithCancellationInfo(int buildId) {
        return Allure.step("Получить сборку " + buildId + " со сведениями об отмене", () -> {
            return new ValidatedCrudRequester<BuildResponse>(
                    userSpecification, Endpoint.BUILD, ResponseSpecs.okJson())
                    .get(
                            PathParam.BUILD_LOCATOR.of(Locator.ID.of(String.valueOf(buildId))),
                            Map.of(QueryParam.FIELDS.getValue(), BuildFieldSet.CANCELLATION_INFO.getValue())
                    );
        });
    }

    // Опросом GET-запросов ждёт, пока билд перейдёт в состояние finished
    public BuildResponse waitForFinishedState(int buildId, Duration timeout) {
        return Allure.step("Дождаться завершения сборки " + buildId, () -> {
            return waitForBuildToFinish(() -> getBuild(buildId), timeout, "Сборка " + buildId);
        });
    }

    private BuildResponse waitForBuildToFinish(Supplier<BuildResponse> source, Duration timeout, String description) {
        long deadline = System.nanoTime() + timeout.toNanos();
        BuildResponse build = source.get();
        while (build == null || !BuildState.FINISHED.getValue().equalsIgnoreCase(build.getState())) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) {
                String lastState = build == null ? "не найдена" : build.getState();
                throw new IllegalStateException(description + " не завершилась за " + timeout
                        + "; последнее состояние: " + lastState);
            }
            try {
                Thread.sleep(Duration.ofNanos(Math.min(POLL_INTERVAL.toNanos(), remaining)));
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Прервано ожидание: " + description, exception);
            }
            build = source.get();
        }
        return build;
    }

    public BuildResponse observeBuildInQueue(int buildId, Duration observation)
            throws InterruptedException {
        return Allure.step("Наблюдать состояние сборки " + buildId + " в очереди", () -> {
            long deadline = System.nanoTime() + observation.toNanos();
            BuildResponse observedBuild = getBuild(buildId);

            while (BuildState.QUEUED.getValue().equals(observedBuild.getState()) && System.nanoTime() - deadline < 0) {
                Thread.sleep(QUEUE_POLL_INTERVAL.toMillis());
                observedBuild = getBuild(buildId);
            }

            return observedBuild;
        });
    }
}
