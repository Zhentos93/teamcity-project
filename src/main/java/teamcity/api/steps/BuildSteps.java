package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import teamcity.api.models.BuildResponse;
import teamcity.api.models.BuildState;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.ResponseSpecs;

import java.time.Duration;
import java.util.Map;

public class BuildSteps {
    private static final Duration POLL_INTERVAL = Duration.ofSeconds(2);

    private final RequestSpecification userSpecification;

    public BuildSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    // Получает билд по его ID
    public BuildResponse getBuild(int buildId) {
        return new ValidatedCrudRequester<BuildResponse>(
                userSpecification, Endpoint.BUILD, ResponseSpecs.okJson())
                .get(Map.of("buildLocator", "id:" + buildId));
    }

    public BuildResponse getBuildWithCancellationInfo(int buildId) {
        return new ValidatedCrudRequester<BuildResponse>(
                userSpecification, Endpoint.BUILD, ResponseSpecs.okJson())
                .getWithPathAndQueryResponse(
                        Map.of("buildLocator", "id:" + buildId),
                        Map.of("fields", "id,buildTypeId,state,status,canceledInfo(text)"));
    }

    // Опросом GET-запросов ждёт, пока билд перейдёт в состояние finished
    public BuildResponse waitForFinishedState(int buildId, Duration timeout) {
        long deadline = System.nanoTime() + timeout.toNanos();
        BuildResponse build = getBuild(buildId);

        while (!BuildState.FINISHED.getValue().equalsIgnoreCase(build.getState())) {
            if (System.nanoTime() >= deadline) {
                throw new IllegalStateException("Build " + buildId + " did not finish within " + timeout
                        + "; last state was '" + build.getState() + "'");
            }

            try {
                Thread.sleep(POLL_INTERVAL.toMillis());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for build " + buildId, exception);
            }

            build = getBuild(buildId);
        }

        return build;
    }
}
